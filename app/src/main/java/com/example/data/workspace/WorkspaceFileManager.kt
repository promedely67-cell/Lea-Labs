package com.example.data.workspace

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class WorkspaceEntry(
    val relativePath: String, // e.g. "websites/index.html"
    val name: String,
    val folder: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val modifiedAt: Long
) {
    val extension: String get() = name.substringAfterLast('.', "").lowercase()
    val isHtml: Boolean get() = extension == "html" || extension == "htm"
}

data class WorkspaceExportResult(
    val success: Boolean,
    val locationLabel: String,
    val errorMessage: String? = null
)

class WorkspaceFileManager(private val context: Context) {

    val rootDir: File by lazy {
        File(context.filesDir, "vela_workspace").apply { mkdirs() }
    }

    /**
     * Prevents path traversal (../, leading slashes, null bytes) and keeps every operation
     * strictly inside `filesDir/vela_workspace`.
     */
    private fun safeResolve(relativePath: String): File {
        val cleaned = relativePath
            .replace('\\', '/')
            .replace("\u0000", "")
            .trim()
            .trimStart('/')
        require(cleaned.isNotEmpty()) { "File path cannot be empty." }
        val segments = cleaned.split('/').filter { it.isNotEmpty() && it != "." }
        require(segments.isNotEmpty() && segments.none { it == ".." }) {
            "Invalid file path."
        }
        val target = File(rootDir, segments.joinToString("/")).canonicalFile
        val rootCanonical = rootDir.canonicalFile
        require(target.path.startsWith(rootCanonical.path + File.separator) || target == rootCanonical) {
            "Access outside Asklea Workspace is blocked."
        }
        return target
    }

    fun sanitizeName(raw: String, fallback: String): String {
        val cleaned = raw
            .replace('\\', '/')
            .substringAfterLast('/')
            .replace(Regex("[^a-zA-Z0-9._-]"), "_")
            .trim('.', '_', ' ')
        return cleaned.take(64).ifEmpty { fallback }
    }

    fun sanitizeFolder(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        return raw.replace('\\', '/')
            .split('/')
            .map { it.replace(Regex("[^a-zA-Z0-9_-]"), "_").trim('_') }
            .filter { it.isNotEmpty() && it != ".." && it != "." }
            .take(3)
            .joinToString("/")
    }

    suspend fun listEntries(): List<WorkspaceEntry> = withContext(Dispatchers.IO) {
        if (!rootDir.exists()) return@withContext emptyList()
        val entries = mutableListOf<WorkspaceEntry>()
        rootDir.walkTopDown().forEach { file ->
            if (file == rootDir) return@forEach
            val rel = file.relativeTo(rootDir).path.replace('\\', '/')
            val parentRel = if ('/' in rel) rel.substringBeforeLast('/') else ""
            entries.add(
                WorkspaceEntry(
                    relativePath = rel,
                    name = file.name,
                    folder = parentRel,
                    isDirectory = file.isDirectory,
                    sizeBytes = if (file.isFile) file.length() else 0L,
                    modifiedAt = file.lastModified()
                )
            )
        }
        entries.sortedWith(
            compareBy<WorkspaceEntry>({ !it.isDirectory }, { it.folder }, { it.name.lowercase() })
        )
    }

    suspend fun writeFile(folder: String, fileName: String, content: String): WorkspaceEntry =
        withContext(Dispatchers.IO) {
            val safeFolder = sanitizeFolder(folder)
            val safeFile = sanitizeName(fileName, "document.txt")
            val rel = if (safeFolder.isNotEmpty()) "$safeFolder/$safeFile" else safeFile
            val target = safeResolve(rel)
            target.parentFile?.mkdirs()
            target.writeText(content, Charsets.UTF_8)
            WorkspaceEntry(
                relativePath = rel,
                name = target.name,
                folder = safeFolder,
                isDirectory = false,
                sizeBytes = target.length(),
                modifiedAt = target.lastModified()
            )
        }

