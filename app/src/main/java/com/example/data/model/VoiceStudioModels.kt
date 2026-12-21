package com.example.data.model

import org.json.JSONArray
import org.json.JSONObject

enum class VoiceStylePreset(
    val id: String,
    val label: String,
    val emoji: String,
    val promptDirection: String,
    val inlineTag: String,
    val defaultPitch: Float,
    val defaultSpeed: Float
) {
    NATURAL(
        id = "natural",
        label = "Natural",
        emoji = "🗣️",
        promptDirection = "Speak naturally, warmly, and conversationally with smooth human pacing.",
        inlineTag = "",
        defaultPitch = 1.00f,
        defaultSpeed = 1.00f
    ),
    WHISPER(
        id = "whisper",
        label = "Whisper",
        emoji = "🤫",
        promptDirection = "Whisper softly and intimately, breathy and hushed, as if sharing a secret close to the microphone.",
        inlineTag = "[whispers]",
        defaultPitch = 0.94f,
        defaultSpeed = 0.88f
    ),
    EXCITED(
        id = "excited",
        label = "Excited",
        emoji = "📢",
        promptDirection = "Speak loudly with bursting excitement, high energy, bright inflection, and lively pace!",
        inlineTag = "[excited]",
        defaultPitch = 1.12f,
        defaultSpeed = 1.14f
    ),
    LAUGHING(
        id = "laughing",
        label = "Laughing",
        emoji = "😂",
        promptDirection = "Speak cheerfully while chuckling and laughing warmly between phrases, full of genuine amusement.",
        inlineTag = "[laughs]",
        defaultPitch = 1.08f,
        defaultSpeed = 1.04f
    ),
    SAD(
        id = "sad",
        label = "Sad",
        emoji = "😢",
        promptDirection = "Speak softly with deep sadness, tender vulnerability, gentle pauses, and a slight emotional tremor.",
        inlineTag = "[sad]",
        defaultPitch = 0.90f,
        defaultSpeed = 0.86f
    ),
    CALM(
        id = "calm",
        label = "Calm",
        emoji = "😎",
        promptDirection = "Speak calmly, smoothly, and confidently with relaxed poise and steady, reassuring authority.",
        inlineTag = "[calm]",
        defaultPitch = 0.96f,
        defaultSpeed = 0.94f
    ),
    DRAMATIC(
        id = "dramatic",
        label = "Dramatic",
        emoji = "🎭",
        promptDirection = "Deliver this like a theatrical movie trailer narrator — intense, resonant, suspenseful pauses, vivid emotion.",
        inlineTag = "[dramatic]",
        defaultPitch = 0.88f,
        defaultSpeed = 0.90f
    ),
    STORYTELLER(
        id = "storyteller",
        label = "Storyteller",
        emoji = "📖",
        promptDirection = "Narrate like a captivating audiobook storyteller with rich color, wonder, and expressive rhythm.",
        inlineTag = "[warm]",
        defaultPitch = 1.00f,
        defaultSpeed = 0.94f
    ),
    NEWS(
        id = "news",
        label = "Anchor",
        emoji = "🎙️",
        promptDirection = "Deliver with crisp, articulate broadcast-journalist clarity and poised pacing.",
        inlineTag = "",
        defaultPitch = 1.00f,
        defaultSpeed = 1.06f
    )
}

enum class VoicePersonality(
    val geminiVoiceName: String,
    val label: String,
    val vibe: String,
    val emoji: String
) {
    KORE("Kore", "Kore", "Firm & clear", "💎"),
    PUCK("Puck", "Puck", "Upbeat & lively", "⚡"),
    AOEDE("Aoede", "Aoede", "Breezy & warm", "🌿"),
    CHARON("Charon", "Charon", "Deep & informative", "🌌"),
    FENRIR("Fenrir", "Fenrir", "Bold & excitable", "🔥"),
    ZEPHYR("Zephyr", "Zephyr", "Bright & friendly", "☀️"),
    ORUS("Orus", "Orus", "Grounded & firm", "🪨"),
    LEDA("Leda", "Leda", "Youthful & soft", "✨"),
    SULAFAT("Sulafat", "Sulafat", "Gentle & expressive", "🌙"),
    SADACHBIA("Sadachbia", "Sadachbia", "Crisp & energetic", "🎯");

    companion object {
        fun fromName(name: String?): VoicePersonality =
            entries.firstOrNull { it.geminiVoiceName.equals(name, ignoreCase = true) } ?: KORE
    }
}

