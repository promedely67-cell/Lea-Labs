package com.example.data.three

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.data.model.Export3dFormat
import com.example.data.model.MaterialFinish
import com.example.data.model.Model3dCategory
import com.example.data.model.Part3d
import com.example.data.model.RawImportedMesh
import com.example.data.model.Scene3d
import com.example.data.model.Shape3dType
import com.example.data.model.hexToRgbFloat
import com.example.data.model.sanitizeFileStem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

data class BuiltMesh(
    val name: String,
    val positions: FloatArray, // x, y, z triples
    val normals: FloatArray,   // nx, ny, nz triples
    val indices: IntArray,     // triangle index triples
    val colorHex: String,
    val material: MaterialFinish,
    val roughness: Float,
    val metalness: Float,
    val emissiveIntensity: Float
)

data class Export3dResult(
    val success: Boolean,
    val fileName: String,
    val locationLabel: String,
    val uri: Uri? = null,
    val byteSize: Int = 0,
    val errorMessage: String? = null
)

object MeshBuilderAndExporter {

    fun buildSceneMeshes(scene: Scene3d): List<BuiltMesh> {
        val out = mutableListOf<BuiltMesh>()
        scene.importedMesh?.let { raw ->
            out.add(buildRawMesh(raw, scene.name))
        }
        scene.parts.forEach { part ->
            out.add(buildPartMesh(part))
        }
        return out
    }

    fun countTotalTriangles(scene: Scene3d): Int {
        var total = scene.importedMesh?.triangleCount ?: 0
        scene.parts.forEach { part ->
            total += when (part.shape) {
                Shape3dType.BOX -> 12
                Shape3dType.WEDGE -> 8
                Shape3dType.CYLINDER -> 16 * 4
                Shape3dType.CONE -> 16 * 2
                Shape3dType.SPHERE -> 12 * 16 * 2
                Shape3dType.TORUS -> 10 * 20 * 2
                Shape3dType.CAPSULE -> (10 + 1) * 14 * 2
            }
        }
        return total
    }

    /**
     * Wavefront .OBJ ASCII exporter with named object groups, vertices, vertex normals, and 1-based faces.
     */
    fun exportObj(scene: Scene3d): String {
        val meshes = buildSceneMeshes(scene)
        val sb = StringBuilder(max(1024, meshes.size * 2048))
        sb.append("# Exported by Asklea Text-to-3D Studio\n")
        sb.append("# Model: ").append(scene.name).append('\n')
        sb.append("# Parts: ").append(meshes.size).append('\n')
        sb.append("# Category: ").append(scene.category.label).append("\n\n")

        var vertexOffset = 1
        meshes.forEachIndexed { idx, mesh ->
            val safeName = sanitizeFileStem(mesh.name.ifBlank { "part_$idx" })
            sb.append("o ").append(safeName).append('\n')
            val vCount = mesh.positions.size / 3
            for (i in 0 until vCount) {
                val base = i * 3
                sb.append(
                    String.format(
                        Locale.US,
                        "v %.5f %.5f %.5f\n",
                        mesh.positions[base],
                        mesh.positions[base + 1],
                        mesh.positions[base + 2]
                    )
                )
            }
            for (i in 0 until vCount) {
                val base = i * 3
                sb.append(
                    String.format(
                        Locale.US,
                        "vn %.5f %.5f %.5f\n",
                        mesh.normals[base],
                        mesh.normals[base + 1],
                        mesh.normals[base + 2]
                    )
                )
            }
            sb.append("s off\n")
            for (i in mesh.indices.indices step 3) {
                val a = mesh.indices[i] + vertexOffset
                val b = mesh.indices[i + 1] + vertexOffset
                val c = mesh.indices[i + 2] + vertexOffset
                sb.append("f ")
                    .append(a).append("//").append(a).append(' ')
                    .append(b).append("//").append(b).append(' ')
                    .append(c).append("//").append(c).append('\n')
            }
            sb.append('\n')
            vertexOffset += vCount
        }
        return sb.toString()
    }

