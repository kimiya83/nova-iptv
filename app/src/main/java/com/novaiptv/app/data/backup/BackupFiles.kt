package com.novaiptv.app.data.backup

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File

/** برای تلویزیون‌هایی که انتخابگر فایل ندارند: ذخیره و خواندن از پوشهٔ Download. */
object BackupFiles {

    fun saveToDownloads(context: Context, name: String, bytes: ByteArray): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, "application/octet-stream")
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: error("ساخت فایل ممکن نشد")
            resolver.openOutputStream(uri)?.use { it.write(bytes) } ?: error("نوشتن فایل ممکن نشد")
            return "Download/$name"
        }
        val file = File(context.getExternalFilesDir(null), name)
        file.writeBytes(bytes)
        return file.absolutePath
    }

    /** آخرین پشتیبانی که همین نصب برنامه ساخته است. */
    fun readLatest(context: Context): ByteArray? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            resolver.query(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.Downloads._ID),
                "${MediaStore.Downloads.DISPLAY_NAME} LIKE ?",
                arrayOf("nova-backup%"),
                "${MediaStore.Downloads.DATE_ADDED} DESC"
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val uri: Uri = ContentUris.withAppendedId(
                        MediaStore.Downloads.EXTERNAL_CONTENT_URI, cursor.getLong(0)
                    )
                    return resolver.openInputStream(uri)?.use { it.readBytes() }
                }
            }
            return null
        }
        return context.getExternalFilesDir(null)
            ?.listFiles { f -> f.name.startsWith("nova-backup") }
            ?.maxByOrNull { it.lastModified() }
            ?.readBytes()
    }
}
