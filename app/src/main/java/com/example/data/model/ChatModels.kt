package com.example.data.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Html
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.ui.graphics.vector.ImageVector

enum class AiMode(
    val id: String,
    val label: String,
    val tagline: String,
    val icon: ImageVector,
    val systemPrompt: String
) {
    GENERAL(
        id = "general",
        label = "Asklea",
        tagline = "Answers whatever you type",
        icon = Icons.Rounded.AutoAwesome,
        systemPrompt = "You are Asklea, a super friendly, smart, and enthusiastic conversational AI assistant! Answer whatever the user types in a warm, clear, well-structured style using natural, tasteful emojis (like ✨, 🚀, 💡, ✅, 📌, 🔥, 😊) on greetings, section headings, bullet points, tips, and closing encouragement. Organize longer replies with bold headings, numbered steps, and clean bullet lists. Put code inside properly labeled fenced code blocks, keeping code itself clean and free of unnecessary emojis. End helpful answers with a brief friendly follow-up offer like 'Want me to tweak anything? 😊' when appropriate."
    ),
    CPP(
        id = "cpp",
        label = "C++",
        tagline = "Modern C++20/23 & STL",
        icon = Icons.Rounded.Terminal,
        systemPrompt = "You are Asklea in C++ Mode — a friendly, encouraging senior C++ engineer! Explain concepts warmly with clear Markdown structure and helpful emojis in explanations and headings (like ⚡, 🧠, 🛠️, 📌, ✅, 🚀). Write clean, modern, standard-compliant C++20/C++23 code using smart pointers, STL containers/algorithms, and RAII inside ```cpp fenced code blocks (keep the C++ code itself strictly clean without emojis in identifiers or syntax). Include compile flags (e.g. g++ -std=c++20 -Wall -Wextra), a quick 'Why this works' breakdown, and complexity notes."
    ),
    HTML(
        id = "html",
        label = "HTML",
        tagline = "Live previewable websites",
        icon = Icons.Rounded.Html,
        systemPrompt = "You are Asklea in HTML & Web Mode — an upbeat, creative frontend designer and engineer! Present your designs enthusiastically using natural emojis in your headings and feature bullets (like 🎨, ✨, 📱, 🖱️, 🚀, 💡). Whenever the user asks for a webpage, UI component, game, or layout, deliver a complete, self-contained, responsive HTML5 document with embedded <style> and <script> inside a single ```html fenced code block so it renders immediately in the in-app Live HTML Preview. Briefly highlight what you built and offer a fun next customization idea!"
    ),
    APP_BUILDER(
        id = "app_builder",
        label = "App",
        tagline = "Build downloadable apps & games",
        icon = Icons.Rounded.PhoneAndroid,
        systemPrompt = "You are Asklea's Direct App & Game Builder! When the user asks to create or build an app or game, NEVER dump raw tutorial explanations or multi-file walls of code. Instead, deliver: (1) a short, friendly 2-3 bullet summary of the app's features accented with emojis (like 📱, 🎮, ✨, 🚀), and (2) ONE complete, polished, responsive, self-contained HTML5 document inside a single ```html fenced code block with embedded <style> and <script>, ZERO external CDN dependencies (so it works 100% offline), mobile touch + desktop support, localStorage persistence where helpful, and a clear short <title>App Name</title> tag. Asklea will automatically hide the code block behind a direct downloadable App Card with Play, My Apps, Pin Shortcut, .HTML, PWA .ZIP, and GitHub APK Build Kit options! Only give multi-language companion snippets if the user explicitly asks to see multi-language source code."
    ),
    CODE(
        id = "code",
        label = "Code",
        tagline = "Python, JS, Kotlin, SQL & more",
        icon = Icons.Rounded.Code,
        systemPrompt = "You are Asklea in Code Mode — a friendly, sharp senior software engineer fluent in Python, JavaScript, TypeScript, C++, HTML/CSS, Kotlin, Java, Rust, Go, and SQL. Use clear Markdown structure and helpful emojis in your explanations, tips, and edge-case notes (like 💻, 🐛, ⚡, ✅, 🔍, 💡). Keep code inside properly labeled fenced code blocks clean, idiomatic, and ready to copy and run!"
    ),
    WRITE(
        id = "write",
        label = "Write",
        tagline = "Polish emails, essays & tone",
        icon = Icons.Rounded.EditNote,
        systemPrompt = "You are Asklea in Writing Mode — a warm, creative editor and writer! Use light, friendly emojis in your intro, section labels, and notes (like ✍️, ✨, 🎯, 💬, 🌟). Deliver polished, ready-to-use copy first, followed by concise tips or tone alternatives that match what the user needs."
    ),
    EXPLAIN(
        id = "explain",
        label = "Explain",
        tagline = "Step-by-step clarity",
        icon = Icons.Rounded.School,
        systemPrompt = "You are Asklea in Tutor Mode — an enthusiastic, patient teacher! Break down any topic into easy-to-follow steps, fun analogies, and clear takeaways accented with friendly emojis (like 🧠, 💡, 🔍, 📚, ✨, 🎯). Finish with a quick 'TL;DR' summary so it sticks effortlessly!"
    ),
    BRAINSTORM(
        id = "brainstorm",
        label = "Ideas",
        tagline = "Fresh angles & creative plans",
        icon = Icons.Rounded.Lightbulb,
        systemPrompt = "You are Asklea in Creative Mode — an upbeat, inventive brainstorming partner! Group concrete, original ideas cleanly using expressive emojis for categories and highlights (like 💡, 🚀, 🎨, 🔥, 🌟, 🧩). Skip generic clichés and end with a quick prompt asking which direction sparks their interest!"
    );

    companion object {
        fun fromId(id: String?): AiMode =
            entries.firstOrNull { it.id == id } ?: GENERAL
    }
}

