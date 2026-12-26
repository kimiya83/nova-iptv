package com.novaiptv.app.ui.settings

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novaiptv.app.R
import com.novaiptv.app.data.backup.BackupCrypto
import com.novaiptv.app.data.backup.BackupErrorCode
import com.novaiptv.app.data.backup.BackupException
import com.novaiptv.app.data.backup.BackupFileEntry
import com.novaiptv.app.data.backup.BackupFiles
import com.novaiptv.app.data.backup.BackupManager
import com.novaiptv.app.data.backup.BackupSection
import com.novaiptv.app.data.backup.BackupSummary
import com.novaiptv.app.data.backup.ProjectBackupInfo
import com.novaiptv.app.data.backup.ProjectBackupManager
import com.novaiptv.app.ui.components.novaFocusSurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class BackupStatusTone { INFO, SUCCESS, ERROR }
private enum class PickerAction { RESTORE, INFO }
private enum class PendingPermissionAction { SAVE_DOWNLOAD, LIST_RESTORE, LIST_INFO }

private fun restartApp(context: Context) {
    val pm = context.packageManager
    val intent = pm.getLeanbackLaunchIntentForPackage(context.packageName)
        ?: pm.getLaunchIntentForPackage(context.packageName)
    intent?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    if (intent != null) context.startActivity(intent)
    android.os.Process.killProcess(android.os.Process.myPid())
}

