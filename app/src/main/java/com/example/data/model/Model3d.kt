package com.example.data.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.HomeWork
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.ui.graphics.vector.ImageVector
import org.json.JSONArray
import org.json.JSONObject

enum class Model3dCategory(
    val id: String,
    val label: String,
    val emoji: String,
    val icon: ImageVector
) {
    VEHICLE("vehicle", "Vehicles", "🚗", Icons.Rounded.DirectionsCar),
    BUILDING("building", "Buildings", "🏠", Icons.Rounded.HomeWork),
    CHARACTER("character", "Characters", "🧍", Icons.Rounded.Person),
    CREATURE("creature", "Creatures", "🐉", Icons.Rounded.Pets),
    OBJECT("object", "Objects", "🧊", Icons.Rounded.ViewInAr);

    companion object {
        fun fromId(id: String?): Model3dCategory =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: OBJECT
    }
}

enum class Shape3dType(val id: String, val label: String) {
    BOX("box", "Box"),
    CYLINDER("cylinder", "Cylinder"),
    SPHERE("sphere", "Sphere"),
    CONE("cone", "Cone"),
    TORUS("torus", "Torus"),
    WEDGE("wedge", "Wedge"),
    CAPSULE("capsule", "Capsule");

    companion object {
        fun fromId(id: String?): Shape3dType =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: BOX
    }
}

enum class MaterialFinish(
    val id: String,
    val label: String,
    val defaultRoughness: Float,
    val defaultMetalness: Float,
    val defaultEmissive: Float,
    val opacity: Float = 1f
) {
    MATTE("matte", "Matte", 0.85f, 0.04f, 0.0f),
    METALLIC("metallic", "Metal", 0.24f, 0.92f, 0.0f),
    GLOSSY("glossy", "Glossy", 0.14f, 0.25f, 0.0f),
    GLASS("glass", "Glass", 0.08f, 0.15f, 0.0f, opacity = 0.42f),
    EMISSIVE("emissive", "Glow", 0.22f, 0.10f, 1.0f),
    WOOD("wood", "Wood", 0.78f, 0.02f, 0.0f),
    STONE("stone", "Stone", 0.92f, 0.03f, 0.0f);

    companion object {
        fun fromId(id: String?): MaterialFinish =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: GLOSSY
    }
}

enum class LightingPreset(
    val id: String,
    val label: String,
    val bgTopHex: String,
    val bgBottomHex: String,
    val gridHex: String,
    val keyColorHex: String,
    val fillColorHex: String,
    val rimColorHex: String,
    val defaultIntensity: Float,
    val defaultAmbient: Float,
    val isDarkBg: Boolean
) {
    STUDIO(
        id = "studio",
        label = "Studio",
        bgTopHex = "#1A2232",
        bgBottomHex = "#0D111A",
        gridHex = "#2E3B52",
        keyColorHex = "#FFF8EE",
        fillColorHex = "#8CB8FF",
        rimColorHex = "#9AD9FF",
        defaultIntensity = 1.15f,
        defaultAmbient = 0.28f,
        isDarkBg = true
    ),
    CYBERPUNK(
        id = "cyberpunk",
        label = "Cyberpunk",
        bgTopHex = "#120A24",
        bgBottomHex = "#060812",
        gridHex = "#2E1C54",
        keyColorHex = "#38E1FF",
        fillColorHex = "#FF4FD8",
        rimColorHex = "#6E7BFF",
        defaultIntensity = 1.25f,
        defaultAmbient = 0.20f,
        isDarkBg = true
    ),
    SUNSET(
        id = "sunset",
        label = "Sunset",
        bgTopHex = "#3D2130",
        bgBottomHex = "#1A1320",
        gridHex = "#5A3842",
        keyColorHex = "#FF9E64",
        fillColorHex = "#8C7AE6",
        rimColorHex = "#FFD194",
        defaultIntensity = 1.20f,
        defaultAmbient = 0.26f,
        isDarkBg = true
    ),
    DAYLIGHT(
        id = "daylight",
        label = "Daylight",
        bgTopHex = "#DCE9F7",
        bgBottomHex = "#B7CCE3",
        gridHex = "#8BA3BE",
        keyColorHex = "#FFFFFF",
        fillColorHex = "#B9D8FF",
        rimColorHex = "#FFEED2",
        defaultIntensity = 1.05f,
        defaultAmbient = 0.44f,
        isDarkBg = false
    ),
    NIGHT_GLOW(
        id = "night_glow",
        label = "Night",
        bgTopHex = "#090D18",
        bgBottomHex = "#03050A",
        gridHex = "#1E2940",
        keyColorHex = "#6E8EFF",
        fillColorHex = "#2D426E",
        rimColorHex = "#4FF0FF",
        defaultIntensity = 0.85f,
        defaultAmbient = 0.14f,
        isDarkBg = true
    )
}