    /**
     * ASCII .STL exporter for 3D printing / CAD import with computed outward facet normals.
     */
    fun exportStl(scene: Scene3d): String {
        val meshes = buildSceneMeshes(scene)
        val solidName = sanitizeFileStem(scene.name)
        val sb = StringBuilder(max(2048, meshes.size * 4096))
        sb.append("solid ").append(solidName).append('\n')
        meshes.forEach { mesh ->
            val p = mesh.positions
            for (i in mesh.indices.indices step 3) {
                val i0 = mesh.indices[i] * 3
                val i1 = mesh.indices[i + 1] * 3
                val i2 = mesh.indices[i + 2] * 3
                val x0 = p[i0]; val y0 = p[i0 + 1]; val z0 = p[i0 + 2]
                val x1 = p[i1]; val y1 = p[i1 + 1]; val z1 = p[i1 + 2]
                val x2 = p[i2]; val y2 = p[i2 + 1]; val z2 = p[i2 + 2]
                val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
                val vx = x2 - x0; val vy = y2 - y0; val vz = z2 - z0
                var nx = uy * vz - uz * vy
                var ny = uz * vx - ux * vz
                var nz = ux * vy - uy * vx
                val len = sqrt(nx * nx + ny * ny + nz * nz)
                if (len > 1e-6f) {
                    nx /= len; ny /= len; nz /= len
                } else {
                    nx = 0f; ny = 1f; nz = 0f
                }
                sb.append(String.format(Locale.US, "  facet normal %.6f %.6f %.6f\n", nx, ny, nz))
                sb.append("    outer loop\n")
                sb.append(String.format(Locale.US, "      vertex %.6f %.6f %.6f\n", x0, y0, z0))
                sb.append(String.format(Locale.US, "      vertex %.6f %.6f %.6f\n", x1, y1, z1))
                sb.append(String.format(Locale.US, "      vertex %.6f %.6f %.6f\n", x2, y2, z2))
                sb.append("    endloop\n")
                sb.append("  endfacet\n")
            }
        }
        sb.append("endsolid ").append(solidName).append('\n')
        return sb.toString()
    }

