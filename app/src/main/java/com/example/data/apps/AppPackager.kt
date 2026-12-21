package com.example.data.apps

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.example.MainActivity
import com.example.data.model.AppExportFormat
import com.example.data.model.AppExportResult
import com.example.data.model.BuiltAppItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

const val EXTRA_OPEN_APP_ID = "com.example.extra.OPEN_BUILT_APP_ID"

private val ICON_GRADIENTS: List<Pair<Int, Int>> = listOf(
    Color.rgb(59, 130, 246) to Color.rgb(37, 99, 235),    // Electric Blue
    Color.rgb(16, 185, 129) to Color.rgb(5, 150, 105),    // Emerald
    Color.rgb(249, 115, 22) to Color.rgb(234, 88, 12),    // Sunset Orange
    Color.rgb(139, 92, 246) to Color.rgb(109, 40, 217),   // Royal Violet
    Color.rgb(236, 72, 153) to Color.rgb(219, 39, 119),   // Berry Pink
    Color.rgb(6, 182, 212) to Color.rgb(8, 145, 178),     // Cyan Teal
    Color.rgb(234, 179, 8) to Color.rgb(202, 138, 4),     // Amber Gold
    Color.rgb(244, 63, 94) to Color.rgb(225, 29, 72)      // Coral Rose
)

object AppPackager {

    fun iconColorsFor(seed: Int): Pair<Int, Int> {
        val index = (seed and Int.MAX_VALUE) % ICON_GRADIENTS.size
        return ICON_GRADIENTS[index]
    }

    fun initialsFor(name: String): String {
        val words = name.trim()
            .split(Regex("[\\s_-]+"))
            .filter { it.isNotEmpty() }
        return when {
            words.size >= 2 -> "${words[0].first().uppercaseChar()}${words[1].first().uppercaseChar()}"
            words.size == 1 && words[0].length >= 2 -> words[0].take(2).uppercase()
            words.size == 1 -> words[0].first().uppercaseChar().toString()
            else -> "AP"
        }
    }

    fun slugify(name: String): String = name.lowercase()
        .replace(Regex("[^a-z0-9]+"), "-")
        .trim('-')
        .take(40)
        .ifEmpty { "asklea-app" }

    fun packageIdFor(name: String): String {
        val clean = name.lowercase()
            .replace(Regex("[^a-z0-9]"), "")
            .take(18)
            .ifEmpty { "myapp" }
        val safe = if (clean.first().isDigit()) "a$clean" else clean
        return "com.asklea.app.$safe"
    }

    private fun appsRootDir(context: Context): File =
        File(context.filesDir, "asklea_apps").apply { mkdirs() }

    suspend fun saveAppHtmlFile(context: Context, name: String, htmlCode: String): Pair<String, Long> =
        withContext(Dispatchers.IO) {
            val slug = slugify(name).replace('-', '_')
            val fileName = "${slug}_${System.currentTimeMillis()}.html"
            val target = File(appsRootDir(context), fileName)
            val bytes = htmlCode.toByteArray(Charsets.UTF_8)
            target.writeBytes(bytes)
            target.absolutePath to bytes.size.toLong()
        }

    suspend fun readAppHtml(htmlPath: String): String = withContext(Dispatchers.IO) {
        val file = File(htmlPath)
        require(file.exists() && file.isFile) { "Saved app file is missing." }
        file.readText(Charsets.UTF_8)
    }

    suspend fun deleteAppHtml(htmlPath: String) = withContext(Dispatchers.IO) {
        runCatching { File(htmlPath).delete() }
    }

