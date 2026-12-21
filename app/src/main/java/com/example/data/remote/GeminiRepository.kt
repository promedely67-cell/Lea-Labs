package com.example.data.remote

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.example.data.model.AiMode
import com.example.data.model.ChatMessageItem
import com.example.data.model.ModelSpeed
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.max

private const val TAG = "GeminiRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val FOLLOWUP_TIMEOUT_MS = 12_000L
private const val MAX_IMAGE_DIMENSION = 1024
private const val JPEG_QUALITY = 85

private const val MODEL_PRIMARY = "gemini-4-hydrogen"
private const val MODEL_FALLBACK = "gemini-3.5-flash-lite"

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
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

data class StreamReplyResult(
    val text: String,
    val modelLabel: String
)

class GeminiRepository(private val appContext: Context) {

    private val modelCache = ConcurrentHashMap<String, GenerativeModel>()

    private val followUpSchema = Schema.obj(
        properties = mapOf(
            "suggestions" to Schema.array(
                items = Schema.string(description = "A concise follow-up question or next step (under 8 words)"),
                description = "Exactly 3 relevant follow-up prompts the user might tap next"
            )
        )
    )

    private val followUpModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_FALLBACK,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = followUpSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    private fun buildSystemPrompt(mode: AiMode, selectedLanguageIds: List<String>): String {
        val selectedNames = selectedLanguageIds.mapNotNull { id ->
            com.example.data.model.SUPPORTED_LANGUAGES_BY_ID[id]?.let { "${it.name} (fence: ```${it.fenceTag})" }
        }
        val baseCatalog = buildString {
            append(mode.systemPrompt)
            if (mode == AiMode.GENERAL || mode == AiMode.HTML || mode == AiMode.APP_BUILDER) {
                append("\n\nDIRECT DOWNLOADABLE APP RULE: Whenever the user asks you to create, build, or make an app, game, tool, calculator, tracker, timer, or website, respond with a short 2-3 bullet feature summary (no walls of code explanations) followed by ONE complete, polished, offline-ready self-contained HTML5 document inside ```html ... ``` with a clear short <title>Name</title> tag, embedded <style> and <script>, zero external CDN links, and responsive phone/PC UI. Asklea automatically hides the code and turns it into a direct launchable & downloadable App Card (Play, Save to My Apps, Pin Shortcut, .html, PWA .zip, and GitHub APK Build Kit).")
            }
            append("\n\nSupported Programming Languages (all 40 — you can answer in, explain, debug, and seamlessly combine ANY of them): ")
            append(com.example.data.model.ALL_40_LANGUAGES_SUMMARY)
            append(".")
        }
        if (selectedNames.isEmpty()) return baseCatalog
        return buildString {
            append(baseCatalog)
            append("\n\nACTIVE COMBINED LANGUAGE STACK: ")
            append(selectedNames.joinToString(", "))
            append(". Prioritize answering and writing clean, runnable code using ALL selected languages together where relevant! Label each fenced code block accurately with its language name, explain briefly how the languages connect/work together (e.g., data flow, compilation, or integration), and keep every code block free of unnecessary emojis inside syntax.")
        }
    }

    private fun getOrCreateModel(
        modelName: String,
        level: ThinkingLevel,
        levelKey: String,
        mode: AiMode,
        selectedLanguageIds: List<String>
    ): GenerativeModel {
        val langKey = selectedLanguageIds.sorted().joinToString(",")
        val key = "$modelName:$levelKey:${mode.id}:$langKey"
        return modelCache.getOrPut(key) {
            Firebase.ai.generativeModel(
                modelName = modelName,
                generationConfig = generationConfig {
                    thinkingConfig = thinkingConfig {
                        thinkingLevel = level
                    }
                },
                systemInstruction = content {
                    text(buildSystemPrompt(mode, selectedLanguageIds))
                }
            )
        }
    }

