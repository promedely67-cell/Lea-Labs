package com.example.data.model

import kotlin.math.abs

data class BuiltAppItem(
    val id: Long,
    val name: String,
    val summary: String,
    val isGame: Boolean,
    val languagesSummary: String,
    val iconSeed: Int,
    val htmlPath: String,
    val byteSize: Long,
    val sourceMessageId: Long,
    val createdAt: Long,
    val updatedAt: Long
) {
    val sizeLabel: String
        get() = when {
            byteSize >= 1024L * 1024L -> String.format("%.1f MB", byteSize / (1024.0 * 1024.0))
            byteSize >= 1024L -> "${maxOf(1L, byteSize / 1024L)} KB"
            else -> "${byteSize} B"
        }

    val typeLabel: String
        get() = if (isGame) "GAME" else "APP"
}

enum class AppExportFormat(
    val label: String,
    val subtitle: String,
    val extension: String,
    val mimeType: String
) {
    HTML(
        label = "Single-file App (.html)",
        subtitle = "Instant offline app — opens in any browser",
        extension = "html",
        mimeType = "text/html"
    ),
    PWA_ZIP(
        label = "Installable PWA (.zip)",
        subtitle = "Web app bundle with manifest, icons & offline worker",
        extension = "zip",
        mimeType = "application/zip"
    ),
    GITHUB_APK_KIT(
        label = "GitHub APK Build Kit (.zip)",
        subtitle = "Capacitor + GitHub Actions workflow to build an .apk",
        extension = "zip",
        mimeType = "application/zip"
    )
}

data class AppExportResult(
    val success: Boolean,
    val format: AppExportFormat,
    val fileName: String,
    val locationLabel: String,
    val errorMessage: String? = null
)

data class ExtractedBuiltApp(
    val name: String,
    val summary: String,
    val isGame: Boolean,
    val htmlCode: String,
    val languagesSummary: String,
    val iconSeed: Int
)

private val HTML_FENCE_REGEX = Regex("```html?\\s*\\n([\\s\\S]*?)```", RegexOption.IGNORE_CASE)
private val ANY_CODE_FENCE_REGEX = Regex("```[\\s\\S]*?```")
private val TITLE_TAG_REGEX = Regex("<title[^>]*>([\\s\\S]*?)</title>", RegexOption.IGNORE_CASE)
private val HEADING_REGEX = Regex("^#{1,3}\\s+(.+)$", RegexOption.MULTILINE)
private val BUILD_INTENT_REGEX = Regex(
    "\\b(create|build|make|generate|design|develop)\\b.{0,28}\\b(app|game|calculator|tracker|timer|todo|to-do|quiz|notes|planner|dashboard|converter|stopwatch|portfolio|website|web\\s*app|arcade|shooter|snake|puzzle|chess|pong|tetris|flappy|rpg|platformer)\\b",
    RegexOption.IGNORE_CASE
)
private val GAME_KEYWORD_REGEX = Regex(
    "\\b(game|shooter|snake|arcade|puzzle|tetris|pong|flappy|rpg|dungeon|memory\\s*match|trivia|platformer|chess|tic[-\\s]?tac[-\\s]?toe|breakout|invaders|high\\s*score|game\\s*over)\\b",
    RegexOption.IGNORE_CASE
)

fun isAppBuildRequest(prompt: String, mode: AiMode): Boolean {
    if (mode == AiMode.APP_BUILDER || mode == AiMode.HTML) return true
    if (mode == AiMode.CPP || mode == AiMode.CODE) return false
    return BUILD_INTENT_REGEX.containsMatchIn(prompt)
}

fun hasCodeFenceStarted(text: String): Boolean = text.contains("```")