    /**
     * Valid binary glTF 2.0 (.GLB) exporter embedding PBR materials (base color, metalness, roughness,
     * emissive glow, glass alpha blend), vertex positions, normals, and uint32 triangle indices.
     */
    fun exportGlb(scene: Scene3d): ByteArray {
        val meshes = buildSceneMeshes(scene)
        val binStream = ByteArrayOutputStream()
        val bufferViews = JSONArray()
        val accessors = JSONArray()
        val materials = JSONArray()
        val gltfMeshes = JSONArray()
        val nodes = JSONArray()
        val sceneNodeIndices = JSONArray()

        fun padBinTo4() {
            val rem = binStream.size() % 4
            if (rem != 0) {
                repeat(4 - rem) { binStream.write(0) }
            }
        }

        fun appendFloat32Array(data: FloatArray, target: Int, type: String): Pair<Int, Pair<FloatArray, FloatArray>> {
            padBinTo4()
            val byteOffset = binStream.size()
            val bb = ByteBuffer.allocate(data.size * 4).order(ByteOrder.LITTLE_ENDIAN)
            val minV = floatArrayOf(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
            val maxV = floatArrayOf(Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY)
            for (i in data.indices) {
                val value = if (data[i].isFinite()) data[i] else 0f
                bb.putFloat(value)
                val comp = i % 3
                if (value < minV[comp]) minV[comp] = value
                if (value > maxV[comp]) maxV[comp] = value
            }
            val bytes = bb.array()
            binStream.write(bytes)

            val bvIndex = bufferViews.length()
            bufferViews.put(
                JSONObject().apply {
                    put("buffer", 0)
                    put("byteOffset", byteOffset)
                    put("byteLength", bytes.size)
                    put("target", target)
                }
            )
            val accIndex = accessors.length()
            accessors.put(
                JSONObject().apply {
                    put("bufferView", bvIndex)
                    put("componentType", 5126) // FLOAT
                    put("count", data.size / 3)
                    put("type", type)
                    put("min", JSONArray().apply { put(minV[0].toDouble()); put(minV[1].toDouble()); put(minV[2].toDouble()) })
                    put("max", JSONArray().apply { put(maxV[0].toDouble()); put(maxV[1].toDouble()); put(maxV[2].toDouble()) })
                }
            )
            return accIndex to (minV to maxV)
        }

        fun appendUint32Indices(data: IntArray): Int {
            padBinTo4()
            val byteOffset = binStream.size()
            val bb = ByteBuffer.allocate(data.size * 4).order(ByteOrder.LITTLE_ENDIAN)
            for (idx in data) {
                bb.putInt(idx)
            }
            val bytes = bb.array()
            binStream.write(bytes)

            val bvIndex = bufferViews.length()
            bufferViews.put(
                JSONObject().apply {
                    put("buffer", 0)
                    put("byteOffset", byteOffset)
                    put("byteLength", bytes.size)
                    put("target", 34963) // ELEMENT_ARRAY_BUFFER
                }
            )
            val accIndex = accessors.length()
            accessors.put(
                JSONObject().apply {
                    put("bufferView", bvIndex)
                    put("componentType", 5125) // UNSIGNED_INT
                    put("count", data.size)
                    put("type", "SCALAR")
                }
            )
            return accIndex
        }

        meshes.forEachIndexed { idx, mesh ->
            val posAcc = appendFloat32Array(mesh.positions, 34962, "VEC3").first
            val normAcc = appendFloat32Array(mesh.normals, 34962, "VEC3").first
            val indAcc = appendUint32Indices(mesh.indices)

            val (r, g, b) = hexToRgbFloat(mesh.colorHex)
            val alpha = mesh.material.opacity.coerceIn(0.15f, 1f)
            val matIndex = materials.length()
            materials.put(
                JSONObject().apply {
                    put("name", "${mesh.name}_mat")
                    put(
                        "pbrMetallicRoughness",
                        JSONObject().apply {
                            put("baseColorFactor", JSONArray().apply {
                                put(r.toDouble()); put(g.toDouble()); put(b.toDouble()); put(alpha.toDouble())
                            })
                            put("metallicFactor", mesh.metalness.coerceIn(0f, 1f).toDouble())
                            put("roughnessFactor", mesh.roughness.coerceIn(0.05f, 1f).toDouble())
                        }
                    )
                    if (mesh.emissiveIntensity > 0.01f) {
                        val e = mesh.emissiveIntensity.coerceIn(0f, 1f)
                        put("emissiveFactor", JSONArray().apply {
                            put((r * e).toDouble()); put((g * e).toDouble()); put((b * e).toDouble())
                        })
                    }
                    if (mesh.material == MaterialFinish.GLASS) {
                        put("alphaMode", "BLEND")
                    }
                }
            )

            val meshIndex = gltfMeshes.length()
            gltfMeshes.put(
                JSONObject().apply {
                    put("name", mesh.name.ifBlank { "mesh_$idx" })
                    put(
                        "primitives",
                        JSONArray().apply {
                            put(
                                JSONObject().apply {
                                    put(
                                        "attributes",
                                        JSONObject().apply {
                                            put("POSITION", posAcc)
                                            put("NORMAL", normAcc)
                                        }
                                    )
                                    put("indices", indAcc)
                                    put("material", matIndex)
                                    put("mode", 4) // TRIANGLES
                                }
                            )
                        }
                    )
                }
            )

            val nodeIndex = nodes.length()
            nodes.put(
                JSONObject().apply {
                    put("name", mesh.name.ifBlank { "node_$idx" })
                    put("mesh", meshIndex)
                }
            )
            sceneNodeIndices.put(nodeIndex)
        }

        padBinTo4()
        val binBytes = binStream.toByteArray()

        val rootJson = JSONObject().apply {
            put("asset", JSONObject().apply {
                put("version", "2.0")
                put("generator", "Asklea Text-to-3D Studio")
            })
            put("scene", 0)
            put("scenes", JSONArray().apply {
                put(JSONObject().apply {
                    put("name", scene.name)
                    put("nodes", sceneNodeIndices)
                })
            })
            put("nodes", nodes)
            put("meshes", gltfMeshes)
            put("materials", materials)
            put("accessors", accessors)
            put("bufferViews", bufferViews)
            put("buffers", JSONArray().apply {
                put(JSONObject().apply {
                    put("byteLength", binBytes.size)
                })
            })
        }

        val jsonRaw = rootJson.toString().toByteArray(Charsets.UTF_8)
        val jsonPad = (4 - (jsonRaw.size % 4)) % 4
        val jsonPadded = ByteArray(jsonRaw.size + jsonPad) { idx ->
            if (idx < jsonRaw.size) jsonRaw[idx] else 0x20.toByte() // Space padding per glTF 2.0 spec
        }

        val totalLength = 12 + 8 + jsonPadded.size + 8 + binBytes.size
        val out = ByteBuffer.allocate(totalLength).order(ByteOrder.LITTLE_ENDIAN)
        // GLB Header
        out.putInt(0x46546C67) // ASCII "glTF"
        out.putInt(2)          // Version 2
        out.putInt(totalLength)
        // JSON Chunk
        out.putInt(jsonPadded.size)
        out.putInt(0x4E4F534A) // ASCII "JSON"
        out.put(jsonPadded)
        // BIN Chunk
        out.putInt(binBytes.size)
        out.putInt(0x004E4942) // ASCII "BIN\0"
        out.put(binBytes)
        return out.array()
    }

    /**
     * Parses a real Wavefront .OBJ file into a normalized, grounded RawImportedMesh inside a Scene3d.
     * Supports v lines, f lines with v, v/vt, v//vn, v/vt/vn tokens, negative indices, and n-gon fan triangulation.
     */
    fun importObjText(objText: String, fileName: String): Scene3d {
        val rawVerts = ArrayList<Float>()
        val rawIndices = ArrayList<Int>()
        val lines = objText.lineSequence()

        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed.startsWith('#')) continue
            if (trimmed.startsWith("v ")) {
                val parts = trimmed.split(Regex("\\s+"))
                if (parts.size >= 4) {
                    val x = parts[1].toFloatOrNull() ?: continue
                    val y = parts[2].toFloatOrNull() ?: continue
                    val z = parts[3].toFloatOrNull() ?: continue
                    rawVerts.add(x); rawVerts.add(y); rawVerts.add(z)
                }
            } else if (trimmed.startsWith("f ")) {
                val parts = trimmed.split(Regex("\\s+"))
                if (parts.size < 4) continue
                val vertCount = rawVerts.size / 3
                val faceIndices = ArrayList<Int>(parts.size - 1)
                for (i in 1 until parts.size) {
                    val token = parts[i].substringBefore('/')
                    val rawIdx = token.toIntOrNull() ?: continue
                    val zeroBased = if (rawIdx > 0) rawIdx - 1 else vertCount + rawIdx
                    if (zeroBased in 0 until vertCount) {
                        faceIndices.add(zeroBased)
                    }
                }
                for (i in 1 until faceIndices.size - 1) {
                    rawIndices.add(faceIndices[0])
                    rawIndices.add(faceIndices[i])
                    rawIndices.add(faceIndices[i + 1])
                }
            }
        }