    private fun resolvePrimaryAndFallback(
        mode: AiMode,
        speed: ModelSpeed,
        selectedLanguageIds: List<String>
    ): Pair<Pair<GenerativeModel, String>, Pair<GenerativeModel, String>?> {
        return when (speed) {
            ModelSpeed.FAST -> {
                val fastModel = getOrCreateModel(
                    MODEL_FALLBACK,
                    ThinkingLevel.MINIMAL,
                    "minimal",
                    mode,
                    selectedLanguageIds
                )
                (fastModel to "Fast") to null
            }

            ModelSpeed.SMART -> {
                val primary = getOrCreateModel(
                    MODEL_PRIMARY,
                    ThinkingLevel.LOW,
                    "low",
                    mode,
                    selectedLanguageIds
                )
                val fallback = getOrCreateModel(
                    MODEL_FALLBACK,
                    ThinkingLevel.MINIMAL,
                    "minimal",
                    mode,
                    selectedLanguageIds
                )
                (primary to "Smart") to (fallback to "Fast (Fallback)")
            }

            ModelSpeed.DEEP -> {
                val primary = getOrCreateModel(
                    MODEL_PRIMARY,
                    ThinkingLevel.MEDIUM,
                    "medium",
                    mode,
                    selectedLanguageIds
                )
                val fallback = getOrCreateModel(
                    MODEL_FALLBACK,
                    ThinkingLevel.MINIMAL,
                    "minimal",
                    mode,
                    selectedLanguageIds
                )
                (primary to "Deep") to (fallback to "Fast (Fallback)")
            }
        }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    suspend fun streamReply(
        mode: AiMode,
        speed: ModelSpeed,
        selectedLanguageIds: List<String>,
        history: List<ChatMessageItem>,
        promptText: String,
        imagePath: String?,
        onStatus: suspend (String) -> Unit,
        onChunk: suspend (String, String) -> Unit
    ): StreamReplyResult {
        val (primaryPair, fallbackPair) = resolvePrimaryAndFallback(mode, speed, selectedLanguageIds)
        val chatHistory = buildHistoryContents(history)
        val userContent = buildUserContent(promptText, imagePath)

        suspend fun executeAttempt(
            model: GenerativeModel,
            label: String,
            timeoutMs: Long
        ): StreamReplyResult {
            return withTimeout(timeoutMs) {
                val chat = model.startChat(history = chatHistory)
                val buffer = StringBuilder()
                chat.sendMessageStream(userContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        onChunk(buffer.toString(), label)
                    }
                }
                StreamReplyResult(text = buffer.toString(), modelLabel = label)
            }
        }

        if (fallbackPair == null) {
            return executeAttempt(primaryPair.first, primaryPair.second, FALLBACK_TIMEOUT_MS)
        }

        try {
            return executeAttempt(primaryPair.first, primaryPair.second, PRIMARY_TIMEOUT_MS)
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
            onStatus("Switching to fast model…")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient failure; falling back", e)
            onStatus("Switching to fast model…")
        }

        return executeAttempt(fallbackPair.first, fallbackPair.second, FALLBACK_TIMEOUT_MS)
    }

