package com.novaiptv.app.ui.settings

import android.content.Context
import androidx.annotation.StringRes
import com.novaiptv.app.R
import com.novaiptv.app.data.backup.BackupErrorCode
import com.novaiptv.app.data.backup.BackupException
import com.novaiptv.app.data.backup.BackupSection
import com.novaiptv.app.ui.theme.nova
import java.text.DateFormat
import java.util.Date
import java.util.Locale

internal val BackupBgTop get() = nova(0xFF050B14)
internal val BackupBgBottom get() = nova(0xFF0D1B2A)
internal val BackupCard get() = nova(0xFF0E2236)
internal val BackupCardBorder get() = nova(0xFF1E3A55)
internal val BackupCyan get() = nova(0xFF00D4F0)
internal val BackupTextSecondary get() = nova(0xFFB0C4D8)
internal val BackupSuccess get() = nova(0xFF22C55E)
internal val BackupWarning get() = nova(0xFFF59E0B)
internal val BackupDanger get() = nova(0xFFEF4444)

@StringRes
internal fun backupErrorRes(code: BackupErrorCode): Int = when (code) {
    BackupErrorCode.NOT_NOVA_BACKUP -> R.string.backup_err_not_nova
    BackupErrorCode.WRONG_PASSWORD_OR_CORRUPTED -> R.string.backup_err_wrong_password
    BackupErrorCode.UNSUPPORTED_VERSION -> R.string.backup_err_unsupported_version
    BackupErrorCode.INVALID_FORMAT -> R.string.backup_err_invalid_format
    BackupErrorCode.BACKUP_TOO_LARGE -> R.string.backup_err_too_large
    BackupErrorCode.CREATE_FILE_FAILED -> R.string.backup_err_create_failed
    BackupErrorCode.WRITE_FILE_FAILED -> R.string.backup_err_write_failed
    BackupErrorCode.READ_FILE_FAILED -> R.string.backup_err_read_failed
    BackupErrorCode.NO_BACKUP_FOUND -> R.string.backup_err_not_found
    BackupErrorCode.SAFETY_BACKUP_FAILED -> R.string.backup_err_safety_failed
    BackupErrorCode.STORAGE_PERMISSION_REQUIRED -> R.string.backup_err_storage_permission
    BackupErrorCode.INVALID_PASSWORD_LENGTH -> R.string.backup_err_password_short
    BackupErrorCode.PROJECT_ENTRY_UNSAFE -> R.string.backup_err_project_unsafe
    BackupErrorCode.PROJECT_LIMIT_EXCEEDED -> R.string.backup_err_project_limit
    BackupErrorCode.PROJECT_FOLDER_EMPTY -> R.string.backup_err_project_empty
    BackupErrorCode.NO_SECTION_SELECTED -> R.string.backup_err_no_section
}

internal fun formatBackupError(context: Context, error: Throwable): String {
    return if (error is BackupException) {
        context.getString(backupErrorRes(error.code))
    } else {
        context.getString(
            R.string.backup_err_generic,
            error.message ?: error.javaClass.simpleName
        )
    }
}

@StringRes
internal fun backupSectionLabelRes(section: BackupSection): Int = when (section) {
    BackupSection.PLAYLISTS -> R.string.backup_section_playlists
    BackupSection.CHANNEL_EDITS -> R.string.backup_section_channel_edits
    BackupSection.FAVORITES -> R.string.backup_section_favorites
    BackupSection.HISTORY -> R.string.backup_section_history
    BackupSection.PLAYBACK -> R.string.backup_section_playback
    BackupSection.APPEARANCE -> R.string.backup_section_appearance
    BackupSection.LANGUAGE -> R.string.backup_section_language
    BackupSection.EPG -> R.string.backup_section_epg
    BackupSection.VOD_PROGRESS -> R.string.backup_section_vod_progress
    BackupSection.REMOTE -> R.string.backup_section_remote
    BackupSection.REFRESH -> R.string.backup_section_refresh
}

internal fun formatBackupDate(timestampMs: Long): String {
    if (timestampMs <= 0L) return "—"
    return DateFormat.getDateTimeInstance(
        DateFormat.MEDIUM,
        DateFormat.SHORT,
        Locale.getDefault()
    ).format(Date(timestampMs))
}

internal fun formatByteSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format(Locale.US, "%.2f MB", mb)
    return String.format(Locale.US, "%.2f GB", mb / 1024.0)
}