enum class Export3dFormat(
    val ext: String,
    val label: String,
    val subtitle: String,
    val mimeType: String
) {
    GLB("glb", "GLB", "Binary glTF 2.0 · Colors & PBR", "model/gltf-binary"),
    OBJ("obj", "OBJ", "Wavefront ASCII · Editable mesh", "text/plain"),
    STL("stl", "STL", "ASCII solid · 3D printing ready", "model/stl")
}

data class Vec3(
    val x: Float = 0f,
    val y: Float = 0f,
    val z: Float = 0f
)

data class Part3d(
    val id: String,
    val name: String,
    val shape: Shape3dType,
    val position: Vec3,
    val rotationDeg: Vec3,
    val scale: Vec3,
    val colorHex: String,
    val material: MaterialFinish,
    val roughness: Float = material.defaultRoughness,
    val metalness: Float = material.defaultMetalness,
    val emissiveIntensity: Float = material.defaultEmissive
)

/**
 * Holds geometry imported directly from an existing Wavefront .OBJ file.
 * Positions are flattened [x0,y0,z0,...] and indices are triangle triplets [i0,i1,i2,...].
 */
data class RawImportedMesh(
    val sourceFileName: String,
    val vertices: FloatArray,
    val indices: IntArray,
    val colorHex: String = "#A8B8CE",
    val material: MaterialFinish = MaterialFinish.GLOSSY,
    val roughness: Float = MaterialFinish.GLOSSY.defaultRoughness,
    val metalness: Float = MaterialFinish.GLOSSY.defaultMetalness,
    val emissiveIntensity: Float = 0f
) {
    val vertexCount: Int get() = vertices.size / 3
    val triangleCount: Int get() = indices.size / 3
}

data class Scene3d(
    val name: String,
    val category: Model3dCategory,
    val description: String,
    val parts: List<Part3d>,
    val importedMesh: RawImportedMesh? = null
) {
    fun toCompactJson(): String {
        val partsArray = JSONArray()
        parts.forEach { part ->
            partsArray.put(
                JSONObject().apply {
                    put("name", part.name)
                    put("shape", part.shape.id)
                    put("px", part.position.x.toDouble())
                    put("py", part.position.y.toDouble())
                    put("pz", part.position.z.toDouble())
                    put("rx", part.rotationDeg.x.toDouble())
                    put("ry", part.rotationDeg.y.toDouble())
                    put("rz", part.rotationDeg.z.toDouble())
                    put("sx", part.scale.x.toDouble())
                    put("sy", part.scale.y.toDouble())
                    put("sz", part.scale.z.toDouble())
                    put("colorHex", part.colorHex)
                    put("material", part.material.id)
                    put("roughness", part.roughness.toDouble())
                    put("metalness", part.metalness.toDouble())
                    put("emissiveIntensity", part.emissiveIntensity.toDouble())
                }
            )
        }
        return JSONObject().apply {
            put("name", name)
            put("category", category.id)
            put("description", description)
            put("parts", partsArray)
        }.toString()
    }
}