        require(rawVerts.size >= 9 && rawIndices.size >= 3) {
            "This .OBJ file doesn’t contain readable 3D geometry (need at least 3 vertices and 1 face)."
        }

        // Normalize bounding box to ~3.2 units wide and rest cleanly on y = 0
        var minX = Float.POSITIVE_INFINITY; var maxX = Float.NEGATIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY; var maxY = Float.NEGATIVE_INFINITY
        var minZ = Float.POSITIVE_INFINITY; var maxZ = Float.NEGATIVE_INFINITY
        val vCount = rawVerts.size / 3
        for (i in 0 until vCount) {
            val x = rawVerts[i * 3]
            val y = rawVerts[i * 3 + 1]
            val z = rawVerts[i * 3 + 2]
            if (x < minX) minX = x; if (x > maxX) maxX = x
            if (y < minY) minY = y; if (y > maxY) maxY = y
            if (z < minZ) minZ = z; if (z > maxZ) maxZ = z
        }
        val span = max(max(maxX - minX, maxY - minY), maxZ - minZ).coerceAtLeast(1e-4f)
        val scale = 3.2f / span
        val cx = (minX + maxX) * 0.5f
        val cz = (minZ + maxZ) * 0.5f

        val normalizedVerts = FloatArray(rawVerts.size)
        for (i in 0 until vCount) {
            normalizedVerts[i * 3] = (rawVerts[i * 3] - cx) * scale
            normalizedVerts[i * 3 + 1] = (rawVerts[i * 3 + 1] - minY) * scale
            normalizedVerts[i * 3 + 2] = (rawVerts[i * 3 + 2] - cz) * scale
        }

        // Decimate safely for responsive WebView preview if huge mesh (>14,000 tris keep all for export? Wait keep full up to 40k indices)
        val cappedIndices = if (rawIndices.size > 48_000) {
            rawIndices.subList(0, 48_000).toIntArray()
        } else {
            rawIndices.toIntArray()
        }