    suspend fun readFile(relativePath: String): String = withContext(Dispatchers.IO) {
        val target = safeResolve(relativePath)
        require(target.exists() && target.isFile) { "File not found." }
        target.readText(Charsets.UTF_8)
    }

    suspend fun createFolder(folderPath: String): String = withContext(Dispatchers.IO) {
        val safe = sanitizeFolder(folderPath)
        require(safe.isNotEmpty()) { "Enter a valid folder name." }
        safeResolve(safe).mkdirs()
        safe
    }

    suspend fun moveFile(relativePath: String, targetFolder: String): WorkspaceEntry =
        withContext(Dispatchers.IO) {
            val src = safeResolve(relativePath)
            require(src.exists() && src.isFile) { "File not found." }
            val safeFolder = sanitizeFolder(targetFolder)
            val destRel = if (safeFolder.isNotEmpty()) "$safeFolder/${src.name}" else src.name
            val dest = safeResolve(destRel)
            dest.parentFile?.mkdirs()
            if (src.canonicalPath != dest.canonicalPath) {
                src.copyTo(dest, overwrite = true)
                src.delete()
            }
            WorkspaceEntry(
                relativePath = destRel,
                name = dest.name,
                folder = safeFolder,
                isDirectory = false,
                sizeBytes = dest.length(),
                modifiedAt = dest.lastModified()
            )
        }

    suspend fun deleteEntry(relativePath: String): Boolean = withContext(Dispatchers.IO) {
        val target = safeResolve(relativePath)
        if (!target.exists()) return@withContext false
        if (target.isDirectory) target.deleteRecursively() else target.delete()
    }

    fun getContentUri(relativePath: String): Uri {
        val target = safeResolve(relativePath)
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            target
        )
    }

    fun inferMimeType(fileName: String): String = when (fileName.substringAfterLast('.', "").lowercase()) {
        "html", "htm" -> "text/html"
        "css" -> "text/css"
        "js" -> "application/javascript"
        "json" -> "application/json"
        "md" -> "text/markdown"
        "py" -> "text/x-python"
        "cpp", "cc", "h", "hpp", "c" -> "text/x-c"
        "kt", "java" -> "text/plain"
        "sh" -> "text/x-sh"
        "ps1" -> "text/plain"
        else -> "text/plain"
    }

    fun buildOpenInBrowserIntent(relativePath: String): Intent {
        val uri = getContentUri(relativePath)
        val mime = inferMimeType(relativePath)
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun buildShareFileIntent(relativePath: String): Intent {
        val uri = getContentUri(relativePath)
        val mime = inferMimeType(relativePath)
        return Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    suspend fun exportToDownloads(relativePath: String): WorkspaceExportResult =
        withContext(Dispatchers.IO) {
            val target = safeResolve(relativePath)
            if (!target.exists() || !target.isFile) {
                return@withContext WorkspaceExportResult(false, "", "File no longer exists.")
            }
            val bytes = target.readBytes()
            val mime = inferMimeType(target.name)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, target.name)
                    put(MediaStore.Downloads.MIME_TYPE, mime)
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/AskleaWorkspace")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return@withContext WorkspaceExportResult(false, "", "Could not create Downloads entry.")
                return@withContext runCatching {
                    resolver.openOutputStream(uri)?.use { it.write(bytes) }
                        ?: error("Unable to open output stream.")
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    WorkspaceExportResult(true, "Downloads/AskleaWorkspace/${target.name}")
                }.getOrElse { err ->
                    runCatching { resolver.delete(uri, null, null) }
                    WorkspaceExportResult(false, "", err.localizedMessage ?: "Export failed.")
                }
            } else {
                return@withContext runCatching {
                    val baseDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
                    val dir = File(baseDir, "AskleaWorkspace").apply { mkdirs() }
                    val out = File(dir, target.name)
                    out.writeBytes(bytes)
                    WorkspaceExportResult(true, out.absolutePath)
                }.getOrElse { err ->
                    WorkspaceExportResult(false, "", err.localizedMessage ?: "Export failed.")
                }
            }
        }
}
