package com.novaiptv.app.data.backup

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.content.ContextCompat
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * ذخیره و پیدا کردن فایل‌های پشتیبان در پوشهٔ عمومی Download برای تلویزیون‌هایی که انتخابگر فایل ندارند.
 * فایل‌ها هیچ‌گاه در getExternalFilesDir ذخیره نمی‌شوند تا با حذف برنامه پاک نشوند.
 */
object BackupFiles {
    const val MIME_NBK = "application/octet-stream"
    const val MIME_ZIP = "application/zip"

    fun formatBackupFileName(extension: String, timestampMs: Long = System.currentTimeMillis()): String {
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date(timestampMs))
        val cleanExt = extension.trimStart('.').lowercase(Locale.ROOT)
        return "nova-backup-$stamp.$cleanExt"
    }

    fun formatProjectBackupFileName(timestampMs: Long = System.currentTimeMillis()): String {
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date(timestampMs))
        return "nova-project-backup-$stamp.zip"
    }

    fun isBackupFileName(name: String): Boolean {
        val lower = name.lowercase(Locale.ROOT)
        return lower.startsWith("nova-backup") && (lower.endsWith(".nbk") || lower.endsWith(".zip"))
    }

    fun needsLegacyWritePermission(): Boolean = Build.VERSION.SDK_INT <= Build.VERSION_CODES.P

    fun needsLegacyReadPermission(): Boolean = Build.VERSION.SDK_INT == Build.VERSION_CODES.Q

    fun needsAllFilesPermission(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R

    fun hasFallbackWritePermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return true // MediaStore.Downloads نیاز به مجوز زمان اجرا ندارد
        }
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_EXTERNAL_STORAGE
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun hasFallbackReadPermission(context: Context): Boolean {
        return when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                Environment.isExternalStorageManager()
            }
            Build.VERSION.SDK_INT == Build.VERSION_CODES.Q -> {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.READ_EXTERNAL_STORAGE
                ) == PackageManager.PERMISSION_GRANTED
            }
            else -> {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.READ_EXTERNAL_STORAGE
                ) == PackageManager.PERMISSION_GRANTED ||
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.WRITE_EXTERNAL_STORAGE
                    ) == PackageManager.PERMISSION_GRANTED
            }
        }
    }

    fun createManageAllFilesIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val appIntent = Intent(
                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                Uri.parse("package:${context.packageName}")
            )
            if (canLaunchIntent(context, appIntent)) {
                appIntent
            } else {
                Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        }
    }

    fun canLaunchIntent(context: Context, intent: Intent): Boolean =
        intent.resolveActivity(context.packageManager) != null

    /** ذخیره همیشه در پوشه عمومی Download انجام می‌شود تا پس از حذف برنامه باقی بماند. */
    fun saveToDownloads(context: Context, name: String, bytes: ByteArray): String {
        val mimeType = if (name.lowercase(Locale.ROOT).endsWith(".zip")) MIME_ZIP else MIME_NBK
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw BackupException(BackupErrorCode.CREATE_FILE_FAILED)
            try {
                resolver.openOutputStream(uri)?.use { it.write(bytes) }
                    ?: throw BackupException(BackupErrorCode.WRITE_FILE_FAILED)
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            } catch (e: Exception) {
                resolver.delete(uri, null, null)
                if (e is BackupException) throw e
                throw BackupException(BackupErrorCode.WRITE_FILE_FAILED, e)
            }
            return "Download/$name"
        }

        if (!hasFallbackWritePermission(context)) {
            throw BackupException(BackupErrorCode.STORAGE_PERMISSION_REQUIRED)
        }
        val dir = publicDownloadsDir()
        if (!dir.exists() && !dir.mkdirs()) {
            throw BackupException(BackupErrorCode.CREATE_FILE_FAILED)
        }
        val file = File(dir, name)
        try {
            file.outputStream().use { it.write(bytes) }
        } catch (e: Exception) {
            throw BackupException(BackupErrorCode.WRITE_FILE_FAILED, e)
        }
        return file.absolutePath
    }

    /** لیست تمام فایل‌های nova-backup*.nbk / .zip در پوشه عمومی Download به ترتیب جدیدترین. */
    fun listBackups(context: Context): List<BackupFileEntry> {
        val found = LinkedHashMap<String, BackupFileEntry>()

        // ۱) بررسی MediaStore.Downloads در اندروید ۱۰ به بالا (پشتیبان‌های همین نصب)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                val resolver = context.contentResolver
                val projection = arrayOf(
                    MediaStore.Downloads._ID,
                    MediaStore.Downloads.DISPLAY_NAME,
                    MediaStore.Downloads.DATE_MODIFIED,
                    MediaStore.Downloads.SIZE
                )
                resolver.query(
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                    projection,
                    "${MediaStore.Downloads.DISPLAY_NAME} LIKE ?",
                    arrayOf("nova-backup%"),
                    "${MediaStore.Downloads.DATE_MODIFIED} DESC"
                )?.use { cursor ->
                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(0)
                        val name = cursor.getString(1) ?: continue
                        if (!isBackupFileName(name)) continue
                        val modifiedMs = cursor.getLong(2) * 1000L
                        val size = cursor.getLong(3)
                        val uri: Uri = ContentUris.withAppendedId(
                            MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                            id
                        )
                        val key = "${name.lowercase(Locale.ROOT)}:$size"
                        found[key] = BackupFileEntry(
                            name = name,
                            lastModified = modifiedMs,
                            sizeBytes = size,
                            uri = uri
                        )
                    }
                }
            }
        }

        // ۲) اسکن مستقیم پوشه عمومی Download (اندروید ۹- با مجوز، اندروید ۱۰ با legacy، اندروید ۱۱+ با مدیریت همه فایل‌ها)
        if (hasFallbackReadPermission(context)) {
            runCatching {
                publicDownloadsDir()
                    .listFiles { f -> f.isFile && isBackupFileName(f.name) }
                    ?.forEach { file ->
                        val key = "${file.name.lowercase(Locale.ROOT)}:${file.length()}"
                        if (key !in found) {
                            found[key] = BackupFileEntry(
                                name = file.name,
                                lastModified = file.lastModified(),
                                sizeBytes = file.length(),
                                file = file
                            )
                        }
                    }
            }
        }

        return found.values.sortedByDescending { it.lastModified }
    }

    fun readEntry(context: Context, entry: BackupFileEntry): ByteArray {
        val stream = when {
            entry.uri != null -> context.contentResolver.openInputStream(entry.uri)
            entry.file != null -> entry.file.inputStream()
            else -> null
        } ?: throw BackupException(BackupErrorCode.READ_FILE_FAILED)
        return try {
            stream.use { BackupCrypto.readBounded(it, BackupCrypto.MAX_APP_BACKUP_BYTES) }
        } catch (e: BackupException) {
            throw e
        } catch (e: Exception) {
            throw BackupException(BackupErrorCode.READ_FILE_FAILED, e)
        }
    }

    fun readLatest(context: Context): ByteArray? {
        val latest = listBackups(context).firstOrNull() ?: return null
        return readEntry(context, latest)
    }

    @Suppress("DEPRECATION")
    private fun publicDownloadsDir(): File =
        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
}
