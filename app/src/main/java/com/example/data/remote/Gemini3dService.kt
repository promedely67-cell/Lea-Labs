package com.example.data.remote

import android.util.Log
import com.example.data.model.MaterialFinish
import com.example.data.model.Model3dCategory
import com.example.data.model.Part3d
import com.example.data.model.Scene3d
import com.example.data.model.Shape3dType
import com.example.data.model.Vec3
import com.example.data.model.normalizeColorHex
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerateContentResponse
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.UUID

private const val TAG = "Gemini3dService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class Gemini3dService {

    private val scene3dSchema = Schema.obj(
        properties = mapOf(
            "name" to Schema.string(description = "Short descriptive model name, e.g. Futuristic Sports Car"),
            "category" to Schema.enumeration(
                values = Model3dCategory.entries.map { it.id },
                description = "Model category"
            ),
            "description" to Schema.string(description = "1 concise sentence describing silhouette, materials, and glowing accents"),
            "parts" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string(description = "Clear unique part label, e.g. Front Left Wheel, Rear Spoiler, Neon Headlight L"),
                        "shape" to Schema.enumeration(
                            values = Shape3dType.entries.map { it.id },
                            description = "Primitive shape"
                        ),
                        "px" to Schema.double(description = "Center X position in world units (-3..3)"),
                        "py" to Schema.double(description = "Center Y height in world units (>=0, ground is y=0)"),
                        "pz" to Schema.double(description = "Center Z position in world units (-3..3; front faces +Z)"),
                        "rx" to Schema.double(description = "Rotation around X axis in degrees"),
                        "ry" to Schema.double(description = "Rotation around Y axis in degrees"),
                        "rz" to Schema.double(description = "Rotation around Z axis in degrees"),
                        "sx" to Schema.double(description = "Scale X (> 0.03)"),
                        "sy" to Schema.double(description = "Scale Y (> 0.03)"),
                        "sz" to Schema.double(description = "Scale Z (> 0.03)"),
                        "colorHex" to Schema.string(description = "6-digit hex color like #1C2636 or #00E5FF"),
                        "material" to Schema.enumeration(
                            values = MaterialFinish.entries.map { it.id },
                            description = "Surface finish"
                        ),
                        "roughness" to Schema.double(description = "0.05 (mirror smooth) to 1.0 (very rough)"),
                        "metalness" to Schema.double(description = "0.0 (dielectric) to 1.0 (pure metal)"),
                        "emissiveIntensity" to Schema.double(description = "0.0 (none) to 1.0 (bright glowing neon light)")
                    )
                ),
                description = "12 to 28 carefully positioned, symmetric, grounded 3D parts forming the complete recognizable model"
            )
        )
    )

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = scene3dSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryModel by lazy { createModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackModel by lazy { createModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    suspend fun generateScene3d(
        prompt: String,
        preferredCategory: Model3dCategory
    ): Scene3d {
        val cleanPrompt = prompt.trim()
        require(cleanPrompt.isNotEmpty()) { "Please describe the 3D model you want to create." }

        val instruction = """
            You are a master 3D technical artist building a real multi-part 3D asset scene graph for export to GLB, OBJ, and STL.
            Category hint: ${preferredCategory.id} (${preferredCategory.label}).
            User request: "$cleanPrompt"

            STRICT GEOMETRY RULES:
            - Right-handed Y-up coordinates: +Y is UP, +Z is FRONT, +X is RIGHT.
            - Ground plane is y = 0.0. Every object's lowest point (py - sy*0.5 approx) must sit cleanly on or above y = 0.0.
            - Fit the whole model nicely inside roughly 3.5 x 3.0 x 4.2 units centered around x = 0, z = 0.
            - Produce 14 to 26 named parts with accurate real-world proportions, symmetry for paired parts (left/right wheels, wings, arms, headlights, pillars), and NO floating disconnected pieces!
            - Available shapes (all start centered at origin with unit size ~1.0):
              * box: sharp architectural/mechanical block
              * wedge: triangular ramp high at -Z, sloping down to +Z (ideal for hoods, roofs, wings, nose cones!)
              * cylinder: circular rod/wheel along Y axis (to make a car wheel rolling along Z, set rz = 90 and flatten sy to tire width!)
              * cone: tapered pyramid/spike pointing toward +Y
              * sphere: smooth ball/dome/head/joint
              * torus: hollow ring/rim/halo lying in X-Z plane (rotate rz=90 for wheel rims or rx=90 for halos!)
              * capsule: rounded pill/limb/fuselage standing upright along Y axis
            - Materials & glow:
              * Use 'glossy' or 'metallic' for vehicle bodywork, armor, rims, and robots.
              * Use 'glass' for windows, visors, canopies, and skylights.
              * Use 'emissive' (with emissiveIntensity 0.85..1.0 and vivid hex like #00E5FF, #FF4FD8, #FF9E44) for headlights, taillights, neon underglow, visors, dragon chest glow, or warm house windows!
              * Use 'wood' and 'stone' for organic/architectural details, and 'matte' for rubber tires (dark charcoal #1B1E24).
            - Make it look genuinely impressive, clean, and unmistakably recognizable from every orbit angle!
        """.trimIndent()

        val rawJson = runWithFallback(instruction)
        return parseSceneJson(rawJson, fallbackCategory = preferredCategory)
    }

    suspend fun editScene3d(
        currentScene: Scene3d,
        editInstruction: String
    ): Scene3d {
        val cleanEdit = editInstruction.trim()
        require(cleanEdit.isNotEmpty()) { "Please describe what you want to change on the model." }

        val contextBlock = if (currentScene.importedMesh != null && currentScene.parts.isEmpty()) {
            """
            The user imported an existing Wavefront .OBJ mesh named "${currentScene.name}" (${currentScene.importedMesh.vertexCount} vertices, ${currentScene.importedMesh.triangleCount} triangles) centered around origin resting on y = 0 inside a ~3.2-unit bounding box.
            Create complementary 3D additive parts (accessories, glowing lights, base pedestal, wings, armor, roof, wheels, etc.) positioned to fit harmoniously onto/around the imported mesh without obscuring it. Keep parts concise (6 to 16 parts).
            """.trimIndent()
        } else {
            """
            Existing 3D Scene JSON:
            ${currentScene.toCompactJson()}
            """.trimIndent()
        }

        val instruction = """
            You are editing an existing multi-part 3D model scene graph.
            Apply the user's edit request carefully while keeping all untouched parts, proportions, and alignment intact!
            $contextBlock

            User edit instruction: "$cleanEdit"

            Return the complete updated Scene JSON (same coordinate system: +Y up, +Z front, ground y = 0.0).
            Preserve exact shape enums, hex colors, valid positive scale values (>0.03), and realistic PBR material finishes.
        """.trimIndent()

        val rawJson = runWithFallback(instruction)
        val updated = parseSceneJson(rawJson, fallbackCategory = currentScene.category)
        return if (currentScene.importedMesh != null) {
            updated.copy(
                name = currentScene.name,
                importedMesh = currentScene.importedMesh
            )
        } else {
            updated
        }
    }

    private suspend fun runWithFallback(prompt: String): String {
        val raw = try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                collectStream(primaryModel.generateContentStream(prompt))
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary 3D model timed out; falling back to $FALLBACK_MODEL", e)
            withTimeout(FALLBACK_TIMEOUT_MS) {
                collectStream(fallbackModel.generateContentStream(prompt))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary 3D model hit transient failure; falling back to $FALLBACK_MODEL", e)
            withTimeout(FALLBACK_TIMEOUT_MS) {
                collectStream(fallbackModel.generateContentStream(prompt))
            }
        }
        if (raw.isBlank()) error("Gemini returned an empty 3D scene.")
        return raw
    }

    private suspend fun collectStream(flow: Flow<GenerateContentResponse>): String {
        val sb = StringBuilder()
        flow.collect { chunk -> chunk.text?.let { sb.append(it) } }
        return sb.toString()
    }

    private fun parseSceneJson(rawJson: String, fallbackCategory: Model3dCategory): Scene3d {
        val root = JSONObject(rawJson)
        val name = root.optString("name", "Custom 3D Model").trim().ifEmpty { "Custom 3D Model" }
        val category = Model3dCategory.fromId(root.optString("category", fallbackCategory.id))
        val description = root.optString("description", "").trim()
        val partsArray = root.optJSONArray("parts")
            ?: error("Gemini did not include any 3D parts in its response.")

        val parts = ArrayList<Part3d>(partsArray.length())
        for (i in 0 until partsArray.length()) {
            val item = partsArray.optJSONObject(i) ?: continue
            val material = MaterialFinish.fromId(item.optString("material", MaterialFinish.GLOSSY.id))
            val colorHex = normalizeColorHex(item.optString("colorHex", "#4B8BFF"))
            parts.add(
                Part3d(
                    id = "${i}_${UUID.randomUUID().toString().take(6)}",
                    name = item.optString("name", "Part ${i + 1}").trim().ifEmpty { "Part ${i + 1}" },
                    shape = Shape3dType.fromId(item.optString("shape", Shape3dType.BOX.id)),
                    position = Vec3(
                        x = item.optDouble("px", 0.0).toFloat().coerceIn(-8f, 8f),
                        y = item.optDouble("py", 0.5).toFloat().coerceIn(-2f, 8f),
                        z = item.optDouble("pz", 0.0).toFloat().coerceIn(-8f, 8f)
                    ),
                    rotationDeg = Vec3(
                        x = item.optDouble("rx", 0.0).toFloat(),
                        y = item.optDouble("ry", 0.0).toFloat(),
                        z = item.optDouble("rz", 0.0).toFloat()
                    ),
                    scale = Vec3(
                        x = item.optDouble("sx", 1.0).toFloat().coerceIn(0.03f, 8f),
                        y = item.optDouble("sy", 1.0).toFloat().coerceIn(0.03f, 8f),
                        z = item.optDouble("sz", 1.0).toFloat().coerceIn(0.03f, 8f)
                    ),
                    colorHex = colorHex,
                    material = material,
                    roughness = item.optDouble("roughness", material.defaultRoughness.toDouble())
                        .toFloat().coerceIn(0.05f, 1f),
                    metalness = item.optDouble("metalness", material.defaultMetalness.toDouble())
                        .toFloat().coerceIn(0f, 1f),
                    emissiveIntensity = item.optDouble("emissiveIntensity", material.defaultEmissive.toDouble())
                        .toFloat().coerceIn(0f, 1f)
                )
            )
        }

        if (parts.isEmpty()) {
            error("Gemini returned zero valid 3D parts. Try describing the model more clearly.")
        }

        return Scene3d(
            name = name,
            category = category,
            description = description,
            parts = parts
        )
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }
}
