package com.novaiptv.app.data.backup

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import java.io.InputStream
import java.io.OutputStream
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * خروجی و بازیابی فایل فشردهٔ پروژه اندروید استودیو با استفاده از SAF و DocumentsContract.
 * بدون هیچ کتابخانه اضافی، با بافر کوچک جریانی (مناسب تلویزیون‌های کم‌رم) و محافظت در برابر Zip Slip.
 */
object ProjectBackupManager {
    private const val IO_BUFFER_SIZE = 16 * 1024
    const val MAX_ENTRY_COUNT = 20_000
    const val MAX_TOTAL_BYTES = 500L * 1024L * 1024L

    private val EXCLUDED_DIRS = setOf(
        "build", ".gradle", ".idea", ".cxx", ".git", "captures", ".kotlin"
    )
    private val EXCLUDED_FILE_NAMES = setOf(
        "local.properties", ".ds_store", "thumbs.db"
    )
    private val EXCLUDED_EXTENSIONS = setOf(
        "apk", "aab", "ap_", "dex", "class", "hprof", "log", "keystore", "jks"
    )

    /** بررسی اینکه مسیر نسبی باید از پشتیبان پروژه حذف شود یا نه. */
    fun shouldExclude(relativePath: String, isDirectory: Boolean): Boolean {
        val normalized = relativePath.replace('\\', '/').trim('/')
        if (normalized.isEmpty()) return false
        val segments = normalized.split('/')
        for (i in 0 until segments.size - if (isDirectory) 0 else 1) {
            if (segments[i].lowercase(Locale.ROOT) in EXCLUDED_DIRS) return true
        }
        val leaf = segments.last().lowercase(Locale.ROOT)
        if (isDirectory) return leaf in EXCLUDED_DIRS
        if (leaf in EXCLUDED_FILE_NAMES) return true
        val dot = leaf.lastIndexOf('.')
        if (dot >= 0 && dot < leaf.length - 1) {
            val ext = leaf.substring(dot + 1)
            if (ext in EXCLUDED_EXTENSIONS) return true
        }
        return false
    }

    /** پاک‌سازی و اعتبارسنجی مسیر داخلی ZIP برای جلوگیری کامل از Zip Slip. */
    fun sanitizeRelativePath(entryName: String): String {
        if (entryName.isBlank() || entryName.contains('\u0000') || entryName.contains('\\')) {
            throw BackupException(BackupErrorCode.PROJECT_ENTRY_UNSAFE)
        }
        if (entryName.startsWith("/") || Regex("^[A-Za-z]:").containsMatchIn(entryName)) {
            throw BackupException(BackupErrorCode.PROJECT_ENTRY_UNSAFE)
        }
        val cleaned = entryName.trimEnd('/')
        if (cleaned.isEmpty()) {
            throw BackupException(BackupErrorCode.PROJECT_ENTRY_UNSAFE)
        }
        val parts = cleaned.split('/')
        for (part in parts) {
            if (part.isEmpty() || part == "." || part == ".." || part.any { it.code < 32 }) {
                throw BackupException(BackupErrorCode.PROJECT_ENTRY_UNSAFE)
            }
        }
        return parts.joinToString("/")
    }

    /** بررسی محتوای فایل ZIP پروژه بدون استخراج در حافظه. */
    fun inspectZip(inputStream: InputStream): ProjectBackupInfo {
        var fileCount = 0
        var totalBytes = 0L
        var hasGradle = false
        var hasManifest = false
        val topLevel = linkedSetOf<String>()
        val samples = mutableListOf<String>()
        val buffer = ByteArray(IO_BUFFER_SIZE)

        ZipInputStream(inputStream).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.isDirectory) {
                    val dirPath = sanitizeRelativePath(entry.name)
                    topLevel += dirPath.substringBefore('/')
                    zip.closeEntry()
                    continue
                }
                val path = sanitizeRelativePath(entry.name)
                fileCount++
                if (fileCount > MAX_ENTRY_COUNT) {
                    throw BackupException(BackupErrorCode.PROJECT_LIMIT_EXCEEDED)
                }
                val lower = path.lowercase(Locale.ROOT)
                if (lower.endsWith("build.gradle.kts") || lower.endsWith("build.gradle") || lower.endsWith("settings.gradle.kts")) {
                    hasGradle = true
                }
                if (lower.endsWith("androidmanifest.xml")) {
                    hasManifest = true
                }
                topLevel += path.substringBefore('/')
                if (samples.size < 12) samples += path

