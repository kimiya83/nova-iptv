package com.novaiptv.app.data.backup

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.novaiptv.app.R
import java.io.File

/** خطایی که متنش از منابع برنامه و به زبان کاربر خوانده می‌شود. */
class BackupException(val messageRes: Int) : Exception()

/** برای تلویزیون‌هایی که انتخابگر فایل ندارند: ذخیره و خواندن از پوشهٔ عمومی Download. */
object BackupFiles {

    @Suppress("DEPRECATION")
    private fun publicDownloads(): File =
        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)

    fun saveToDownloads(context: Context, name: String, bytes: ByteArray): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, "application/octet-stream")
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw BackupException(R.string.backup_error_create_file)
            resolver.openOutputStream(uri)?.use { it.write(bytes) }
                ?: throw BackupException(R.string.backup_error_write_file)
        } else {
            val dir = publicDownloads()
            dir.mkdirs()
            File(dir, name).writeBytes(bytes)
        }
        return "Download/$name"
    }

    /** همهٔ پشتیبان‌ها، تازه‌ترین اول. پوشهٔ برنامه برای فایل‌های نسخه‌های قبلی است. */
    fun list(context: Context): List<File> =
        listOfNotNull(publicDownloads(), context.getExternalFilesDir(null))
            .flatMap { dir -> dir.listFiles()?.toList().orEmpty() }
            .filter { it.isFile && it.name.startsWith("nova-backup") && it.name.endsWith(".nbk") }
            .sortedByDescending { it.lastModified() }
}
