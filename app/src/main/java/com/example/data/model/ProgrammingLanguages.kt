package com.example.data.model

enum class LanguageCategory(val label: String) {
    ALL("All 40"),
    WEB("Web"),
    SYSTEMS("Systems"),
    MOBILE("Mobile"),
    DATA("Data & Scripts"),
    FUNCTIONAL("Functional & More")
}

data class ProgrammingLanguage(
    val id: String,
    val name: String,
    val shortLabel: String,
    val fenceTag: String,
    val category: LanguageCategory,
    val summary: String
)

data class LanguageComboPreset(
    val id: String,
    val title: String,
    val emoji: String,
    val languageIds: List<String>
)

val SUPPORTED_LANGUAGES: List<ProgrammingLanguage> = listOf(
    // 1–40 exact requested programming languages
    ProgrammingLanguage("c", "C", "C", "c", LanguageCategory.SYSTEMS, "Low-level systems & embedded"),
    ProgrammingLanguage("cpp", "C++", "C++", "cpp", LanguageCategory.SYSTEMS, "Modern C++20/23 & STL"),
    ProgrammingLanguage("csharp", "C#", "C#", "csharp", LanguageCategory.MOBILE, ".NET, APIs & Unity games"),
    ProgrammingLanguage("java", "Java", "Java", "java", LanguageCategory.MOBILE, "Enterprise, Android & OOP"),
    ProgrammingLanguage("python", "Python", "Python", "python", LanguageCategory.DATA, "AI, automation & backend"),
    ProgrammingLanguage("javascript", "JavaScript", "JS", "javascript", LanguageCategory.WEB, "Interactive web & Node.js"),
    ProgrammingLanguage("typescript", "TypeScript", "TS", "typescript", LanguageCategory.WEB, "Typed web & scalable apps"),
    ProgrammingLanguage("html", "HTML", "HTML", "html", LanguageCategory.WEB, "Semantic web structure"),
    ProgrammingLanguage("css", "CSS", "CSS", "css", LanguageCategory.WEB, "Responsive styling & motion"),
    ProgrammingLanguage("php", "PHP", "PHP", "php", LanguageCategory.WEB, "Server-side web & Laravel"),
    ProgrammingLanguage("sql", "SQL", "SQL", "sql", LanguageCategory.DATA, "Relational databases & queries"),
    ProgrammingLanguage("kotlin", "Kotlin", "Kotlin", "kotlin", LanguageCategory.MOBILE, "Android, Compose & KMP"),
    ProgrammingLanguage("swift", "Swift", "Swift", "swift", LanguageCategory.MOBILE, "iOS, macOS & SwiftUI"),
    ProgrammingLanguage("dart", "Dart", "Dart", "dart", LanguageCategory.MOBILE, "Cross-platform Flutter apps"),
    ProgrammingLanguage("go", "Go", "Go", "go", LanguageCategory.SYSTEMS, "Fast APIs & cloud concurrency"),
    ProgrammingLanguage("rust", "Rust", "Rust", "rust", LanguageCategory.SYSTEMS, "Memory-safe systems & WASM"),
    ProgrammingLanguage("ruby", "Ruby", "Ruby", "ruby", LanguageCategory.DATA, "Expressive scripting & Rails"),
    ProgrammingLanguage("r", "R", "R", "r", LanguageCategory.DATA, "Statistics & data visualization"),
    ProgrammingLanguage("matlab", "MATLAB", "MATLAB", "matlab", LanguageCategory.DATA, "Numerical math & engineering"),
    ProgrammingLanguage("lua", "Lua", "Lua", "lua", LanguageCategory.DATA, "Game scripting & embedding"),
    ProgrammingLanguage("perl", "Perl", "Perl", "perl", LanguageCategory.DATA, "Text processing & automation"),
    ProgrammingLanguage("scala", "Scala", "Scala", "scala", LanguageCategory.FUNCTIONAL, "JVM functional & Spark"),
    ProgrammingLanguage("bash", "Bash", "Bash", "bash", LanguageCategory.DATA, "Shell scripts & Linux CLI"),
    ProgrammingLanguage("powershell", "PowerShell", "PS1", "powershell", LanguageCategory.DATA, "Windows automation & DevOps"),
    ProgrammingLanguage("assembly", "Assembly", "ASM", "asm", LanguageCategory.SYSTEMS, "Machine-level instructions"),
    ProgrammingLanguage("objc", "Objective-C", "Obj-C", "objc", LanguageCategory.MOBILE, "Legacy Apple & Cocoa apps"),
    ProgrammingLanguage("vb", "Visual Basic", "VB", "vb", LanguageCategory.MOBILE, ".NET & Office automation"),
    ProgrammingLanguage("fsharp", "F#", "F#", "fsharp", LanguageCategory.FUNCTIONAL, "Functional-first .NET"),
    ProgrammingLanguage("haskell", "Haskell", "Haskell", "haskell", LanguageCategory.FUNCTIONAL, "Pure functional programming"),
    ProgrammingLanguage("elixir", "Elixir", "Elixir", "elixir", LanguageCategory.FUNCTIONAL, "Concurrent real-time apps"),
    ProgrammingLanguage("clojure", "Clojure", "Clojure", "clojure", LanguageCategory.FUNCTIONAL, "Modern Lisp on the JVM"),
    ProgrammingLanguage("groovy", "Groovy", "Groovy", "groovy", LanguageCategory.FUNCTIONAL, "Gradle builds & JVM scripting"),
    ProgrammingLanguage("solidity", "Solidity", "Solidity", "solidity", LanguageCategory.FUNCTIONAL, "Ethereum smart contracts"),
    ProgrammingLanguage("julia", "Julia", "Julia", "julia", LanguageCategory.DATA, "High-speed scientific computing"),
    ProgrammingLanguage("fortran", "Fortran", "Fortran", "fortran", LanguageCategory.SYSTEMS, "Scientific & HPC computing"),
    ProgrammingLanguage("cobol", "COBOL", "COBOL", "cobol", LanguageCategory.SYSTEMS, "Legacy finance & mainframe"),
    ProgrammingLanguage("prolog", "Prolog", "Prolog", "prolog", LanguageCategory.FUNCTIONAL, "Logic programming & AI rules"),
    ProgrammingLanguage("tsx", "TypeScript JSX (TSX)", "TSX", "tsx", LanguageCategory.WEB, "Typed React UI components"),
    ProgrammingLanguage("jsx", "React JSX (JSX)", "JSX", "jsx", LanguageCategory.WEB, "React UI components"),
    ProgrammingLanguage("xml", "XML", "XML", "xml", LanguageCategory.WEB, "Android layouts & structured data")
)