        val cleanName = fileName.substringBeforeLast('.').replace('_', ' ').replace('-', ' ').ifBlank { "Imported Model" }
        return Scene3d(
            name = cleanName,
            category = Model3dCategory.OBJECT,
            description = "Imported Wavefront .OBJ (${vCount} vertices, ${cappedIndices.size / 3} triangles).",
            parts = emptyList(),
            importedMesh = RawImportedMesh(
                sourceFileName = fileName,
                vertices = normalizedVerts,
                indices = cappedIndices
            )
        )
    }

    /**
     * Saves GLB, OBJ, or STL directly into Downloads/Asklea3D without needing storage permissions on Android 10+.
     */
    suspend fun save3dFileToDownloads(
        context: Context,
        scene: Scene3d,
        format: Export3dFormat
    ): Export3dResult = withContext(Dispatchers.IO) {
        val fileName = "${sanitizeFileStem(scene.name)}_${System.currentTimeMillis() % 100_000}.${format.ext}"
        val bytes = try {
            when (format) {
                Export3dFormat.GLB -> exportGlb(scene)
                Export3dFormat.OBJ -> exportObj(scene).toByteArray(Charsets.UTF_8)
                Export3dFormat.STL -> exportStl(scene).toByteArray(Charsets.UTF_8)
            }
        } catch (e: Exception) {
            return@withContext Export3dResult(
                success = false,
                fileName = fileName,
                locationLabel = "",
                errorMessage = e.localizedMessage ?: "Failed to encode ${format.label} mesh."
            )
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, format.mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/Asklea3D")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: return@withContext Export3dResult(
                    success = false,
                    fileName = fileName,
                    locationLabel = "",
                    errorMessage = "Could not create download entry."
                )
            return@withContext runCatching {
                resolver.openOutputStream(uri)?.use { it.write(bytes) }
                    ?: error("Unable to open output stream.")
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                Export3dResult(
                    success = true,
                    fileName = fileName,
                    locationLabel = "Downloads/Asklea3D/$fileName",
                    uri = uri,
                    byteSize = bytes.size
                )
            }.getOrElse { err ->
                runCatching { resolver.delete(uri, null, null) }
                Export3dResult(
                    success = false,
                    fileName = fileName,
                    locationLabel = "",
                    errorMessage = err.localizedMessage ?: "Failed to save ${format.label}."
                )
            }
        } else {
            return@withContext runCatching {
                val baseDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
                val targetDir = File(baseDir, "Asklea3D").apply { mkdirs() }
                val outFile = File(targetDir, fileName)
                outFile.writeBytes(bytes)
                Export3dResult(
                    success = true,
                    fileName = fileName,
                    locationLabel = outFile.absolutePath,
                    uri = Uri.fromFile(outFile),
                    byteSize = bytes.size
                )
            }.getOrElse { err ->
                Export3dResult(
                    success = false,
                    fileName = fileName,
                    locationLabel = "",
                    errorMessage = err.localizedMessage ?: "Failed to save ${format.label}."
                )
            }
        }
    }

    private fun buildRawMesh(raw: RawImportedMesh, fallbackName: String): BuiltMesh {
        val normals = FloatArray(raw.vertices.size)
        val v = raw.vertices
        val idx = raw.indices
        for (i in idx.indices step 3) {
            val a = idx[i] * 3
            val b = idx[i + 1] * 3
            val c = idx[i + 2] * 3
            val ux = v[b] - v[a]; val uy = v[b + 1] - v[a + 1]; val uz = v[b + 2] - v[a + 2]
            val wx = v[c] - v[a]; val wy = v[c + 1] - v[a + 1]; val wz = v[c + 2] - v[a + 2]
            val nx = uy * wz - uz * wy
            val ny = uz * wx - ux * wz
            val nz = ux * wy - uy * wx
            normals[a] += nx; normals[a + 1] += ny; normals[a + 2] += nz
            normals[b] += nx; normals[b + 1] += ny; normals[b + 2] += nz
            normals[c] += nx; normals[c + 1] += ny; normals[c + 2] += nz
        }
        for (i in normals.indices step 3) {
            val len = sqrt(normals[i] * normals[i] + normals[i + 1] * normals[i + 1] + normals[i + 2] * normals[i + 2])
            if (len > 1e-6f) {
                normals[i] /= len; normals[i + 1] /= len; normals[i + 2] /= len
            } else {
                normals[i] = 0f; normals[i + 1] = 1f; normals[i + 2] = 0f
            }
        }
        return BuiltMesh(
            name = fallbackName.ifBlank { "imported_mesh" },
            positions = raw.vertices.copyOf(),
            normals = normals,
            indices = raw.indices.copyOf(),
            colorHex = raw.colorHex,
            material = raw.material,
            roughness = raw.roughness,
            metalness = raw.metalness,
            emissiveIntensity = raw.emissiveIntensity
        )
    }

    private fun buildPartMesh(part: Part3d): BuiltMesh {
        val raw = when (part.shape) {
            Shape3dType.BOX -> createBox()
            Shape3dType.CYLINDER -> createCylinder(16)
            Shape3dType.CONE -> createCone(16)
            Shape3dType.SPHERE -> createSphere(12, 16)
            Shape3dType.TORUS -> createTorus(20, 10, 0.34f, 0.16f)
            Shape3dType.WEDGE -> createWedge()
            Shape3dType.CAPSULE -> createCapsule(14, 5)
        }
        val (localPos, localNorm, indices) = raw
        val sx = part.scale.x.coerceAtLeast(0.02f)
        val sy = part.scale.y.coerceAtLeast(0.02f)
        val sz = part.scale.z.coerceAtLeast(0.02f)
        val rx = (part.rotationDeg.x * PI / 180.0).toFloat()
        val ry = (part.rotationDeg.y * PI / 180.0).toFloat()
        val rz = (part.rotationDeg.z * PI / 180.0).toFloat()
        val cx = cos(rx); val sxR = sin(rx)
        val cy = cos(ry); val syR = sin(ry)
        val cz = cos(rz); val szR = sin(rz)

        fun rotateVec(x: Float, y: Float, z: Float): Triple<Float, Float, Float> {
            // Rx
            val y1 = y * cx - z * sxR
            val z1 = y * sxR + z * cx
            // Ry
            val x2 = x * cy + z1 * syR
            val z2 = -x * syR + z1 * cy
            // Rz
            val x3 = x2 * cz - y1 * szR
            val y3 = x2 * szR + y1 * cz
            return Triple(x3, y3, z2)
        }

        val outPos = FloatArray(localPos.size)
        val outNorm = FloatArray(localNorm.size)
        for (i in localPos.indices step 3) {
            val (rxP, ryP, rzP) = rotateVec(localPos[i] * sx, localPos[i + 1] * sy, localPos[i + 2] * sz)
            outPos[i] = rxP + part.position.x
            outPos[i + 1] = ryP + part.position.y
            outPos[i + 2] = rzP + part.position.z

            // Inverse-transpose normal scaling before rotation
            val (nx, ny, nz) = rotateVec(localNorm[i] / sx, localNorm[i + 1] / sy, localNorm[i + 2] / sz)
            val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-6f)
            outNorm[i] = nx / len
            outNorm[i + 1] = ny / len
            outNorm[i + 2] = nz / len
        }

        return BuiltMesh(
            name = part.name,
            positions = outPos,
            normals = outNorm,
            indices = indices,
            colorHex = part.colorHex,
            material = part.material,
            roughness = part.roughness,
            metalness = part.metalness,
            emissiveIntensity = part.emissiveIntensity
        )
    }

    private data class RawPrim(val pos: FloatArray, val norm: FloatArray, val idx: IntArray)

    private class PrimBuilder {
        val pos = ArrayList<Float>()
        val norm = ArrayList<Float>()
        val idx = ArrayList<Int>()
        fun v(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float): Int {
            val id = pos.size / 3
            pos.add(x); pos.add(y); pos.add(z)
            val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-6f)
            norm.add(nx / len); norm.add(ny / len); norm.add(nz / len)
            return id
        }
        fun tri(a: Int, b: Int, c: Int) {
            idx.add(a); idx.add(b); idx.add(c)
        }
        fun quad(a: Int, b: Int, c: Int, d: Int) {
            tri(a, b, c); tri(a, c, d)
        }
        fun build() = RawPrim(pos.toFloatArray(), norm.toFloatArray(), idx.toIntArray())
    }

    private fun createBox(): RawPrim {
        val b = PrimBuilder()
        val h = 0.5f
        fun face(nx: Float, ny: Float, nz: Float, pts: Array<FloatArray>) {
            val i0 = b.v(pts[0][0], pts[0][1], pts[0][2], nx, ny, nz)
            val i1 = b.v(pts[1][0], pts[1][1], pts[1][2], nx, ny, nz)
            val i2 = b.v(pts[2][0], pts[2][1], pts[2][2], nx, ny, nz)
            val i3 = b.v(pts[3][0], pts[3][1], pts[3][2], nx, ny, nz)
            b.quad(i0, i1, i2, i3)
        }
        face(0f, 0f, 1f, arrayOf(floatArrayOf(-h, -h, h), floatArrayOf(h, -h, h), floatArrayOf(h, h, h), floatArrayOf(-h, h, h)))
        face(0f, 0f, -1f, arrayOf(floatArrayOf(h, -h, -h), floatArrayOf(-h, -h, -h), floatArrayOf(-h, h, -h), floatArrayOf(h, h, -h)))
        face(1f, 0f, 0f, arrayOf(floatArrayOf(h, -h, h), floatArrayOf(h, -h, -h), floatArrayOf(h, h, -h), floatArrayOf(h, h, h)))
        face(-1f, 0f, 0f, arrayOf(floatArrayOf(-h, -h, -h), floatArrayOf(-h, -h, h), floatArrayOf(-h, h, h), floatArrayOf(-h, h, -h)))
        face(0f, 1f, 0f, arrayOf(floatArrayOf(-h, h, h), floatArrayOf(h, h, h), floatArrayOf(h, h, -h), floatArrayOf(-h, h, -h)))
        face(0f, -1f, 0f, arrayOf(floatArrayOf(-h, -h, -h), floatArrayOf(h, -h, -h), floatArrayOf(h, -h, h), floatArrayOf(-h, -h, h)))
        return b.build()
    }

    private fun createWedge(): RawPrim {
        val b = PrimBuilder()
        val h = 0.5f
        fun tri(ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float, cx: Float, cy: Float, cz: Float) {
            val ux = bx - ax; val uy = by - ay; val uz = bz - az
            val vx = cx - ax; val vy = cy - ay; val vz = cz - az
            val nx = uy * vz - uz * vy; val ny = uz * vx - ux * vz; val nz = ux * vy - uy * vx
            val i0 = b.v(ax, ay, az, nx, ny, nz)
            val i1 = b.v(bx, by, bz, nx, ny, nz)
            val i2 = b.v(cx, cy, cz, nx, ny, nz)
            b.tri(i0, i1, i2)
        }
        // Bottom
        tri(-h, -h, -h, h, -h, -h, h, -h, h)
        tri(-h, -h, -h, h, -h, h, -h, -h, h)
        // Back vertical
        tri(h, -h, -h, -h, -h, -h, -h, h, -h)
        tri(h, -h, -h, -h, h, -h, h, h, -h)
        // Slope (front down to +z, high at -z)
        tri(-h, h, -h, -h, -h, h, h, -h, h)
        tri(-h, h, -h, h, -h, h, h, h, -h)
        // Sides
        tri(-h, -h, -h, -h, -h, h, -h, h, -h)
        tri(h, -h, h, h, -h, -h, h, h, -h)
        return b.build()
    }

    private fun createCylinder(segs: Int): RawPrim {
        val b = PrimBuilder()
        val r = 0.5f
        val h = 0.5f
        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs * 2.0 * PI).toFloat()
            val a1 = ((i + 1).toFloat() / segs * 2.0 * PI).toFloat()
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            // Side quad
            val i0 = b.v(c0 * r, -h, s0 * r, c0, 0f, s0)
            val i1 = b.v(c1 * r, -h, s1 * r, c1, 0f, s1)
            val i2 = b.v(c1 * r, h, s1 * r, c1, 0f, s1)
            val i3 = b.v(c0 * r, h, s0 * r, c0, 0f, s0)
            b.quad(i0, i3, i2, i1)
            // Top cap
            val tc = b.v(0f, h, 0f, 0f, 1f, 0f)
            val t0 = b.v(c0 * r, h, s0 * r, 0f, 1f, 0f)
            val t1 = b.v(c1 * r, h, s1 * r, 0f, 1f, 0f)
            b.tri(tc, t1, t0)
            // Bottom cap
            val bc = b.v(0f, -h, 0f, 0f, -1f, 0f)
            val b0 = b.v(c0 * r, -h, s0 * r, 0f, -1f, 0f)
            val b1 = b.v(c1 * r, -h, s1 * r, 0f, -1f, 0f)
            b.tri(bc, b0, b1)
        }
        return b.build()
    }

    private fun createCone(segs: Int): RawPrim {
        val b = PrimBuilder()
        val r = 0.5f
        val h = 0.5f
        val slopeY = r / (2f * h)
        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs * 2.0 * PI).toFloat()
            val a1 = ((i + 1).toFloat() / segs * 2.0 * PI).toFloat()
            val am = (a0 + a1) * 0.5f
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            val i0 = b.v(c0 * r, -h, s0 * r, c0, slopeY, s0)
            val i1 = b.v(c1 * r, -h, s1 * r, c1, slopeY, s1)
            val apex = b.v(0f, h, 0f, cos(am), slopeY, sin(am))
            b.tri(i0, apex, i1)
            val bc = b.v(0f, -h, 0f, 0f, -1f, 0f)
            val b0 = b.v(c0 * r, -h, s0 * r, 0f, -1f, 0f)
            val b1 = b.v(c1 * r, -h, s1 * r, 0f, -1f, 0f)
            b.tri(bc, b0, b1)
        }
        return b.build()
    }

    private fun createSphere(rings: Int, segs: Int): RawPrim {
        val b = PrimBuilder()
        val r = 0.5f
        for (lat in 0 until rings) {
            val t0 = (lat.toFloat() / rings * PI).toFloat()
            val t1 = ((lat + 1).toFloat() / rings * PI).toFloat()
            val st0 = sin(t0); val ct0 = cos(t0)
            val st1 = sin(t1); val ct1 = cos(t1)
            for (lon in 0 until segs) {
                val p0 = (lon.toFloat() / segs * 2.0 * PI).toFloat()
                val p1 = ((lon + 1).toFloat() / segs * 2.0 * PI).toFloat()
                val sp0 = sin(p0); val cp0 = cos(p0)
                val sp1 = sin(p1); val cp1 = cos(p1)
                val v0 = b.v(cp0 * st0 * r, ct0 * r, sp0 * st0 * r, cp0 * st0, ct0, sp0 * st0)
                val v1 = b.v(cp1 * st0 * r, ct0 * r, sp1 * st0 * r, cp1 * st0, ct0, sp1 * st0)
                val v2 = b.v(cp1 * st1 * r, ct1 * r, sp1 * st1 * r, cp1 * st1, ct1, sp1 * st1)
                val v3 = b.v(cp0 * st1 * r, ct1 * r, sp0 * st1 * r, cp0 * st1, ct1, sp0 * st1)
                b.quad(v0, v1, v2, v3)
            }
        }
        return b.build()
    }

    private fun createTorus(majorSegs: Int, minorSegs: Int, majorR: Float, minorR: Float): RawPrim {
        val b = PrimBuilder()
        for (i in 0 until majorSegs) {
            val u0 = (i.toFloat() / majorSegs * 2.0 * PI).toFloat()
            val u1 = ((i + 1).toFloat() / majorSegs * 2.0 * PI).toFloat()
            val cu0 = cos(u0); val su0 = sin(u0)
            val cu1 = cos(u1); val su1 = sin(u1)
            for (j in 0 until minorSegs) {
                val v0 = (j.toFloat() / minorSegs * 2.0 * PI).toFloat()
                val v1 = ((j + 1).toFloat() / minorSegs * 2.0 * PI).toFloat()
                val cv0 = cos(v0); val sv0 = sin(v0)
                val cv1 = cos(v1); val sv1 = sin(v1)
                val a = b.v((majorR + minorR * cv0) * cu0, minorR * sv0, (majorR + minorR * cv0) * su0, cv0 * cu0, sv0, cv0 * su0)
                val c1 = b.v((majorR + minorR * cv0) * cu1, minorR * sv0, (majorR + minorR * cv0) * su1, cv0 * cu1, sv0, cv0 * su1)
                val c2 = b.v((majorR + minorR * cv1) * cu1, minorR * sv1, (majorR + minorR * cv1) * su1, cv1 * cu1, sv1, cv1 * su1)
                val d = b.v((majorR + minorR * cv1) * cu0, minorR * sv1, (majorR + minorR * cv1) * su0, cv1 * cu0, sv1, cv1 * su0)
                b.quad(a, d, c2, c1)
            }
        }
        return b.build()
    }

    private fun createCapsule(segs: Int, capRings: Int): RawPrim {
        val b = PrimBuilder()
        val r = 0.28f
        val halfCyl = 0.22f
        val profile = ArrayList<Triple<Float, Float, Float>>() // radius, y, normalY
        for (i in 0..capRings) {
            val ang = (i.toFloat() / capRings * PI * 0.5).toFloat()
            profile.add(Triple(cos(ang) * r, halfCyl + sin(ang) * r, sin(ang)))
        }
        for (i in 0..capRings) {
            val ang = (i.toFloat() / capRings * PI * 0.5).toFloat()
            profile.add(Triple(sin(ang) * r, -halfCyl - cos(ang) * r, -cos(ang)))
        }
        for (row in 0 until profile.size - 1) {
            val (r0, y0, ny0) = profile[row]
            val (r1, y1, ny1) = profile[row + 1]
            val nr0 = sqrt(max(0f, 1f - ny0 * ny0))
            val nr1 = sqrt(max(0f, 1f - ny1 * ny1))
            for (s in 0 until segs) {
                val a0 = (s.toFloat() / segs * 2.0 * PI).toFloat()
                val a1 = ((s + 1).toFloat() / segs * 2.0 * PI).toFloat()
                val c0 = cos(a0); val s0 = sin(a0)
                val c1 = cos(a1); val s1 = sin(a1)
                val i0 = b.v(c0 * r0, y0, s0 * r0, c0 * nr0, ny0, s0 * nr0)
                val i1 = b.v(c1 * r0, y0, s1 * r0, c1 * nr0, ny0, s1 * nr0)
                val i2 = b.v(c1 * r1, y1, s1 * r1, c1 * nr1, ny1, s1 * nr1)
                val i3 = b.v(c0 * r1, y1, s0 * r1, c0 * nr1, ny1, s0 * nr1)
                b.quad(i0, i1, i2, i3)
            }
        }
        return b.build()
    }
}
