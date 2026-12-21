package com.example.data.remote

import android.content.Context
import android.util.Log
import com.example.data.audio.AudioWavUtil
import com.example.data.model.CustomVoiceProfile
import com.example.data.model.GeneratedVoiceClip
import com.example.data.model.VoiceLanguage
import com.example.data.model.VoicePersonality
import com.example.data.model.VoiceStylePreset
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerateContentResponse
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID

private const val TAG = "GeminiVoiceService"
private const val TTS_MODEL_NAME = "gemini-3.1-flash-tts-preview"
private const val TTS_TIMEOUT_MS = 55_000L
private const val ANALYZE_PRIMARY_MODEL = "gemini-4-hydrogen"
private const val ANALYZE_FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val ANALYZE_PRIMARY_TIMEOUT_MS = 25_000L
private const val ANALYZE_FALLBACK_TIMEOUT_MS = 35_000L

private val VOICE_TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val VOICE_NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val VOICE_TRANSIENT_PHRASES = listOf(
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

class GeminiVoiceService(private val appContext: Context) {

    private val voiceProfileSchema = Schema.obj(
        properties = mapOf(
            "baseVoiceName" to Schema.enumeration(
                values = VoicePersonality.entries.map { it.geminiVoiceName },
                description = "Closest matching prebuilt Gemini TTS voice personality"
            ),
            "pitch" to Schema.double(description = "Recommended pitch multiplier between 0.78 and 1.28"),
            "speed" to Schema.double(description = "Recommended speech rate multiplier between 0.80 and 1.25"),
            "stylePrompt" to Schema.string(description = "Concise vocal director prompt describing timbre, warmth, energy, breathiness, accent, and cadence to mimic"),
            "summary" to Schema.string(description = "1-2 friendly sentences summarizing the analyzed voice characteristics")
        )
    )

    private fun createAnalyzerModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = voiceProfileSchema
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryAnalyzer by lazy { createAnalyzerModel(ANALYZE_PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackAnalyzer by lazy { createAnalyzerModel(ANALYZE_FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    /**
     * Synthesizes real expressive AI speech using Gemini 3.1 Flash TTS (`gemini-3.1-flash-tts-preview`)
     * and writes a valid RIFF/WAVE `.wav` file to app-private cache storage for playback and export.
     */
    @OptIn(PublicPreviewAPI::class)
    suspend fun synthesizeSpeech(
        script: String,
        style: VoiceStylePreset,
        personality: VoicePersonality,
        language: VoiceLanguage,
        customProfile: CustomVoiceProfile?
    ): GeneratedVoiceClip {
        val cleanScript = script.trim()
        require(cleanScript.isNotEmpty()) { "Please enter a script for Asklea to speak." }

        val effectiveVoiceName = customProfile?.baseVoiceName ?: personality.geminiVoiceName
        val effectiveVoiceLabel = customProfile?.let { "${it.name} (${it.baseVoiceName})" } ?: personality.label

        val directionParts = mutableListOf(style.promptDirection)
        if (customProfile != null && customProfile.stylePrompt.isNotBlank()) {
            directionParts.add("Match this speaker style: ${customProfile.stylePrompt}")
        }
        val tagPrefix = if (style.inlineTag.isNotEmpty() && !cleanScript.startsWith("[")) {
            "${style.inlineTag} "
        } else ""
        val formattedPrompt = "Audio style direction: ${directionParts.joinToString(" ")}\nRead aloud verbatim in ${language.label}:\n$tagPrefix$cleanScript"

        val ttsModel = Firebase.ai.generativeModel(
            modelName = TTS_MODEL_NAME,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.AUDIO)
                speechConfig = SpeechConfig(
                    voice = Voice(effectiveVoiceName),
                    languageCode = language.bcp47
                )
            }
        )

        val (rawBytes, mimeType) = withTimeout(TTS_TIMEOUT_MS) {
            val response = ttsModel.generateContent(formattedPrompt)
            val audioParts = response.candidates.firstOrNull()
                ?.content?.parts
                ?.filterIsInstance<InlineDataPart>()
                ?.filter { it.mimeType.startsWith("audio/", ignoreCase = true) || it.inlineData.isNotEmpty() }
                .orEmpty()

            if (audioParts.isEmpty()) {
                val msg = response.text?.take(120).orEmpty()
                error(
                    if (msg.isNotBlank()) "Gemini returned text instead of audio: $msg"
                    else "Gemini TTS did not return audio data. Please try again."
                )
            }

            val stream = ByteArrayOutputStream()
            audioParts.forEach { part -> stream.write(part.inlineData) }
            stream.toByteArray() to audioParts.first().mimeType
        }

        if (rawBytes.isEmpty()) {
            error("Received empty audio stream from Gemini TTS.")
        }

        val sampleRate = AudioWavUtil.parseSampleRateFromMime(mimeType)
        val wavBytes = if (AudioWavUtil.isWavBytes(rawBytes)) {
            rawBytes
        } else {
            AudioWavUtil.wrapPcm16MonoToWav(rawBytes, sampleRate)
        }
        val durationMs = AudioWavUtil.computeWavDurationMs(wavBytes, sampleRate)

        val fileName = "vela_${style.id}_${UUID.randomUUID().toString().take(6)}.wav"
        val outPath = withContext(Dispatchers.IO) {
            val dir = File(appContext.filesDir, "voice_clips").apply { mkdirs() }
            // Keep cache tidy (max 12 most recent generated previews)
            dir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(11)?.forEach {
                runCatching { it.delete() }
            }
            val file = File(dir, fileName)
            file.writeBytes(wavBytes)
            file.absolutePath
        }

        return GeneratedVoiceClip(
            filePath = outPath,
            fileName = fileName,
            durationMs = durationMs,
            sampleRateHz = sampleRate,
            byteSize = wavBytes.size,
            label = cleanScript.take(42).trimEnd() + if (cleanScript.length > 42) "…" else "",
            voiceName = effectiveVoiceLabel,
            languageCode = language.bcp47,
            styleLabel = "${style.emoji} ${style.label}"
        )
    }

    /**
     * Analyzes a consented audio sample via Gemini multimodal audio understanding to build a
     * personalized voice profile (matching closest Gemini TTS voice, pitch, speed & vocal style).
     */
    suspend fun analyzeVoiceSample(
        profileName: String,
        audioBytes: ByteArray,
        mimeType: String,
        detectedPitchHz: Int,
        durationSec: Float
    ): CustomVoiceProfile {
        val cleanName = profileName.trim().ifEmpty { "My Voice" }
        require(audioBytes.isNotEmpty()) { "Voice sample is empty. Please record or import a short clip." }
        require(audioBytes.size <= 16 * 1024 * 1024) { "Audio sample must be under 16 MB." }

        val promptContent = content {
            inlineData(audioBytes, mimeType)
            text(
                buildString {
                    append("You are an expert voice casting director & vocal coach.\n")
                    append("Listen carefully to this consented speaker audio sample")
                    if (detectedPitchHz > 0) append(" (estimated fundamental pitch ~${detectedPitchHz} Hz")
                    if (durationSec > 0f) append(if (detectedPitchHz > 0) ", ${String.format(java.util.Locale.US, "%.1f", durationSec)}s)." else " (${String.format(java.util.Locale.US, "%.1f", durationSec)}s).")
                    else append(".")
                    append("\nChoose the closest matching prebuilt Gemini TTS voice personality from the schema enum, ")
                    append("recommend natural pitch & speed multipliers, describe the speaker's vocal timbre/energy/pacing ")
                    append("as a concise director prompt, and provide a friendly 1-2 sentence summary.")
                }
            )
        }

        val rawJson = try {
            withTimeout(ANALYZE_PRIMARY_TIMEOUT_MS) {
                collectStream(primaryAnalyzer.generateContentStream(promptContent))
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary voice analyzer timed out; falling back", e)
            withTimeout(ANALYZE_FALLBACK_TIMEOUT_MS) {
                collectStream(fallbackAnalyzer.generateContentStream(promptContent))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary voice analyzer hit transient failure; falling back", e)
            withTimeout(ANALYZE_FALLBACK_TIMEOUT_MS) {
                collectStream(fallbackAnalyzer.generateContentStream(promptContent))
            }
        }

        if (rawJson.isBlank()) error("Gemini returned an empty voice analysis.")
        val obj = JSONObject(rawJson)
        val matchedVoice = VoicePersonality.fromName(obj.optString("baseVoiceName")).geminiVoiceName
        val pitch = obj.optDouble("pitch", 1.0).toFloat().coerceIn(0.75f, 1.30f)
        val speed = obj.optDouble("speed", 1.0).toFloat().coerceIn(0.78f, 1.28f)
        val stylePrompt = obj.optString("stylePrompt", "Speak with natural warmth and clear articulation.").trim()
        val summary = obj.optString("summary", "Matched closest AI voice personality: $matchedVoice.").trim()

        return CustomVoiceProfile(
            id = "vp_${UUID.randomUUID().toString().take(8)}",
            name = cleanName.take(36),
            baseVoiceName = matchedVoice,
            stylePrompt = stylePrompt,
            pitch = pitch,
            speed = speed,
            summary = summary,
            detectedPitchHz = detectedPitchHz,
            createdAt = System.currentTimeMillis(),
            consentConfirmed = true
        )
    }

    private suspend fun collectStream(flow: Flow<GenerateContentResponse>): String {
        val sb = StringBuilder()
        flow.collect { chunk -> chunk.text?.let { sb.append(it) } }
        return sb.toString()
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || VOICE_NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return VOICE_TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
                VOICE_TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }
}
