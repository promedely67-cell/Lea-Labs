package com.example.data.remote

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import com.example.data.model.ComputerActionPlan
import com.example.data.model.ComputerActionStep
import com.example.data.model.ComputerGeneratedArtifact
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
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

private const val TAG = "GeminiMediaService"
private const val IMAGE_MODEL_NAME = "gemini-nano-banana-2.1"
private const val PLAN_PRIMARY_MODEL = "gemini-4-hydrogen"
private const val PLAN_FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val IMAGE_GEN_TIMEOUT_MS = 60_000L
private const val PLAN_PRIMARY_TIMEOUT_MS = 25_000L
private const val PLAN_FALLBACK_TIMEOUT_MS = 35_000L

private val MEDIA_TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val MEDIA_NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val MEDIA_TRANSIENT_PHRASES = listOf(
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

class GeminiMediaService(private val appContext: Context) {

    private val imageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = IMAGE_MODEL_NAME,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    private val computerPlanSchema = Schema.obj(
        properties = mapOf(
            "summary" to Schema.string(description = "1-2 sentence overview of the authorized workflow"),
            "screenAnalysis" to Schema.string(description = "If a screenshot is attached, describe visible buttons, menus, inputs, tabs, or text. Empty string if no screenshot."),
            "riskLevel" to Schema.enumeration(
                values = listOf("LOW", "MEDIUM", "HIGH"),
                description = "Overall workflow risk level"
            ),
            "safetyNote" to Schema.string(description = "Key security or privacy precaution before executing"),
            "suggestedUrl" to Schema.string(description = "Optional https:// URL for website navigation or web search, else empty string"),
            "hasArtifact" to Schema.boolean(description = "True if this workflow creates a complete real file (HTML website, Markdown/text doc, or source code file)"),
            "artifactFileName" to Schema.string(description = "File name like index.html, roadmap.md, or app.py when hasArtifact is true, else empty"),
            "artifactFolder" to Schema.string(description = "Folder name like websites, docs, code, scripts, or notes"),
            "artifactContent" to Schema.string(description = "Complete ready-to-save file content (e.g. FULL responsive single-file HTML5 website with embedded CSS & JS, or complete document/code). Empty when hasArtifact is false."),
            "scriptLanguage" to Schema.string(description = "Script language such as python, bash, or powershell"),
            "automationScript" to Schema.string(description = "Complete clean starter desktop automation script (Playwright, PyAutoGUI, Bash, or PowerShell)"),
            "steps" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "index" to Schema.integer(description = "1-based step number"),
                        "action" to Schema.string(description = "Action verb: CREATE_FILE, EDIT_FILE, ORGANIZE_FOLDER, DELETE_FILE, OPEN_PREVIEW, OPEN_URL, SEARCH_WEB, SEND_MESSAGE, PURCHASE, CLICK, TYPE, SWITCH_APP, NAVIGATE, or VERIFY"),
                        "target" to Schema.string(description = "UI element, file path, URL, app, window, or command target"),
                        "details" to Schema.string(description = "Exact instruction, search query, URL, or input value"),
                        "needsApproval" to Schema.boolean(description = "MANDATORY true for DELETE_FILE, PURCHASE, SEND_MESSAGE, overwriting existing files, submitting forms, or any sensitive/external action"),
                        "sensitivityReason" to Schema.string(description = "Short reason when needsApproval is true, e.g. 'Deletes files', 'Sends an external message', 'Makes a purchase', else empty"),
                        "executableOnDevice" to Schema.boolean(description = "True for CREATE_FILE, ORGANIZE_FOLDER, OPEN_PREVIEW, OPEN_URL, SEARCH_WEB, SEND_MESSAGE, DELETE_FILE, PURCHASE")
                    )
                ),
                description = "Ordered step-by-step multi-step workflow (4 to 10 steps)"
            )
        )
    )

    private fun createPlanModel(modelName: String, level: ThinkingLevel) =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = computerPlanSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryPlanModel by lazy { createPlanModel(PLAN_PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackPlanModel by lazy { createPlanModel(PLAN_FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    /**
     * Generates a new image from text OR performs surgical editing on [sourceImagePath].
     * Surfaces authentic exceptions (App Check, quota, network, timeout) — never returns fake drawings.
     */
    suspend fun generateOrEditImage(
        sourceImagePath: String?,
        instruction: String
    ): String {
        val prompt = instruction.trim()
        require(prompt.isNotEmpty()) { "Please enter an edit or image description." }

        val inputBitmap: Bitmap? = withContext(Dispatchers.IO) {
            sourceImagePath?.let { path ->
                val file = File(path)
                if (!file.exists()) {
                    throw IllegalStateException("Selected photo is no longer available. Please pick it again.")
                }
                BitmapFactory.decodeFile(file.absolutePath)
                    ?: throw IllegalStateException("Couldn’t read the selected photo. Try another image.")
            }
        }

        try {
            val bitmap = withTimeout(IMAGE_GEN_TIMEOUT_MS) {
                val response = if (inputBitmap != null) {
                    imageModel.generateContent(
                        content {
                            image(inputBitmap)
                            text(
                                "Perform this precise, surgical image edit while preserving everything else naturally and faithfully: $prompt"
                            )
                        }
                    )
                } else {
                    imageModel.generateContent(prompt)
                }
                response.candidates.firstOrNull()
                    ?.content?.parts?.filterIsInstance<ImagePart>()
                    ?.firstOrNull()?.image
            } ?: error("No image was returned by Gemini. Try rephrasing your prompt.")

            return withContext(Dispatchers.IO) {
                val dir = File(appContext.filesDir, "edited_images").apply { mkdirs() }
                val outFile = File(dir, "vela_edit_${UUID.randomUUID()}.png")
                FileOutputStream(outFile).use { stream ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 95, stream)
                }
                bitmap.recycle()
                outFile.absolutePath
            }
        } finally {
            inputBitmap?.recycle()
        }
    }

    /**
     * Builds a structured Autonomous Computer Use action plan + runnable script via Gemini JSON schema.
     */
    suspend fun generateComputerUsePlan(
        goal: String,
        targetOs: String,
        screenshotPath: String?
    ): ComputerActionPlan {
        val cleanGoal = goal.trim()
        require(cleanGoal.isNotEmpty()) { "Please describe what you want automated." }

        val screenshot: Bitmap? = withContext(Dispatchers.IO) {
            screenshotPath?.let { path ->
                val file = File(path)
                if (!file.exists()) {
                    throw IllegalStateException("Attached screenshot is no longer available. Please attach it again.")
                }
                BitmapFactory.decodeFile(file.absolutePath)
                    ?: throw IllegalStateException("Couldn’t read the attached screenshot. Try another image.")
            }
        }

        val promptContent = content {
            if (screenshot != null) {
                image(screenshot)
            }
            text(
                buildString {
                    append("You are Asklea's authorized Autonomous Computer Use agent targeting ").append(targetOs).append(".\n")
                    append("User Goal: ").append(cleanGoal).append("\n")
                    if (screenshot != null) {
                        append("IMPORTANT: Carefully inspect the attached screenshot. Populate screenAnalysis describing the visible buttons, menus, inputs, tabs, or text you see, and reference them accurately in the steps.\n")
                    }
                    append("CAPABILITIES & RULES:\n")
                    append("1. If the user wants a website/HTML page, document, note, README, or code file created (e.g. 'create an HTML website and open it in my browser'), set hasArtifact=true and write the COMPLETE, polished, working content into artifactContent (for HTML: single-file HTML5 with embedded CSS and JS, responsive design, zero broken external assets!). Set artifactFolder ('websites', 'docs', 'code', 'scripts', or 'notes') and artifactFileName.\n")
                    append("2. For websites, include CREATE_FILE, OPEN_PREVIEW (Asklea Live Preview), and OPEN_URL (open saved website in browser) steps with executableOnDevice=true.\n")
                    append("3. For web search goals, set suggestedUrl to a valid https://www.google.com/search?q=... URL and add a SEARCH_WEB step.\n")
                    append("4. MANDATORY SAFETY: Set needsApproval=true and fill sensitivityReason for ANY sensitive action: deleting files (DELETE_FILE), making purchases/payments (PURCHASE), sending messages/emails (SEND_MESSAGE), changing system settings, or publishing externally. Never claim a sensitive action already ran.\n")
                    append("5. For desktop OS actions (clicking buttons, typing text, switching windows, working with coding apps like VS Code), include clear CLICK / TYPE / SWITCH_APP steps AND a clean runnable script in automationScript (Playwright for browser, PyAutoGUI for GUI desktop, Bash for Linux/macOS, PowerShell for Windows).")
                }
            )
        }

        try {
            val rawJson = try {
                withTimeout(PLAN_PRIMARY_TIMEOUT_MS) {
                    collectStream(primaryPlanModel.generateContentStream(promptContent))
                }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "Primary computer-use model timed out; falling back", e)
                withTimeout(PLAN_FALLBACK_TIMEOUT_MS) {
                    collectStream(fallbackPlanModel.generateContentStream(promptContent))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isTransientFailure(e)) throw e
                Log.w(TAG, "Primary computer-use model hit transient failure; falling back", e)
                withTimeout(PLAN_FALLBACK_TIMEOUT_MS) {
                    collectStream(fallbackPlanModel.generateContentStream(promptContent))
                }
            }

            if (rawJson.isBlank()) error("Gemini returned an empty automation plan.")
            return parseComputerPlan(rawJson, targetOs)
        } finally {
            screenshot?.recycle()
        }
    }

    private suspend fun collectStream(
        flow: kotlinx.coroutines.flow.Flow<com.google.firebase.ai.type.GenerateContentResponse>
    ): String {
        val buffer = StringBuilder()
        flow.collect { chunk ->
            chunk.text?.let { buffer.append(it) }
        }
        return buffer.toString()
    }

    private fun parseComputerPlan(rawJson: String, targetOs: String): ComputerActionPlan {
        val obj = JSONObject(rawJson)
        val stepsArray = obj.optJSONArray("steps")
        val sensitiveActions = setOf("DELETE_FILE", "DELETE", "PURCHASE", "BUY", "SEND_MESSAGE", "SEND_EMAIL", "EMAIL", "SUBMIT")
        val executableActions = setOf("CREATE_FILE", "EDIT_FILE", "ORGANIZE_FOLDER", "OPEN_PREVIEW", "OPEN_URL", "SEARCH_WEB", "DELETE_FILE", "SEND_MESSAGE", "PURCHASE")
        val steps = if (stepsArray != null) {
            (0 until stepsArray.length()).mapNotNull { i ->
                val item = stepsArray.optJSONObject(i) ?: return@mapNotNull null
                val act = item.optString("action", "STEP").uppercase()
                val modelFlag = item.optBoolean("needsApproval", false)
                val forcedSensitive = act in sensitiveActions || act.contains("DELETE") || act.contains("PURCHASE") || act.contains("SEND")
                val needsApproval = modelFlag || forcedSensitive
                ComputerActionStep(
                    index = item.optInt("index", i + 1),
                    action = act,
                    target = item.optString("target", ""),
                    details = item.optString("details", ""),
                    needsApproval = needsApproval,
                    sensitivityReason = item.optString("sensitivityReason", "")
                        .ifBlank { if (needsApproval) "Sensitive action requires your permission." else "" },
                    executableOnDevice = item.optBoolean("executableOnDevice", act in executableActions)
                )
            }
        } else emptyList()

        val hasArtifact = obj.optBoolean("hasArtifact", false)
        val artifactContent = obj.optString("artifactContent", "")
        val artifact = if (hasArtifact && artifactContent.isNotBlank()) {
            ComputerGeneratedArtifact(
                fileName = obj.optString("artifactFileName", "index.html").ifBlank { "index.html" },
                folder = obj.optString("artifactFolder", "websites").ifBlank { "websites" },
                content = artifactContent
            )
        } else null

        val rawUrl = obj.optString("suggestedUrl", "").trim()
        val safeUrl = if (rawUrl.startsWith("https://", ignoreCase = true) ||
            rawUrl.startsWith("http://", ignoreCase = true)
        ) rawUrl else ""

        return ComputerActionPlan(
            summary = obj.optString("summary", "Action plan ready."),
            targetOs = targetOs,
            safetyNote = obj.optString("safetyNote", "Review steps and approve sensitive actions before running."),
            screenAnalysis = obj.optString("screenAnalysis", ""),
            riskLevel = obj.optString("riskLevel", "LOW").uppercase(),
            suggestedUrl = safeUrl,
            generatedArtifact = artifact,
            steps = steps,
            scriptLanguage = obj.optString("scriptLanguage", "python"),
            automationScript = obj.optString("automationScript", "")
        )
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || MEDIA_NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return MEDIA_TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
                MEDIA_TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }
}