                while (true) {
                    val read = zip.read(buffer)
                    if (read <= 0) break
                    totalBytes += read
                    if (totalBytes > MAX_TOTAL_BYTES) {
                        throw BackupException(BackupErrorCode.PROJECT_LIMIT_EXCEEDED)
                    }
                }
                zip.closeEntry()
            }
        }

        if (fileCount == 0) {
            throw BackupException(BackupErrorCode.PROJECT_FOLDER_EMPTY)
        }
        return ProjectBackupInfo(
            fileCount = fileCount,
            totalBytes = totalBytes,
            hasGradle = hasGradle,
            hasManifest = hasManifest,
            topLevelEntries = topLevel.take(20),
            sampleFiles = samples
        )
    }

    /** خروجی گرفتن از پوشه انتخاب‌شده با SAF به یک فایل ZIP. */
    fun exportTreeToZip(
        context: Context,
        treeUri: Uri,
        outputStream: OutputStream,
        onProgress: (filesDone: Int, currentPath: String) -> Unit = { _, _ -> }
    ): ProjectTransferResult {
        val resolver = context.contentResolver
        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val buffer = ByteArray(IO_BUFFER_SIZE)
        var fileCount = 0
        var totalBytes = 0L
        var skippedCount = 0

        ZipOutputStream(outputStream).use { zip ->
            fun walk(parentDocId: String, prefix: String) {
                val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
                val projection = arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE
                )
                resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                    while (cursor.moveToNext()) {
                        val docId = cursor.getString(0) ?: continue
                        val name = cursor.getString(1) ?: continue
                        val mime = cursor.getString(2) ?: ""
                        val relative = if (prefix.isEmpty()) name else "$prefix/$name"
                        val isDir = mime == DocumentsContract.Document.MIME_TYPE_DIR
                        if (shouldExclude(relative, isDir)) {
                            skippedCount++
                            continue
                        }
                        if (isDir) {
                            walk(docId, relative)
                        } else {
                            fileCount++
                            if (fileCount > MAX_ENTRY_COUNT) {
                                throw BackupException(BackupErrorCode.PROJECT_LIMIT_EXCEEDED)
                            }
                            onProgress(fileCount, relative)
                            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                            zip.putNextEntry(ZipEntry(relative))
                            resolver.openInputStream(docUri)?.use { input ->
                                while (true) {
                                    val read = input.read(buffer)
                                    if (read <= 0) break
                                    totalBytes += read
                                    if (totalBytes > MAX_TOTAL_BYTES) {
                                        throw BackupException(BackupErrorCode.PROJECT_LIMIT_EXCEEDED)
                                    }
                                    zip.write(buffer, 0, read)
                                }
                            }
                            zip.closeEntry()
                        }
                    }
                }
            }
            walk(rootDocId, "")
        }

        if (fileCount == 0) {
            throw BackupException(BackupErrorCode.PROJECT_FOLDER_EMPTY)
        }
        return ProjectTransferResult(fileCount, totalBytes, skippedCount)
    }

    /** بازیابی فایل ZIP پروژه در پوشه مقصد انتخاب‌شده با SAF. */
    fun restoreZipToTree(
        context: Context,
        zipStream: InputStream,
        targetTreeUri: Uri,
        onProgress: (filesDone: Int, currentPath: String) -> Unit = { _, _ -> }
    ): ProjectTransferResult {
        val resolver = context.contentResolver
        val rootDocId = DocumentsContract.getTreeDocumentId(targetTreeUri)
        val rootDocUri = DocumentsContract.buildDocumentUriUsingTree(targetTreeUri, rootDocId)
        val dirCache = HashMap<String, Uri>()
        dirCache[""] = rootDocUri
        val buffer = ByteArray(IO_BUFFER_SIZE)
        var fileCount = 0
        var totalBytes = 0L

        fun findChild(parentUri: Uri, displayName: String): Pair<Uri, String>? {
            val parentDocId = DocumentsContract.getDocumentId(parentUri)
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(targetTreeUri, parentDocId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE
            )
            resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                while (cursor.moveToNext()) {
                    val docId = cursor.getString(0) ?: continue
                    val name = cursor.getString(1) ?: continue
                    val mime = cursor.getString(2) ?: ""
                    if (name == displayName) {
                        return DocumentsContract.buildDocumentUriUsingTree(targetTreeUri, docId) to mime
                    }
                }
            }
            return null
        }

        fun ensureDirectory(relativeDir: String): Uri {
            dirCache[relativeDir]?.let { return it }
            val parts = relativeDir.split('/').filter { it.isNotEmpty() }
            var currentPath = ""
            var currentUri = rootDocUri
            for (part in parts) {
                currentPath = if (currentPath.isEmpty()) part else "$currentPath/$part"
                val cached = dirCache[currentPath]
                if (cached != null) {
                    currentUri = cached
                    continue
                }
                val existing = findChild(currentUri, part)
                val nextUri = if (existing != null && existing.second == DocumentsContract.Document.MIME_TYPE_DIR) {
                    existing.first
                } else {
                    DocumentsContract.createDocument(
                        resolver,
                        currentUri,
                        DocumentsContract.Document.MIME_TYPE_DIR,
                        part
                    ) ?: throw BackupException(BackupErrorCode.CREATE_FILE_FAILED)
                }
                dirCache[currentPath] = nextUri
                currentUri = nextUri
            }
            return currentUri
        }

        ZipInputStream(zipStream).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.isDirectory) {
                    val cleanDir = sanitizeRelativePath(entry.name)
                    ensureDirectory(cleanDir)
                    zip.closeEntry()
                    continue
                }
                val cleanPath = sanitizeRelativePath(entry.name)
                fileCount++
                if (fileCount > MAX_ENTRY_COUNT) {
                    throw BackupException(BackupErrorCode.PROJECT_LIMIT_EXCEEDED)
                }
                onProgress(fileCount, cleanPath)

                val slash = cleanPath.lastIndexOf('/')
                val parentPath = if (slash >= 0) cleanPath.substring(0, slash) else ""
                val fileName = if (slash >= 0) cleanPath.substring(slash + 1) else cleanPath
                val parentUri = if (parentPath.isEmpty()) rootDocUri else ensureDirectory(parentPath)

                val existing = findChild(parentUri, fileName)
                val targetUri = if (existing != null && existing.second != DocumentsContract.Document.MIME_TYPE_DIR) {
                    existing.first
                } else {
                    DocumentsContract.createDocument(
                        resolver,
                        parentUri,
                        guessMimeType(fileName),
                        fileName
                    ) ?: throw BackupException(BackupErrorCode.CREATE_FILE_FAILED)
                }

                resolver.openOutputStream(targetUri, "wt")?.use { out ->
                    while (true) {
                        val read = zip.read(buffer)
                        if (read <= 0) break
                        totalBytes += read
                        if (totalBytes > MAX_TOTAL_BYTES) {
                            throw BackupException(BackupErrorCode.PROJECT_LIMIT_EXCEEDED)
                        }
                        out.write(buffer, 0, read)
                    }
                } ?: throw BackupException(BackupErrorCode.WRITE_FILE_FAILED)

                zip.closeEntry()
            }
        }

        if (fileCount == 0) {
            throw BackupException(BackupErrorCode.PROJECT_FOLDER_EMPTY)
        }
        return ProjectTransferResult(fileCount, totalBytes)
    }

    private fun guessMimeType(name: String): String {
        val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return when (ext) {
            "kt", "kts", "java", "txt", "md", "gradle", "properties", "gitignore" -> "text/plain"
            "xml" -> "application/xml"
            "json" -> "application/json"
            "png" -> "image/png"
            "jpg", "jpeg" -> "image/jpeg"
            "webp" -> "image/webp"
            else -> "application/octet-stream"
        }
    }
}
