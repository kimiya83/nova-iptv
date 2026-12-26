package com.novaiptv.app.data.backup

import android.net.Uri
import java.io.File

/** کدهای خطای لایه پشتیبان‌گیری؛ متن قابل نمایش از strings.xml خوانده می‌شود. */
enum class BackupErrorCode {
    NOT_NOVA_BACKUP,
    WRONG_PASSWORD_OR_CORRUPTED,
    UNSUPPORTED_VERSION,
    INVALID_FORMAT,
    BACKUP_TOO_LARGE,
    CREATE_FILE_FAILED,
    WRITE_FILE_FAILED,
    READ_FILE_FAILED,
    NO_BACKUP_FOUND,
    SAFETY_BACKUP_FAILED,
    STORAGE_PERMISSION_REQUIRED,
    INVALID_PASSWORD_LENGTH,
    PROJECT_ENTRY_UNSAFE,
    PROJECT_LIMIT_EXCEEDED,
    PROJECT_FOLDER_EMPTY,
    NO_SECTION_SELECTED
}

class BackupException(
    val code: BackupErrorCode,
    cause: Throwable? = null
) : Exception(code.name, cause)

/** بخش‌های قابل انتخاب هنگام پشتیبان‌گیری و بازیابی گزینشی. */
enum class BackupSection(val prefsNames: List<String> = emptyList()) {
    PLAYLISTS,
    CHANNEL_EDITS,
    FAVORITES,
    HISTORY,
    PLAYBACK(listOf("player_prefs", "nova_quality_prefs")),
    APPEARANCE(listOf("appearance", "channel_menu")),
    LANGUAGE,
    EPG(listOf("epg_match", "epg_offset", "epg_sources")),
    VOD_PROGRESS(listOf("vod_progress")),
    REMOTE(listOf("remote_prefs")),
    REFRESH(listOf("playlist_refresh"));

    companion object {
        val ALL_PREFS: List<String> = entries.flatMap { it.prefsNames }

        fun fromNames(names: Collection<String>): Set<BackupSection> =
            names.mapNotNull { name -> entries.firstOrNull { it.name == name } }.toSet()
    }
}

/** خلاصه غیرحساس فایل پشتیبان (بدون رمز، نام کاربری یا آدرس سرور). */
data class BackupSummary(
    val format: String,
    val version: Int,
    val appVersion: String,
    val createdAt: Long,
    val playlistCount: Int,
    val favoriteCount: Int,
    val historyCount: Int,
    val editsCount: Int,
    val language: String,
    val sections: Set<BackupSection>,
    val sizeBytes: Long,
    val encrypted: Boolean = true,
    val isUnlocked: Boolean = false
)

/** یک فایل پشتیبان پیدا‌شده در پوشه عمومی Download یا انتخابگر. */
data class BackupFileEntry(
    val name: String,
    val lastModified: Long,
    val sizeBytes: Long,
    val uri: Uri? = null,
    val file: File? = null,
    val isZip: Boolean = name.lowercase().endsWith(".zip")
)

/** گزارش بررسی فایل فشرده پروژه اندروید استودیو. */
data class ProjectBackupInfo(
    val fileCount: Int,
    val totalBytes: Long,
    val hasGradle: Boolean,
    val hasManifest: Boolean,
    val topLevelEntries: List<String>,
    val sampleFiles: List<String>
)

/** نتیجه عملیات پشتیبان/بازیابی پروژه. */
data class ProjectTransferResult(
    val fileCount: Int,
    val totalBytes: Long,
    val skippedCount: Int = 0
)