val SUPPORTED_LANGUAGES_BY_ID: Map<String, ProgrammingLanguage> =
    SUPPORTED_LANGUAGES.associateBy { it.id }

val ALL_40_LANGUAGES_SUMMARY: String =
    SUPPORTED_LANGUAGES.joinToString(", ") { it.name }

val LANGUAGE_COMBO_PRESETS: List<LanguageComboPreset> = listOf(
    LanguageComboPreset("full_web", "Web Trio", "🌐", listOf("html", "css", "javascript")),
    LanguageComboPreset("react_sql", "React + SQL", "⚛️", listOf("tsx", "css", "sql")),
    LanguageComboPreset("android_xml", "Android Stack", "📱", listOf("kotlin", "xml", "sql")),
    LanguageComboPreset("cpp_python", "C++ + Python", "⚡", listOf("cpp", "python")),
    LanguageComboPreset("rust_bash", "Rust + Bash", "🦀", listOf("rust", "bash")),
    LanguageComboPreset("web3", "Solidity dApp", "⛓️", listOf("solidity", "javascript", "html")),
    LanguageComboPreset("php_web", "PHP + SQL", "🛠️", listOf("php", "sql", "html")),
    LanguageComboPreset("data_lab", "Data Science", "📊", listOf("python", "r", "julia"))
)