    suspend fun generateFollowUpSuggestions(
        mode: AiMode,
        lastUserPrompt: String,
        lastAssistantReply: String,
        selectedLanguageIds: List<String> = emptyList()
    ): List<String> {
        return try {
            val activeLangs = selectedLanguageIds.mapNotNull {
                com.example.data.model.SUPPORTED_LANGUAGES_BY_ID[it]?.name
            }
            val prompt = buildString {
                append("Mode: ").append(mode.label).append('\n')
                if (activeLangs.isNotEmpty()) {
                    append("Active Language Stack: ").append(activeLangs.joinToString(", ")).append('\n')
                }
                append("User asked: ").append(lastUserPrompt.take(400)).append('\n')
                append("Assistant answered: ").append(lastAssistantReply.take(900)).append('\n')
                append("Return 3 short, natural, genuinely useful follow-up prompts the user can tap next. Prefix each with 1 fitting emoji and keep each under 8 words.")
            }
            val rawJson = withTimeout(FOLLOWUP_TIMEOUT_MS) {
                val buffer = StringBuilder()
                followUpModel.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (rawJson.isBlank()) return emptyList()
            val obj = JSONObject(rawJson)
            val arr = obj.optJSONArray("suggestions") ?: return emptyList()
            (0 until arr.length())
                .mapNotNull { arr.optString(it).trim().takeIf(String::isNotEmpty) }
                .take(3)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Follow-up suggestions skipped", e)
            emptyList()
        }
    }

    private suspend fun buildHistoryContents(history: List<ChatMessageItem>): List<Content> =
        withContext(Dispatchers.IO) {
            history
                .filter { !it.isError && (it.text.isNotBlank() || it.imagePath != null) }
                .takeLast(24)
                .map { msg ->
                    val role = if (msg.isUser) "user" else "model"
                    val bitmap = if (msg.isUser && msg.imagePath != null) {
                        decodeBitmapFromFile(msg.imagePath)
                    } else {
                        null
                    }
                    content(role) {
                        if (bitmap != null) {
                            image(bitmap)
                        }
                        if (msg.text.isNotBlank()) {
                            text(msg.text)
                        } else if (bitmap != null) {
                            text("Please analyze this image.")
                        }
                    }
                }
        }

    private suspend fun buildUserContent(promptText: String, imagePath: String?): Content =
        withContext(Dispatchers.IO) {
            val bitmap = imagePath?.let { decodeBitmapFromFile(it) }
            content("user") {
                if (bitmap != null) {
                    image(bitmap)
                }
                val textPayload = promptText.ifBlank { "Please analyze this image in detail." }
                text(textPayload)
            }
        }

    suspend fun saveCompressedAttachment(uri: Uri, incognito: Boolean = false): String =
        withContext(Dispatchers.IO) {
            val dirName = if (incognito) "incognito_tmp" else "attachments"
            val targetDir = File(if (incognito) appContext.cacheDir else appContext.filesDir, dirName)
                .apply { mkdirs() }
            val targetFile = File(targetDir, "img_${UUID.randomUUID()}.jpg")

            val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            appContext.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOptions)
            } ?: error("Unable to open image stream")

            val sampleSize = calculateInSampleSize(
                boundsOptions.outWidth,
                boundsOptions.outHeight,
                MAX_IMAGE_DIMENSION
            )

            val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = appContext.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            } ?: error("Unable to decode selected image")

            val scaled = scaleDownIfNeeded(decoded, MAX_IMAGE_DIMENSION)
            FileOutputStream(targetFile).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            }
            if (scaled !== decoded) {
                decoded.recycle()
            }
            scaled.recycle()
            targetFile.absolutePath
        }

    suspend fun saveBitmapAttachment(bitmap: Bitmap, incognito: Boolean = false): String =
        withContext(Dispatchers.IO) {
            val dirName = if (incognito) "incognito_tmp" else "attachments"
            val targetDir = File(if (incognito) appContext.cacheDir else appContext.filesDir, dirName)
                .apply { mkdirs() }
            val targetFile = File(targetDir, "cam_${UUID.randomUUID()}.jpg")
            val scaled = scaleDownIfNeeded(bitmap, MAX_IMAGE_DIMENSION)
            FileOutputStream(targetFile).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            }
            if (scaled !== bitmap) {
                scaled.recycle()
            }
            targetFile.absolutePath
        }

    fun deleteAttachmentFile(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching {
            val file = File(path)
            if (file.exists()) {
                file.delete()
            }
        }.onFailure {
            Log.w(TAG, "Failed to delete attachment file: $path", it)
        }
    }

    fun clearIncognitoCache() {
        runCatching {
            val dir = File(appContext.cacheDir, "incognito_tmp")
            if (dir.exists()) {
                dir.deleteRecursively()
            }
        }.onFailure {
            Log.w(TAG, "Failed to clear incognito cache", it)
        }
    }

    private fun decodeBitmapFromFile(path: String): Bitmap? {
        return runCatching {
            val file = File(path)
            if (!file.exists()) return null
            BitmapFactory.decodeFile(file.absolutePath)
        }.onFailure {
            Log.w(TAG, "Could not decode image at $path", it)
        }.getOrNull()
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var inSampleSize = 1
        val largest = max(width, height)
        if (largest > maxDim) {
            val half = largest / 2
            while (half / inSampleSize >= maxDim) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val largest = max(bitmap.width, bitmap.height)
        if (largest <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / largest.toFloat()
        val targetWidth = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val targetHeight = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetWidth, targetHeight, true)
    }
}