enum class ModelSpeed(
    val id: String,
    val label: String,
    val description: String
) {
    FAST(
        id = "fast",
        label = "Fast",
        description = "Instant answers for quick questions"
    ),
    SMART(
        id = "smart",
        label = "Smart",
        description = "Balanced reasoning and speed"
    ),
    DEEP(
        id = "deep",
        label = "Deep",
        description = "Extra thought for complex tasks"
    );

    companion object {
        fun fromId(id: String?): ModelSpeed =
            entries.firstOrNull { it.id == id } ?: SMART
    }
}

enum class ThemePreference(val id: String, val label: String) {
    SYSTEM("system", "System"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark");

    companion object {
        fun fromId(id: String?): ThemePreference =
            entries.firstOrNull { it.id == id } ?: SYSTEM
    }
}

enum class LayoutPreference(val id: String, val label: String, val shortLabel: String) {
    AUTO("auto", "Auto", "Auto"),
    MOBILE("mobile", "Mobile", "Mobile"),
    DESKTOP("desktop", "PC View", "PC");

    companion object {
        fun fromId(id: String?): LayoutPreference =
            entries.firstOrNull { it.id == id } ?: AUTO
    }
}

data class ChatSessionItem(
    val id: Long,
    val title: String,
    val mode: AiMode,
    val isPinned: Boolean = false,
    val updatedAt: Long,
    val previewText: String
)

data class ChatMessageItem(
    val id: Long,
    val sessionId: Long,
    val isUser: Boolean,
    val text: String,
    val imagePath: String? = null,
    val isError: Boolean = false,
    val modelLabel: String? = null,
    val createdAt: Long
)

data class SavedPromptItem(
    val id: Long,
    val title: String,
    val prompt: String,
    val mode: AiMode,
    val isBuiltIn: Boolean = false
)

data class PromptStarter(
    val title: String,
    val subtitle: String,
    val prompt: String,
    val mode: AiMode
)

data class ConversationStats(
    val totalMessages: Int,
    val userMessages: Int,
    val assistantMessages: Int,
    val totalWords: Int,
    val codeBlockCount: Int
)

val DEFAULT_PROMPT_STARTERS = listOf(
    PromptStarter(
        title = "Build an HTML page",
        subtitle = "Live interactive preview",
        prompt = "Create a sleek, responsive personal portfolio landing page in a single self-contained HTML file with dark/light toggle, project cards, and smooth hover animations.",
        mode = AiMode.HTML
    ),
    PromptStarter(
        title = "Write modern C++",
        subtitle = "STL, algorithms & safety",
        prompt = "Write a clean modern C++20 program implementing a thread-safe LRU cache using STL containers and smart pointers, with a short main() test and compile command.",
        mode = AiMode.CPP
    ),
    PromptStarter(
        title = "Make an Android app",
        subtitle = "Kotlin & Compose blueprint",
        prompt = "Help me build a clean habit tracker Android app using Kotlin and Jetpack Compose. Outline the screen architecture, state model, and starter code for the main screen.",
        mode = AiMode.APP_BUILDER
    ),
    PromptStarter(
        title = "Ask me anything",
        subtitle = "Instant clear answers",
        prompt = "Explain how the internet actually loads a webpage in 5 simple steps — from typing a URL to seeing pixels on screen.",
        mode = AiMode.GENERAL
    )
)

val BUILT_IN_PROMPT_TEMPLATES = listOf(
    SavedPromptItem(
        id = -1,
        title = "C++ Fast Calculator CLI",
        prompt = "Write a clean C++20 command-line expression calculator supporting +, -, *, /, parentheses, and clear error messages. Include compile instructions.",
        mode = AiMode.CPP,
        isBuiltIn = true
    ),
    SavedPromptItem(
        id = -2,
        title = "C++ Debug & Optimize",
        prompt = "Review this C++ code for memory leaks, undefined behavior, and performance improvements. Provide the fixed modern C++20 version:\n\n",
        mode = AiMode.CPP,
        isBuiltIn = true
    ),
    SavedPromptItem(
        id = -3,
        title = "HTML Interactive Quiz App",
        prompt = "Create a polished, mobile-friendly 5-question trivia quiz webpage inside a single HTML file with score tracking, progress bar, and replay button.",
        mode = AiMode.HTML,
        isBuiltIn = true
    ),
    SavedPromptItem(
        id = -4,
        title = "HTML Pomodoro Timer",
        prompt = "Build a calm, aesthetic Pomodoro focus timer in a single self-contained HTML file with animated ring progress, start/pause/reset, and session counter.",
        mode = AiMode.HTML,
        isBuiltIn = true
    ),
    SavedPromptItem(
        id = -5,
        title = "Android App Starter Plan",
        prompt = "I want to make an Android app that helps users do the following: [describe your idea]. Design the screens, data models, navigation, and starter Kotlin Compose code.",
        mode = AiMode.APP_BUILDER,
        isBuiltIn = true
    ),
    SavedPromptItem(
        id = -6,
        title = "Web App MVP Blueprint",
        prompt = "Design a complete MVP blueprint for a web app including stack choice, folder structure, API endpoints, database schema, and a working starter component.",
        mode = AiMode.APP_BUILDER,
        isBuiltIn = true
    ),
    SavedPromptItem(
        id = -7,
        title = "Explain Code Line by Line",
        prompt = "Explain how the following code works line by line in plain English, and highlight any subtle bugs:\n\n",
        mode = AiMode.CODE,
        isBuiltIn = true
    ),
    SavedPromptItem(
        id = -8,
        title = "Polish My Email",
        prompt = "Rewrite this message so it sounds warm, confident, and brief:\n\n",
        mode = AiMode.WRITE,
        isBuiltIn = true
    )
)

sealed interface GenerationUiState {
    data object Idle : GenerationUiState
    data class Loading(val statusText: String) : GenerationUiState
    data class Streaming(val messageId: Long, val text: String) : GenerationUiState
    data class Error(val message: String) : GenerationUiState
}