sealed interface TextTo3dUiState {
    data object Idle : TextTo3dUiState
    data class Loading(val status: String) : TextTo3dUiState
    data class Success(val scene: Scene3d) : TextTo3dUiState
    data class Error(val message: String) : TextTo3dUiState
}

data class Starter3dIdea(
    val label: String,
    val prompt: String,
    val category: Model3dCategory
)

val DEFAULT_3D_STARTERS: List<Starter3dIdea> = listOf(
    Starter3dIdea(
        label = "Futuristic sports car",
        prompt = "Futuristic sports car with sleek aerodynamic body, dark glass canopy, wide rear spoiler, metallic wheels, and glowing blue neon headlights & underglow strips",
        category = Model3dCategory.VEHICLE
    ),
    Starter3dIdea(
        label = "Modern glass villa",
        prompt = "Modern two-story glass hillside villa with wooden deck, glowing warm interior lights, cantilevered roof, stone base, and rooftop pool",
        category = Model3dCategory.BUILDING
    ),
    Starter3dIdea(
        label = "Sci-fi robot hero",
        prompt = "Stylized futuristic robot character with glowing cyan visor, armored chest plate, articulated arms and legs, shoulder pauldrons, and jetpack",
        category = Model3dCategory.CHARACTER
    ),
    Starter3dIdea(
        label = "Winged fire dragon",
        prompt = "Majestic low-poly fire dragon creature with spread wings, curved horns, glowing orange chest core, armored tail spikes, and sturdy legs",
        category = Model3dCategory.CREATURE
    ),
    Starter3dIdea(
        label = "Cyberpunk drone",
        prompt = "Sleek quad-rotor cyberpunk delivery drone with glowing magenta thrusters, front optical sensor lens, carbon body frame, and landing skids",
        category = Model3dCategory.OBJECT
    )
)

val MATERIAL_COLOR_SWATCHES: List<String> = listOf(
    "#00E5FF", // Neon cyan
    "#2E6BFF", // Electric blue
    "#7C4DFF", // Plasma violet
    "#FF4FD8", // Cyberpunk magenta
    "#FF5252", // Racing red
    "#FF9E44", // Sunset amber
    "#FFD740", // Solar gold
    "#2EE59D", // Emerald mint
    "#F4F7FC", // Pearl white
    "#8E9AB0", // Titanium silver
    "#3B4454", // Gunmetal
    "#181C24", // Obsidian
    "#9C6B43", // Warm oak wood
    "#828994"  // Concrete stone
)

fun normalizeColorHex(raw: String?, fallback: String = "#4B8BFF"): String {
    val clean = raw.orEmpty().trim().removePrefix("#")
    return if (clean.length == 6 && clean.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) {
        "#${clean.uppercase()}"
    } else if (clean.length == 3 && clean.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) {
        val r = clean[0]
        val g = clean[1]
        val b = clean[2]
        "#${r}${r}${g}${g}${b}${b}".uppercase()
    } else {
        fallback
    }
}

fun hexToRgbFloat(hex: String): Triple<Float, Float, Float> {
    val normalized = normalizeColorHex(hex).removePrefix("#")
    val r = normalized.substring(0, 2).toInt(16) / 255f
    val g = normalized.substring(2, 4).toInt(16) / 255f
    val b = normalized.substring(4, 6).toInt(16) / 255f
    return Triple(r, g, b)
}

fun sanitizeFileStem(name: String): String {
    val cleaned = name.lowercase()
        .replace(Regex("[^a-z0-9]+"), "_")
        .trim('_')
    return cleaned.take(40).ifEmpty { "vela_model" }
}

val DEFAULT_STARTER_ICON_FALLBACK: ImageVector = Icons.Rounded.AutoAwesome