@Composable
fun BackupScreen() {
    val context = LocalContext.current
    val app = context.applicationContext
    val scope = rememberCoroutineScope()

    // رمز عبور فقط در حافظه موقت نگه داشته می‌شود (نه rememberSaveable) و هنگام خروج پاک می‌شود.
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var exportAsZip by remember { mutableStateOf(true) }

    var busy by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf("") }
    var statusTone by remember { mutableStateOf(BackupStatusTone.INFO) }
    var hasSafetyBackup by remember { mutableStateOf(BackupManager.hasSafetyBackup(app)) }

    // وضعیت دیالوگ‌ها و جریان‌های چندمرحله‌ای
    var downloadFiles by remember { mutableStateOf<List<BackupFileEntry>?>(null) }
    var pickerAction by remember { mutableStateOf(PickerAction.RESTORE) }
    var showAllFilesDialog by remember { mutableStateOf(false) }
    var pendingPermissionAction by remember { mutableStateOf<PendingPermissionAction?>(null) }

    var pendingRestoreBytes by remember { mutableStateOf<ByteArray?>(null) }
    var pendingRestoreSummary by remember { mutableStateOf<BackupSummary?>(null) }

    var infoDialogSummary by remember { mutableStateOf<BackupSummary?>(null) }
    var infoDialogBytes by remember { mutableStateOf<ByteArray?>(null) }
    var infoDialogFileName by remember { mutableStateOf("") }

    var pendingProjectSourceTree by remember { mutableStateOf<Uri?>(null) }
    var pendingProjectRestoreZip by remember { mutableStateOf<Uri?>(null) }
    var pendingProjectInfo by remember { mutableStateOf<ProjectBackupInfo?>(null) }
    var pendingProjectTargetTree by remember { mutableStateOf<Uri?>(null) }
    var createProjectSafetyZip by remember { mutableStateOf(true) }

    DisposableEffect(Unit) {
        onDispose { password = "" }
    }

    fun setMessage(msg: String, tone: BackupStatusTone = BackupStatusTone.INFO) {
        statusMessage = msg
        statusTone = tone
    }

    fun runTask(block: suspend () -> Pair<String, BackupStatusTone>) {
        if (busy) return
        busy = true
        setMessage(app.getString(R.string.backup_working), BackupStatusTone.INFO)
        scope.launch {
            val (msg, tone) = try {
                withContext(Dispatchers.IO) { block() }
            } catch (e: Exception) {
                formatBackupError(app, e) to BackupStatusTone.ERROR
            }
            setMessage(msg, tone)
            hasSafetyBackup = BackupManager.hasSafetyBackup(app)
            busy = false
        }
    }

    fun requirePassword(): Boolean {
        if (password.length >= 6) return true
        setMessage(app.getString(R.string.backup_err_password_short), BackupStatusTone.ERROR)
        return false
    }

    fun readUriBytesBounded(uri: Uri): ByteArray {
        val stream = app.contentResolver.openInputStream(uri)
            ?: throw BackupException(BackupErrorCode.READ_FILE_FAILED)
        return stream.use { BackupCrypto.readBounded(it, BackupCrypto.MAX_APP_BACKUP_BYTES) }
    }

    fun prepareRestoreFromBytes(bytes: ByteArray) {
        runTask {
            val summary = BackupManager.inspectWithPassword(bytes, password)
            withContext(Dispatchers.Main) {
                pendingRestoreBytes = bytes
                pendingRestoreSummary = summary
            }
            app.getString(R.string.backup_preview_ready) to BackupStatusTone.INFO
        }
    }

    fun prepareInfoFromBytes(bytes: ByteArray, fileName: String) {
        runTask {
            val summary = if (password.length >= 6) {
                runCatching { BackupManager.inspectWithPassword(bytes, password) }
                    .getOrElse { BackupManager.inspectFileMeta(bytes) ?: throw it }
            } else {
                BackupManager.inspectFileMeta(bytes)
                    ?: throw BackupException(BackupErrorCode.NOT_NOVA_BACKUP)
            }
            withContext(Dispatchers.Main) {
                infoDialogBytes = bytes
                infoDialogFileName = fileName
                infoDialogSummary = summary
            }
            app.getString(R.string.backup_info_loaded) to BackupStatusTone.SUCCESS
        }
    }

    fun performSaveToDownloads() {
        runTask {
            val ext = if (exportAsZip) "zip" else "nbk"
            val name = BackupFiles.formatBackupFileName(ext)
            val bytes = if (exportAsZip) {
                BackupManager.createZipBytes(app, password).first
            } else {
                BackupManager.create(app, password)
            }
            val location = BackupFiles.saveToDownloads(app, name, bytes)
            app.getString(R.string.backup_saved_to, location) to BackupStatusTone.SUCCESS
        }
    }

    fun loadDownloadList(action: PickerAction) {
        pickerAction = action
        runTask {
            val list = BackupFiles.listBackups(app)
            if (list.isEmpty()) {
                throw BackupException(BackupErrorCode.NO_BACKUP_FOUND)
            }
            withContext(Dispatchers.Main) {
                downloadFiles = list
            }
            app.getString(R.string.backup_found_count, list.size) to BackupStatusTone.INFO
        }
    }

    val legacyPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val action = pendingPermissionAction
        pendingPermissionAction = null
        if (!granted) {
            setMessage(app.getString(R.string.backup_err_storage_permission), BackupStatusTone.ERROR)
            return@rememberLauncherForActivityResult
        }
        when (action) {
            PendingPermissionAction.SAVE_DOWNLOAD -> performSaveToDownloads()
            PendingPermissionAction.LIST_RESTORE -> loadDownloadList(PickerAction.RESTORE)
            PendingPermissionAction.LIST_INFO -> loadDownloadList(PickerAction.INFO)
            null -> Unit
        }
    }

    val manageAllFilesLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        val action = pendingPermissionAction
        pendingPermissionAction = null
        when (action) {
            PendingPermissionAction.LIST_RESTORE -> loadDownloadList(PickerAction.RESTORE)
            PendingPermissionAction.LIST_INFO -> loadDownloadList(PickerAction.INFO)
            else -> Unit
        }
    }

    fun requestFallbackList(action: PickerAction) {
        pickerAction = action
        val targetAction = if (action == PickerAction.RESTORE) {
            PendingPermissionAction.LIST_RESTORE
        } else {
            PendingPermissionAction.LIST_INFO
        }
        when {
            BackupFiles.hasFallbackReadPermission(app) -> loadDownloadList(action)
            BackupFiles.needsAllFilesPermission() -> {
                pendingPermissionAction = targetAction
                showAllFilesDialog = true
            }
            BackupFiles.needsLegacyReadPermission() -> {
                pendingPermissionAction = targetAction
                legacyPermissionLauncher.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
            else -> {
                pendingPermissionAction = targetAction
                legacyPermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
        }
    }

    // لانچرهای SAF (بدون نیاز به مجوز اضافه روی دستگاه‌های دارای انتخابگر فایل)
    val createAppZipLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(BackupFiles.MIME_ZIP)
    ) { uri ->
        if (uri != null) runTask {
            val out = app.contentResolver.openOutputStream(uri)
                ?: throw BackupException(BackupErrorCode.WRITE_FILE_FAILED)
            val summary = out.use {
                BackupManager.createZipToStream(app, password, it)
            }
            app.getString(R.string.backup_saved_summary, summary.playlistCount, summary.favoriteCount) to
                BackupStatusTone.SUCCESS
        }
    }

    val createAppNbkLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(BackupFiles.MIME_NBK)
    ) { uri ->
        if (uri != null) runTask {
            val (bytes, summary) = BackupManager.createPayload(app, password)
            app.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                ?: throw BackupException(BackupErrorCode.WRITE_FILE_FAILED)
            app.getString(R.string.backup_saved_summary, summary.playlistCount, summary.favoriteCount) to
                BackupStatusTone.SUCCESS
        }
    }

    val openAppBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runTask {
                val bytes = readUriBytesBounded(uri)
                if (pickerAction == PickerAction.INFO) {
                    val name = uri.lastPathSegment?.substringAfterLast('/') ?: ""
                    val summary = if (password.length >= 6) {
                        runCatching { BackupManager.inspectWithPassword(bytes, password) }
                            .getOrElse { BackupManager.inspectFileMeta(bytes) ?: throw it }
                    } else {
                        BackupManager.inspectFileMeta(bytes)
                            ?: throw BackupException(BackupErrorCode.NOT_NOVA_BACKUP)
                    }
                    withContext(Dispatchers.Main) {
                        infoDialogBytes = bytes
                        infoDialogFileName = name
                        infoDialogSummary = summary
                    }
                    app.getString(R.string.backup_info_loaded) to BackupStatusTone.SUCCESS
                } else {
                    val summary = BackupManager.inspectWithPassword(bytes, password)
                    withContext(Dispatchers.Main) {
                        pendingRestoreBytes = bytes
                        pendingRestoreSummary = summary
                    }
                    app.getString(R.string.backup_preview_ready) to BackupStatusTone.INFO
                }
            }
        }
    }

    // لانچرهای پشتیبان کامل پروژه اندروید استودیو
    val createProjectZipLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(BackupFiles.MIME_ZIP)
    ) { destUri ->
        val srcTree = pendingProjectSourceTree
        pendingProjectSourceTree = null
        if (destUri != null && srcTree != null) {
            runTask {
                val out = app.contentResolver.openOutputStream(destUri)
                    ?: throw BackupException(BackupErrorCode.WRITE_FILE_FAILED)
                val result = out.use { stream ->
                    ProjectBackupManager.exportTreeToZip(app, srcTree, stream) { count, path ->
                        if (count % 10 == 0 || count == 1) {
                            Handler(Looper.getMainLooper()).post {
                                setMessage(app.getString(R.string.project_progress, count, path))
                            }
                        }
                    }
                }
                app.getString(
                    R.string.project_export_success,
                    result.fileCount,
                    formatByteSize(result.totalBytes)
                ) to BackupStatusTone.SUCCESS
            }
        }
    }

    val pickProjectExportTreeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            pendingProjectSourceTree = treeUri
            runCatching {
                createProjectZipLauncher.launch(BackupFiles.formatProjectBackupFileName())
            }.onFailure {
                pendingProjectSourceTree = null
                setMessage(app.getString(R.string.backup_picker_unavailable), BackupStatusTone.ERROR)
            }
        }
    }

    val createProjectSafetyZipLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(BackupFiles.MIME_ZIP)
    ) { safetyDestUri ->
        val zipUri = pendingProjectRestoreZip
        val targetTree = pendingProjectTargetTree
        pendingProjectRestoreZip = null
        pendingProjectTargetTree = null
        if (safetyDestUri != null && zipUri != null && targetTree != null) {
            runTask {
                // ابتدا پشتیبان ایمنی پوشه مقصد گرفته می‌شود
                val safetyOut = app.contentResolver.openOutputStream(safetyDestUri)
                    ?: throw BackupException(BackupErrorCode.SAFETY_BACKUP_FAILED)
                runCatching {
                    safetyOut.use { ProjectBackupManager.exportTreeToZip(app, targetTree, it) }
                }
                val zipIn = app.contentResolver.openInputStream(zipUri)
                    ?: throw BackupException(BackupErrorCode.READ_FILE_FAILED)
                val result = zipIn.use { stream ->
                    ProjectBackupManager.restoreZipToTree(app, stream, targetTree) { count, path ->
                        if (count % 10 == 0 || count == 1) {
                            Handler(Looper.getMainLooper()).post {
                                setMessage(app.getString(R.string.project_progress, count, path))
                            }
                        }
                    }
                }
                app.getString(
                    R.string.project_restore_success,
                    result.fileCount,
                    formatByteSize(result.totalBytes)
                ) to BackupStatusTone.SUCCESS
            }
        }
    }

    val pickProjectTargetTreeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { targetTree ->
        val zipUri = pendingProjectRestoreZip
        if (targetTree != null && zipUri != null) {
            if (createProjectSafetyZip) {
                pendingProjectTargetTree = targetTree
                runCatching {
                    createProjectSafetyZipLauncher.launch(
                        "nova-project-safety-" + BackupFiles.formatProjectBackupFileName().removePrefix("nova-project-backup-")
                    )
                }.onFailure {
                    pendingProjectTargetTree = null
                    pendingProjectRestoreZip = null
                    setMessage(app.getString(R.string.backup_picker_unavailable), BackupStatusTone.ERROR)
                }
            } else {
                pendingProjectRestoreZip = null
                runTask {
                    val zipIn = app.contentResolver.openInputStream(zipUri)
                        ?: throw BackupException(BackupErrorCode.READ_FILE_FAILED)
                    val result = zipIn.use { stream ->
                        ProjectBackupManager.restoreZipToTree(app, stream, targetTree) { count, path ->
                            if (count % 10 == 0 || count == 1) {
                                Handler(Looper.getMainLooper()).post {
                                    setMessage(app.getString(R.string.project_progress, count, path))
                                }
                            }
                        }
                    }
                    app.getString(
                        R.string.project_restore_success,
                        result.fileCount,
                        formatByteSize(result.totalBytes)
                    ) to BackupStatusTone.SUCCESS
                }
            }
        }
    }

    val openProjectZipLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runTask {
                val input = app.contentResolver.openInputStream(uri)
                    ?: throw BackupException(BackupErrorCode.READ_FILE_FAILED)
                val info = input.use { ProjectBackupManager.inspectZip(it) }
                withContext(Dispatchers.Main) {
                    pendingProjectRestoreZip = uri
                    pendingProjectInfo = info
                }
                app.getString(R.string.backup_preview_ready) to BackupStatusTone.INFO
            }
        }
    }

    // ───────────────────────── دیالوگ‌ها ─────────────────────────

    downloadFiles?.let { files ->
        DownloadFilePickerDialog(
            files = files,
            onSelect = { entry ->
                downloadFiles = null
                runTask {
                    val bytes = BackupFiles.readEntry(app, entry)
                    if (pickerAction == PickerAction.INFO) {
                        val summary = if (password.length >= 6) {
                            runCatching { BackupManager.inspectWithPassword(bytes, password) }
                                .getOrElse { BackupManager.inspectFileMeta(bytes) ?: throw it }
                        } else {
                            BackupManager.inspectFileMeta(bytes)
                                ?: throw BackupException(BackupErrorCode.NOT_NOVA_BACKUP)
                        }
                        withContext(Dispatchers.Main) {
                            infoDialogBytes = bytes
                            infoDialogFileName = entry.name
                            infoDialogSummary = summary
                        }
                        app.getString(R.string.backup_info_loaded) to BackupStatusTone.SUCCESS
                    } else {
                        val summary = BackupManager.inspectWithPassword(bytes, password)
                        withContext(Dispatchers.Main) {
                            pendingRestoreBytes = bytes
                            pendingRestoreSummary = summary
                        }
                        app.getString(R.string.backup_preview_ready) to BackupStatusTone.INFO
                    }
                }
            },
            onDismiss = { downloadFiles = null }
        )
    }

    if (showAllFilesDialog) {
        val localCount = remember { BackupFiles.listBackups(app).size }
        AllFilesPermissionDialog(
            hasLocalMediaStoreBackups = localCount > 0,
            onOpenSettings = {
                showAllFilesDialog = false
                val intent = BackupFiles.createManageAllFilesIntent(app)
                if (BackupFiles.canLaunchIntent(app, intent)) {
                    runCatching { manageAllFilesLauncher.launch(intent) }.onFailure {
                        pendingPermissionAction = null
                        setMessage(app.getString(R.string.backup_all_files_unavailable), BackupStatusTone.ERROR)
                    }
                } else {
                    pendingPermissionAction = null
                    setMessage(app.getString(R.string.backup_all_files_unavailable), BackupStatusTone.ERROR)
                }
            },
            onContinueWithoutPermission = {
                showAllFilesDialog = false
                val action = if (pendingPermissionAction == PendingPermissionAction.LIST_INFO) {
                    PickerAction.INFO
                } else {
                    PickerAction.RESTORE
                }
                pendingPermissionAction = null
                loadDownloadList(action)
            },
            onDismiss = {
                showAllFilesDialog = false
                pendingPermissionAction = null
            }
        )
    }

    val restoreBytes = pendingRestoreBytes
    val restoreSummary = pendingRestoreSummary
    if (restoreBytes != null && restoreSummary != null) {
        SelectiveRestoreDialog(
            summary = restoreSummary,
            onConfirm = { sections ->
                pendingRestoreBytes = null
                pendingRestoreSummary = null
                runTask {
                    // NonCancellable: خروج از صفحه نباید بازیابی را نیمه‌کاره بگذارد.
                    withContext(NonCancellable) {
                        BackupManager.restoreSelective(
                            context = app,
                            data = restoreBytes,
                            password = password,
                            selectedSections = sections,
                            createSafetyBackup = true
                        )
                        Handler(Looper.getMainLooper()).post { restartApp(app) }
                    }
                    app.getString(R.string.backup_restore_restarting) to BackupStatusTone.SUCCESS
                }
            },
            onDismiss = {
                pendingRestoreBytes = null
                pendingRestoreSummary = null
            }
        )
    }

    val infoSummary = infoDialogSummary
    if (infoSummary != null) {
        BackupInfoDialog(
            summary = infoSummary,
            fileName = infoDialogFileName,
            canUnlockWithPassword = true,
            onUnlock = {
                val bytes = infoDialogBytes ?: return@BackupInfoDialog
                if (!requirePassword()) return@BackupInfoDialog
                prepareInfoFromBytes(bytes, infoDialogFileName)
            },
            onDismiss = {
                infoDialogSummary = null
                infoDialogBytes = null
            }
        )
    }

    pendingProjectInfo?.let { info ->
        ProjectRestoreConfirmDialog(
            info = info,
            createSafetyZip = createProjectSafetyZip,
            onToggleSafetyZip = { createProjectSafetyZip = it },
            onConfirm = {
                pendingProjectInfo = null
                runCatching { pickProjectTargetTreeLauncher.launch(null) }.onFailure {
                    pendingProjectRestoreZip = null
                    setMessage(app.getString(R.string.backup_picker_unavailable), BackupStatusTone.ERROR)
                }
            },
            onDismiss = {
                pendingProjectInfo = null
                pendingProjectRestoreZip = null
            }
        )
    }

    // ───────────────────────── رابط اصلی ─────────────────────────

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(BackupBgTop, BackupBgBottom)))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 40.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 760.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = stringResource(R.string.backup_screen_title),
                color = Color.White,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = stringResource(R.string.backup_screen_subtitle),
                color = BackupTextSecondary,
                fontSize = 14.sp
            )

            // کارت رمز عبور و فرمت فایل پشتیبان
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = BackupCard,
                border = BorderStroke(1.dp, BackupCardBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("backup_password_input"),
                        label = { Text(stringResource(R.string.backup_password_label)) },
                        singleLine = true,
                        visualTransformation = if (passwordVisible) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        trailingIcon = {
                            IconButton(
                                onClick = { passwordVisible = !passwordVisible },
                                modifier = Modifier.testTag("backup_password_visibility_toggle")
                            ) {
                                Icon(
                                    imageVector = if (passwordVisible) {
                                        Icons.Filled.VisibilityOff
                                    } else {
                                        Icons.Filled.Visibility
                                    },
                                    contentDescription = stringResource(
                                        if (passwordVisible) R.string.password_hide else R.string.password_show
                                    ),
                                    tint = BackupTextSecondary
                                )
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = BackupCyan,
                            unfocusedBorderColor = BackupCardBorder,
                            focusedLabelColor = BackupCyan,
                            unfocusedLabelColor = BackupTextSecondary,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            cursorColor = BackupCyan
                        )
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.backup_format_label),
                            color = BackupTextSecondary,
                            fontSize = 13.sp
                        )
                        FilterChip(
                            selected = exportAsZip,
                            onClick = { exportAsZip = true },
                            label = { Text(stringResource(R.string.backup_format_zip)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BackupCyan,
                                selectedLabelColor = BackupBgTop,
                                labelColor = Color.White
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("backup_format_zip_chip")
                        )
                        FilterChip(
                            selected = !exportAsZip,
                            onClick = { exportAsZip = false },
                            label = { Text(stringResource(R.string.backup_format_nbk)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BackupCyan,
                                selectedLabelColor = BackupBgTop,
                                labelColor = Color.White
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("backup_format_nbk_chip")
                        )
                    }
                }
            }

            // بخش پشتیبان داده‌های برنامه
            Text(
                text = stringResource(R.string.backup_section_header_app),
                color = BackupCyan,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )

            BackupActionCard(
                title = stringResource(R.string.backup_btn_create_app),
                subtitle = stringResource(R.string.backup_btn_create_app_desc),
                icon = Icons.Filled.CloudUpload,
                enabled = !busy,
                testTag = "backup_create_app_button",
                onClick = {
                    if (!requirePassword()) return@BackupActionCard
                    val launched = runCatching {
                        if (exportAsZip) {
                            createAppZipLauncher.launch(BackupFiles.formatBackupFileName("zip"))
                        } else {
                            createAppNbkLauncher.launch(BackupFiles.formatBackupFileName("nbk"))
                        }
                    }.isSuccess
                    if (!launched) {
                        // انتخابگر فایل موجود نیست: ذخیره در پوشه عمومی Download
                        if (BackupFiles.hasFallbackWritePermission(app)) {
                            performSaveToDownloads()
                        } else {
                            pendingPermissionAction = PendingPermissionAction.SAVE_DOWNLOAD
                            legacyPermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                        }
                    }
                }
            )

            BackupActionCard(
                title = stringResource(R.string.backup_btn_restore_app),
                subtitle = stringResource(R.string.backup_btn_restore_app_desc),
                icon = Icons.Filled.CloudDownload,
                enabled = !busy,
                testTag = "backup_restore_app_button",
                onClick = {
                    if (!requirePassword()) return@BackupActionCard
                    pickerAction = PickerAction.RESTORE
                    val launched = runCatching {
                        openAppBackupLauncher.launch(arrayOf("*/*"))
                    }.isSuccess
                    if (!launched) {
                        requestFallbackList(PickerAction.RESTORE)
                    }
                }
            )

            BackupActionCard(
                title = stringResource(R.string.backup_btn_view_info),
                subtitle = stringResource(R.string.backup_btn_view_info_desc),
                icon = Icons.Filled.Info,
                enabled = !busy,
                testTag = "backup_info_button",
                onClick = {
                    pickerAction = PickerAction.INFO
                    val launched = runCatching {
                        openAppBackupLauncher.launch(arrayOf("*/*"))
                    }.isSuccess
                    if (!launched) {
                        requestFallbackList(PickerAction.INFO)
                    }
                }
            )

            if (hasSafetyBackup) {
                BackupActionCard(
                    title = stringResource(R.string.backup_btn_restore_safety),
                    subtitle = stringResource(R.string.backup_btn_restore_safety_desc),
                    icon = Icons.Filled.Security,
                    enabled = !busy,
                    accentColor = BackupWarning,
                    testTag = "backup_restore_safety_button",
                    onClick = {
                        if (!requirePassword()) return@BackupActionCard
                        val safetyBytes = BackupManager.readSafetyBackup(app)
                        if (safetyBytes == null) {
                            setMessage(app.getString(R.string.backup_err_not_found), BackupStatusTone.ERROR)
                        } else {
                            prepareRestoreFromBytes(safetyBytes)
                        }
                    }
                )
            }

            // بخش پشتیبان کامل پروژه اندروید استودیو
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.backup_section_header_project),
                color = BackupCyan,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = stringResource(R.string.project_source_folder_note),
                color = BackupTextSecondary,
                fontSize = 12.sp
            )

            BackupActionCard(
                title = stringResource(R.string.backup_btn_export_project),
                subtitle = stringResource(R.string.backup_btn_export_project_desc),
                icon = Icons.Filled.FolderZip,
                enabled = !busy,
                testTag = "backup_export_project_button",
                onClick = {
                    runCatching { pickProjectExportTreeLauncher.launch(null) }.onFailure {
                        setMessage(app.getString(R.string.backup_picker_unavailable), BackupStatusTone.ERROR)
                    }
                }
            )

            BackupActionCard(
                title = stringResource(R.string.backup_btn_restore_project),
                subtitle = stringResource(R.string.backup_btn_restore_project_desc),
                icon = Icons.Filled.Restore,
                enabled = !busy,
                testTag = "backup_restore_project_button",
                onClick = {
                    runCatching {
                        openProjectZipLauncher.launch(arrayOf(BackupFiles.MIME_ZIP, "*/*"))
                    }.onFailure {
                        setMessage(app.getString(R.string.backup_picker_unavailable), BackupStatusTone.ERROR)
                    }
                }
            )

            // نمایش وضعیت / پیشرفت / خطا
            if (busy || statusMessage.isNotEmpty()) {
                val borderColor = when (statusTone) {
                    BackupStatusTone.SUCCESS -> BackupSuccess
                    BackupStatusTone.ERROR -> BackupDanger
                    BackupStatusTone.INFO -> BackupCyan
                }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("backup_status_banner"),
                    shape = RoundedCornerShape(12.dp),
                    color = BackupCard,
                    border = BorderStroke(1.dp, borderColor.copy(alpha = 0.7f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (busy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = BackupCyan
                            )
                        }
                        Text(
                            text = statusMessage,
                            color = when (statusTone) {
                                BackupStatusTone.ERROR -> Color(0xFFFCA5A5)
                                BackupStatusTone.SUCCESS -> Color(0xFF86EFAC)
                                BackupStatusTone.INFO -> Color.White
                            },
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BackupActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    enabled: Boolean,
    testTag: String,
    accentColor: Color = BackupCyan,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(12.dp)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .novaFocusSurface(
                interactionSource = interaction,
                shape = shape,
                enabled = enabled,
                unfocusedContainerColor = BackupCard,
                unfocusedBorderColor = BackupCardBorder,
                onClick = onClick
            )
            .testTag(testTag),
        shape = shape,
        color = Color.Transparent
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = accentColor,
                modifier = Modifier.size(26.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    color = BackupTextSecondary,
                    fontSize = 12.sp
                )
            }
        }
    }
}