enum class VoiceLanguage(
    val bcp47: String,
    val label: String,
    val flag: String,
    val samplePhrase: String
) {
    EN_US("en-US", "English (US)", "🇺🇸", "Hey there! Listen to how naturally Asklea brings this story to life."),
    EN_GB("en-GB", "English (UK)", "🇬🇧", "Good evening. Welcome to a remarkably expressive voiceover experience."),
    ES_US("es-US", "Español", "🇪🇸", "¡Hola! Escucha cómo Asklea puede hablar con emoción, calma o mucha energía."),
    FR_FR("fr-FR", "Français", "🇫🇷", "Bonjour ! Découvrez une voix naturelle et expressive avec Asklea."),
    DE_DE("de-DE", "Deutsch", "🇩🇪", "Hallo! Hör dir an, wie ausdrucksstark Asklea diese Geschichte vorliest."),
    IT_IT("it-IT", "Italiano", "🇮🇹", "Ciao! Ascolta come Asklea trasforma le parole in una voce viva."),
    PT_BR("pt-BR", "Português", "🇧🇷", "Olá! Ouça como a Asklea dá vida e emoção a qualquer história."),
    HI_IN("hi-IN", "हिन्दी", "🇮🇳", "नमस्ते! सुनिए एस्क्लिया कितनी स्वाभाविक और भावनात्मक आवाज़ में बोलती है।"),
    JA_JP("ja-JP", "日本語", "🇯🇵", "こんにちは！Askleaが感情豊かにこの物語を読み上げます。"),
    KO_KR("ko-KR", "한국어", "🇰🇷", "안녕하세요! 애스클리아가 생생한 감정으로 이야기를 들려드려요."),
    ZH_CN("zh-CN", "中文", "🇨🇳", "你好！听听 Asklea 如何用自然且富有情感的声音演绎这段文字。"),
    AR_XA("ar-XA", "العربية", "🇸🇦", "مرحبًا! استمع إلى كيف تقرأ أسكليا هذه القصة بأسلوب معبّر وطبيعي.")
}

data class CustomVoiceProfile(
    val id: String,
    val name: String,
    val baseVoiceName: String,
    val stylePrompt: String,
    val pitch: Float,
    val speed: Float,
    val summary: String,
    val detectedPitchHz: Int,
    val createdAt: Long,
    val consentConfirmed: Boolean
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("baseVoiceName", baseVoiceName)
        put("stylePrompt", stylePrompt)
        put("pitch", pitch.toDouble())
        put("speed", speed.toDouble())
        put("summary", summary)
        put("detectedPitchHz", detectedPitchHz)
        put("createdAt", createdAt)
        put("consentConfirmed", consentConfirmed)
    }

    companion object {
        fun fromJson(obj: JSONObject): CustomVoiceProfile = CustomVoiceProfile(
            id = obj.optString("id"),
            name = obj.optString("name", "Custom Voice"),
            baseVoiceName = obj.optString("baseVoiceName", VoicePersonality.KORE.geminiVoiceName),
            stylePrompt = obj.optString("stylePrompt", ""),
            pitch = obj.optDouble("pitch", 1.0).toFloat().coerceIn(0.65f, 1.45f),
            speed = obj.optDouble("speed", 1.0).toFloat().coerceIn(0.65f, 1.50f),
            summary = obj.optString("summary", ""),
            detectedPitchHz = obj.optInt("detectedPitchHz", 0),
            createdAt = obj.optLong("createdAt", 0L),
            consentConfirmed = obj.optBoolean("consentConfirmed", true)
        )

        fun listToJson(list: List<CustomVoiceProfile>): String =
            JSONArray().apply { list.forEach { put(it.toJson()) } }.toString()

        fun listFromJson(raw: String?): List<CustomVoiceProfile> {
            if (raw.isNullOrBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                (0 until arr.length()).mapNotNull { i ->
                    arr.optJSONObject(i)?.let { fromJson(it) }
                }
            }.getOrDefault(emptyList())
        }
    }
}

data class GeneratedVoiceClip(
    val filePath: String,
    val fileName: String,
    val durationMs: Int,
    val sampleRateHz: Int,
    val byteSize: Int,
    val label: String,
    val voiceName: String,
    val languageCode: String,
    val styleLabel: String
)

sealed interface VoiceStudioUiState {
    data object Idle : VoiceStudioUiState
    data class Loading(val status: String) : VoiceStudioUiState
    data class Success(val clip: GeneratedVoiceClip) : VoiceStudioUiState
    data class Error(val message: String) : VoiceStudioUiState
}

sealed interface VoiceCloneUiState {
    data object Idle : VoiceCloneUiState
    data class Analyzing(val status: String) : VoiceCloneUiState
    data class Created(val profile: CustomVoiceProfile) : VoiceCloneUiState
    data class Error(val message: String) : VoiceCloneUiState
}

val EXPRESSION_INSERT_TAGS: List<Pair<String, String>> = listOf(
    "Whisper" to "[whispers]",
    "Laugh" to "[laughs]",
    "Giggle" to "[giggles]",
    "Sigh" to "[sighs]",
    "Gasp" to "[gasp]",
    "Excited" to "[excited]",
    "Cry" to "[crying]",
    "Pause" to "[short pause]"
)

val VOICE_STORY_STARTERS: List<Pair<String, String>> = listOf(
    "Dramatic story" to "The giant iron doors creaked open... [short pause] Nobody had stepped inside the clocktower for a hundred years. [whispers] And yet, the pendulum was still swinging.",
    "Excited launch" to "[excited] Oh my gosh, we finally did it! [laughs] Welcome to the biggest update Asklea has ever launched — let's dive right in!",
    "Whisper mystery" to "[whispers] Don't look behind you... stay completely still. [short pause] Did you hear that soft tap on the window?",
    "Calm meditation" to "[calm] Take a slow, deep breath in... hold it softly... [sighs] and let every ounce of tension drift away.",
    "Emotional farewell" to "[sad] I kept telling myself I was ready to say goodbye... [short pause] but standing here now, I just wish we had one more afternoon."
)