fun extractCompleteHtmlApp(markdown: String): String? {
    buildCombinedWebPreviewIfMultiBlock(markdown)?.let { combined ->
        if (combined.contains("<html", ignoreCase = true) || combined.contains("<!doctype", ignoreCase = true)) {
            return combined
        }
    }
    val match = HTML_FENCE_REGEX.findAll(markdown)
        .map { it.groupValues[1].trim() }
        .firstOrNull { body ->
            val looksFullDoc = body.contains("<!doctype html", ignoreCase = true) ||
                (body.contains("<html", ignoreCase = true) && body.contains("<body", ignoreCase = true))
            val hasStructure = body.contains("<style", ignoreCase = true) ||
                body.contains("<script", ignoreCase = true) ||
                body.length >= 280
            looksFullDoc && hasStructure
        }
    return match
}

fun extractAppSummaryText(markdown: String): String {
    val withoutCode = ANY_CODE_FENCE_REGEX.replace(markdown, "")
        .replace(Regex("`([^`]*)`"), "$1")
        .replace(Regex("\\*\\*([^*]+)\\*\\*"), "$1")
        .replace(Regex("^#{1,6}\\s*", RegexOption.MULTILINE), "")
        .lines()
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.startsWith("---") }
        .take(4)
        .joinToString("\n")
        .trim()
    return if (withoutCode.length <= 280) withoutCode else withoutCode.take(277).trimEnd() + "…"
}

fun extractBuildableAppInfo(
    markdown: String,
    fallbackTitle: String = "",
    selectedLanguageIds: List<String> = emptyList()
): ExtractedBuiltApp? {
    val html = extractCompleteHtmlApp(markdown) ?: return null

    val titleFromTag = TITLE_TAG_REGEX.find(html)
        ?.groupValues?.getOrNull(1)
        ?.replace(Regex("<[^>]+>"), "")
        ?.replace("&amp;", "&")
        ?.replace("&lt;", "<")
        ?.replace("&gt;", ">")
        ?.trim()
        ?.takeIf { it.length in 2..40 && !it.equals("Document", ignoreCase = true) }

    val titleFromHeading = HEADING_REGEX.find(ANY_CODE_FENCE_REGEX.replace(markdown, ""))
        ?.groupValues?.getOrNull(1)
        ?.replace(Regex("[*`#]"), "")
        ?.replace(Regex("[^\\p{L}\\p{N}\\s&'+:!-]"), "")
        ?.trim()
        ?.takeIf { it.length in 2..40 }

    val cleanFallback = fallbackTitle
        .replace(Regex("(?i)^(create|build|make|generate)\\s+(a|an|me\\s+a|me\\s+an)?\\s*"), "")
        .replace('\n', ' ')
        .trim()
        .take(36)
        .replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }

    val appName = (titleFromTag ?: titleFromHeading ?: cleanFallback)
        .ifBlank { "My Asklea App" }
        .take(40)

    val isGame = GAME_KEYWORD_REGEX.containsMatchIn(appName) ||
        GAME_KEYWORD_REGEX.containsMatchIn(fallbackTitle) ||
        (html.contains("<canvas", ignoreCase = true) &&
            html.contains("requestAnimationFrame", ignoreCase = true) &&
            html.contains("score", ignoreCase = true))

    val summary = extractAppSummaryText(markdown).ifBlank {
        if (isGame) "Interactive playable game ready to launch, save, pin, or download."
        else "Interactive app ready to open full screen, save, pin, or download."
    }

    val langs = if (selectedLanguageIds.isNotEmpty()) {
        selectedLanguageIds.mapNotNull { SUPPORTED_LANGUAGES_BY_ID[it]?.shortLabel }
            .distinct()
            .take(4)
            .joinToString(" · ")
            .ifBlank { "HTML · CSS · JS" }
    } else {
        "HTML · CSS · JS"
    }

    return ExtractedBuiltApp(
        name = appName,
        summary = summary,
        isGame = isGame,
        htmlCode = html,
        languagesSummary = langs,
        iconSeed = abs(appName.lowercase().hashCode())
    )
}