    fun generateAppIconBitmap(name: String, seed: Int, isGame: Boolean, sizePx: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val (startColor, endColor) = iconColorsFor(seed)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, sizePx.toFloat(), sizePx.toFloat(),
                startColor, endColor,
                Shader.TileMode.CLAMP
            )
        }
        val radius = sizePx * 0.24f
        canvas.drawRoundRect(RectF(0f, 0f, sizePx.toFloat(), sizePx.toFloat()), radius, radius, bgPaint)

        // Subtle inner shine
        val shinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(42, 255, 255, 255)
        }
        canvas.drawCircle(sizePx * 0.22f, sizePx * 0.18f, sizePx * 0.42f, shinePaint)

        // Clean centered initials
        val text = initialsFor(name)
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = sizePx * if (isGame) 0.36f else 0.38f
        }
        val fontMetrics = textPaint.fontMetrics
        val baseline = (sizePx / 2f) - ((fontMetrics.ascent + fontMetrics.descent) / 2f)
        canvas.drawText(text, sizePx / 2f, baseline, textPaint)

        // Small corner dot for games to make them visually distinct
        if (isGame) {
            val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(235, 255, 255, 255)
            }
            canvas.drawCircle(sizePx * 0.78f, sizePx * 0.22f, sizePx * 0.08f, badgePaint)
        }
        return bitmap
    }

    private fun bitmapToPngBytes(bitmap: Bitmap): ByteArray {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        return out.toByteArray()
    }

    private fun buildWebManifestJson(app: BuiltAppItem): String {
        val safeName = app.name.replace("\\", "\\\\").replace("\"", "\\\"")
        val safeDesc = app.summary.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ")
        val (primary, _) = iconColorsFor(app.iconSeed)
        val hexColor = String.format("#%06X", 0xFFFFFF and primary)
        return """
            {
              "name": "$safeName",
              "short_name": "${safeName.take(16)}",
              "description": "$safeDesc",
              "start_url": "./index.html",
              "display": "standalone",
              "background_color": "$hexColor",
              "theme_color": "$hexColor",
              "icons": [
                { "src": "./icons/icon-192.png", "sizes": "192x192", "type": "image/png" },
                { "src": "./icons/icon-512.png", "sizes": "512x512", "type": "image/png" }
              ]
            }
        """.trimIndent()
    }

    private fun buildServiceWorkerJs(slug: String): String = """
        const CACHE_NAME = '$slug-v1';
        const ASSETS = ['./', './index.html', './manifest.json', './icons/icon-192.png', './icons/icon-512.png'];
        self.addEventListener('install', (e) => {
          e.waitUntil(caches.open(CACHE_NAME).then((c) => c.addAll(ASSETS)).then(() => self.skipWaiting()));
        });
        self.addEventListener('activate', (e) => {
          e.waitUntil(self.clients.claim());
        });
        self.addEventListener('fetch', (e) => {
          e.respondWith(caches.match(e.request).then((res) => res || fetch(e.request)));
        });
    """.trimIndent()

    private fun injectPwaHeadTags(html: String, app: BuiltAppItem): String {
        if (html.contains("rel=\"manifest\"", ignoreCase = true)) return html
        val (primary, _) = iconColorsFor(app.iconSeed)
        val hexColor = String.format("#%06X", 0xFFFFFF and primary)
        val snippet = """
            <link rel="manifest" href="./manifest.json" />
            <meta name="theme-color" content="$hexColor" />
            <link rel="apple-touch-icon" href="./icons/icon-192.png" />
            <script>if ('serviceWorker' in navigator) { window.addEventListener('load', () => navigator.serviceWorker.register('./sw.js').catch(() => {})); }</script>
        """.trimIndent()
        return if (html.contains("</head>", ignoreCase = true)) {
            html.replaceFirst(Regex("</head>", RegexOption.IGNORE_CASE), "$snippet\n</head>")
        } else {
            html
        }
    }

    private fun buildPwaZipBytes(app: BuiltAppItem, html: String): ByteArray {
        val slug = slugify(app.name)
        val icon192 = bitmapToPngBytes(generateAppIconBitmap(app.name, app.iconSeed, app.isGame, 192))
        val icon512 = bitmapToPngBytes(generateAppIconBitmap(app.name, app.iconSeed, app.isGame, 512))
        val pwaHtml = injectPwaHeadTags(html, app)
        val manifest = buildWebManifestJson(app)
        val sw = buildServiceWorkerJs(slug)
        val readme = """
            # ${app.name} — Installable Web App (PWA)

            Built with Asklea.

            ## How to Run / Install
            - Open `index.html` directly in any browser on phone or PC to use immediately.
            - To install as a standalone app with an icon, serve this folder locally (e.g., `npx serve .` or host on GitHub Pages / Netlify / Vercel) and tap **Install App** / **Add to Home Screen** in Chrome or Safari.
        """.trimIndent()

        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zip ->
            fun addText(path: String, content: String) {
                zip.putNextEntry(ZipEntry(path))
                zip.write(content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            fun addBytes(path: String, bytes: ByteArray) {
                zip.putNextEntry(ZipEntry(path))
                zip.write(bytes)
                zip.closeEntry()
            }
            addText("index.html", pwaHtml)
            addText("manifest.json", manifest)
            addText("sw.js", sw)
            addBytes("icons/icon-192.png", icon192)
            addBytes("icons/icon-512.png", icon512)
            addText("README.md", readme)
        }
        return baos.toByteArray()
    }

    private fun buildGithubApkKitZipBytes(app: BuiltAppItem, html: String): ByteArray {
        val slug = slugify(app.name)
        val appId = packageIdFor(app.name)
        val safeName = app.name.replace("\\", "\\\\").replace("\"", "\\\"")
        val icon192 = bitmapToPngBytes(generateAppIconBitmap(app.name, app.iconSeed, app.isGame, 192))
        val icon512 = bitmapToPngBytes(generateAppIconBitmap(app.name, app.iconSeed, app.isGame, 512))
        val pwaHtml = injectPwaHeadTags(html, app)
        val manifest = buildWebManifestJson(app)
        val sw = buildServiceWorkerJs(slug)

        val packageJson = """
            {
              "name": "$slug",
              "version": "1.0.0",
              "description": "$safeName — built with Asklea",
              "private": true,
              "dependencies": {
                "@capacitor/core": "^6.1.0",
                "@capacitor/android": "^6.1.0"
              },
              "devDependencies": {
                "@capacitor/cli": "^6.1.0"
              }
            }
        """.trimIndent()

        val capacitorConfig = """
            {
              "appId": "$appId",
              "appName": "$safeName",
              "webDir": "www",
              "server": {
                "androidScheme": "https"
              }
            }
        """.trimIndent()

        val githubWorkflow = """
            name: Build Android APK

            on:
              push:
                branches: [ main, master ]
              workflow_dispatch:

            jobs:
              build-apk:
                runs-on: ubuntu-latest
                steps:
                  - name: Checkout repository
                    uses: actions/checkout@v4

                  - name: Setup Node.js
                    uses: actions/setup-node@v4
                    with:
                      node-version: '20'

                  - name: Setup Java 17
                    uses: actions/setup-java@v4
                    with:
                      distribution: 'temurin'
                      java-version: '17'

                  - name: Install Capacitor dependencies
                    run: npm install

                  - name: Add Android project & sync web assets
                    run: |
                      npx cap add android
                      npx cap sync android

                  - name: Compile Debug APK
                    working-directory: android
                    run: ./gradlew assembleDebug

                  - name: Upload APK artifact
                    uses: actions/upload-artifact@v4
                    with:
                      name: ${slug}-android-apk
                      path: android/app/build/outputs/apk/debug/app-debug.apk
        """.trimIndent()

        val readme = """
            # ${app.name} — Android APK Build Kit

            Built with **Asklea**. This kit uses **Capacitor + GitHub Actions** to compile a real installable Android `.apk` in the cloud — no Android Studio required!

            ## 3 Steps to Download Your APK
            1. Unzip this file and upload all files (including `.github/workflows/build-apk.yml`) to a new **GitHub** repository.
            2. Open the **Actions** tab on GitHub and click **Build Android APK → Run workflow** (it also runs automatically on push to `main`).
            3. When the green checkmark finishes (~3 minutes), download **`${slug}-android-apk`** from **Artifacts** and install `app-debug.apk` on your Android phone!
        """.trimIndent()

        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zip ->
            fun addText(path: String, content: String) {
                zip.putNextEntry(ZipEntry(path))
                zip.write(content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            fun addBytes(path: String, bytes: ByteArray) {
                zip.putNextEntry(ZipEntry(path))
                zip.write(bytes)
                zip.closeEntry()
            }
            addText("www/index.html", pwaHtml)
            addText("www/manifest.json", manifest)
            addText("www/sw.js", sw)
            addBytes("www/icons/icon-192.png", icon192)
            addBytes("www/icons/icon-512.png", icon512)
            addText("package.json", packageJson)
            addText("capacitor.config.json", capacitorConfig)
            addText(".github/workflows/build-apk.yml", githubWorkflow)
            addText("README.md", readme)
        }
        return baos.toByteArray()
    }

    suspend fun exportAppToDownloads(
        context: Context,
        app: BuiltAppItem,
        format: AppExportFormat
    ): AppExportResult = withContext(Dispatchers.IO) {
        runCatching {
            val html = readAppHtml(app.htmlPath)
            val slug = slugify(app.name)
            val (fileName, bytes) = when (format) {
                AppExportFormat.HTML -> "$slug.html" to html.toByteArray(Charsets.UTF_8)
                AppExportFormat.PWA_ZIP -> "${slug}_pwa.zip" to buildPwaZipBytes(app, html)
                AppExportFormat.GITHUB_APK_KIT -> "${slug}_apk_kit.zip" to buildGithubApkKitZipBytes(app, html)
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, format.mimeType)
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/AskleaApps")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: error("Could not create Downloads entry.")
                try {
                    resolver.openOutputStream(uri)?.use { it.write(bytes) }
                        ?: error("Could not write to Downloads.")
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                } catch (e: Exception) {
                    runCatching { resolver.delete(uri, null, null) }
                    throw e
                }
                AppExportResult(
                    success = true,
                    format = format,
                    fileName = fileName,
                    locationLabel = "Downloads/AskleaApps/$fileName"
                )
            } else {
                val baseDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
                val dir = File(baseDir, "AskleaApps").apply { mkdirs() }
                val out = File(dir, fileName)
                out.writeBytes(bytes)
                AppExportResult(
                    success = true,
                    format = format,
                    fileName = fileName,
                    locationLabel = out.absolutePath
                )
            }
        }.getOrElse { err ->
            AppExportResult(
                success = false,
                format = format,
                fileName = "",
                locationLabel = "",
                errorMessage = err.localizedMessage ?: "Download failed."
            )
        }
    }

    /**
     * Requests a native Android home-screen shortcut that launches directly into the built app runner.
     * Returns a user-facing status message.
     */
    fun pinShortcutToHomeScreen(context: Context, app: BuiltAppItem): String {
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) {
            return "Your launcher doesn't support pinned shortcuts. Open from My Apps instead."
        }
        val iconBitmap = generateAppIconBitmap(app.name, app.iconSeed, app.isGame, 192)
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            putExtra(EXTRA_OPEN_APP_ID, app.id)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val shortcut = ShortcutInfoCompat.Builder(context, "asklea_app_${app.id}")
            .setShortLabel(app.name.take(18))
            .setLongLabel(app.name.take(36))
            .setIcon(IconCompat.createWithBitmap(iconBitmap))
            .setIntent(launchIntent)
            .build()

        val requested = ShortcutManagerCompat.requestPinShortcut(context, shortcut, null)
        return if (requested) {
            "Confirm on your screen to pin ${app.name}!"
        } else {
            "Couldn’t pin shortcut — check launcher permissions."
        }
    }
}