fun formatFenceLanguageLabel(rawFence: String): String {
    return when (rawFence.trim().lowercase()) {
        "" -> "Code"
        "c" -> "C"
        "cpp", "c++", "cc", "cxx" -> "C++"
        "cs", "csharp", "c#" -> "C#"
        "java" -> "Java"
        "py", "python" -> "Python"
        "js", "javascript" -> "JavaScript"
        "ts", "typescript" -> "TypeScript"
        "html", "htm" -> "HTML"
        "css" -> "CSS"
        "php" -> "PHP"
        "sql" -> "SQL"
        "kt", "kotlin" -> "Kotlin"
        "swift" -> "Swift"
        "dart" -> "Dart"
        "go", "golang" -> "Go"
        "rs", "rust" -> "Rust"
        "rb", "ruby" -> "Ruby"
        "r" -> "R"
        "matlab", "m" -> "MATLAB"
        "lua" -> "Lua"
        "pl", "perl" -> "Perl"
        "scala" -> "Scala"
        "sh", "bash", "shell" -> "Bash"
        "ps1", "powershell", "pwsh" -> "PowerShell"
        "asm", "assembly", "nasm" -> "Assembly"
        "objc", "objective-c", "objectivec" -> "Objective-C"
        "vb", "vbnet", "visualbasic" -> "Visual Basic"
        "fs", "fsharp", "f#" -> "F#"
        "hs", "haskell" -> "Haskell"
        "ex", "exs", "elixir" -> "Elixir"
        "clj", "clojure" -> "Clojure"
        "groovy", "gradle" -> "Groovy"
        "sol", "solidity" -> "Solidity"
        "jl", "julia" -> "Julia"
        "f90", "fortran" -> "Fortran"
        "cob", "cobol" -> "COBOL"
        "pro", "prolog" -> "Prolog"
        "tsx" -> "TSX"
        "jsx" -> "JSX"
        "xml" -> "XML"
        "json" -> "JSON"
        "yaml", "yml" -> "YAML"
        else -> rawFence.trim().uppercase()
    }
}

private val COMBINED_FENCE_REGEX = Regex("```([a-zA-Z0-9+#_-]*)\\s*\\n([\\s\\S]*?)```")

/**
 * If an AI response splits a webpage across separate ```html, ```css, and ```javascript code blocks,
 * merges them into one previewable HTML5 document for the Live HTML Preview pane/sheet.
 */
fun buildCombinedWebPreviewIfMultiBlock(markdown: String): String? {
    val matches = COMBINED_FENCE_REGEX.findAll(markdown).toList()
    if (matches.size < 2) return null

    var htmlBlock: String? = null
    val cssBlocks = mutableListOf<String>()
    val jsBlocks = mutableListOf<String>()

    for (match in matches) {
        val lang = match.groupValues[1].trim().lowercase()
        val code = match.groupValues[2].trim()
        when (lang) {
            "html", "htm" -> if (htmlBlock == null) htmlBlock = code
            "css" -> cssBlocks.add(code)
            "js", "javascript" -> jsBlocks.add(code)
        }
    }

    val baseHtml = htmlBlock ?: return null
    if (cssBlocks.isEmpty() && jsBlocks.isEmpty()) return null

    val styleTag = if (cssBlocks.isNotEmpty()) {
        "<style>\n${cssBlocks.joinToString("\n\n")}\n</style>"
    } else ""

    val scriptTag = if (jsBlocks.isNotEmpty()) {
        "<script>\n${jsBlocks.joinToString("\n\n")}\n</script>"
    } else ""

    return when {
        baseHtml.contains("</head>", ignoreCase = true) || baseHtml.contains("</body>", ignoreCase = true) -> {
            var merged = baseHtml
            if (styleTag.isNotEmpty()) {
                merged = if (merged.contains("</head>", ignoreCase = true)) {
                    merged.replaceFirst(Regex("</head>", RegexOption.IGNORE_CASE), "$styleTag\n</head>")
                } else {
                    "$styleTag\n$merged"
                }
            }
            if (scriptTag.isNotEmpty()) {
                merged = if (merged.contains("</body>", ignoreCase = true)) {
                    merged.replaceFirst(Regex("</body>", RegexOption.IGNORE_CASE), "$scriptTag\n</body>")
                } else {
                    "$merged\n$scriptTag"
                }
            }
            merged
        }
        else -> {
            """
            <!DOCTYPE html>
            <html lang="en">
            <head>
              <meta charset="utf-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0" />
              $styleTag
            </head>
            <body>
              $baseHtml
              $scriptTag
            </body>
            </html>
            """.trimIndent()
        }
    }
}
