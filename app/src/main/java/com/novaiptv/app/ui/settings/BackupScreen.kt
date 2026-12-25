package com.novaiptv.app.ui.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.compose.ui.res.stringResource
import com.novaiptv.app.R
import com.novaiptv.app.data.backup.BackupException
import java.io.File
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novaiptv.app.data.backup.BackupFiles
import com.novaiptv.app.data.backup.BackupManager
import com.novaiptv.app.ui.theme.nova
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun restartApp(context: Context) {
    val pm = context.packageManager
    val intent = pm.getLeanbackLaunchIntentForPackage(context.packageName)
        ?: pm.getLaunchIntentForPackage(context.packageName)
    intent?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    if (intent != null) context.startActivity(intent)
    android.os.Process.killProcess(android.os.Process.myPid())
}

/** بعضی تلویزیون‌ها به‌جای انتخابگر فایل فقط یک صفحهٔ خالی (stub) دارند. */
private fun hasPicker(context: Context, action: String): Boolean {
    val intent = Intent(action).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
    val target = intent.resolveActivity(context.packageManager) ?: return false
    return !target.packageName.contains("frameworkpackagestubs")
}

private fun missingPermissions(context: Context, forRead: Boolean): Array<String> {
    val needed = mutableListOf<String>()
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
        needed += Manifest.permission.WRITE_EXTERNAL_STORAGE
    }
    if (forRead && Build.VERSION.SDK_INT <= Build.VERSION_CODES.Q) {
        needed += Manifest.permission.READ_EXTERNAL_STORAGE
    }
    return needed.filter {
        context.checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED
    }.toTypedArray()
}

private fun openAllFilesSettings(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
    val intents = listOf(
        Intent(
            Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
            Uri.parse("package:" + context.packageName)
        ),
        Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
    )
    return intents.any { intent ->
        runCatching { context.startActivity(intent) }.isSuccess
    }
}

@Composable
fun BackupScreen() {
    val context = LocalContext.current
    val app = context.applicationContext
    val scope = rememberCoroutineScope()
    var password by rememberSaveable { mutableStateOf("") }
    var message by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var files by remember { mutableStateOf<List<File>>(emptyList()) }
    var askAllFiles by remember { mutableStateOf(false) }
    var pendingRead by rememberSaveable { mutableStateOf(false) }

    fun task(block: suspend () -> String) {
        if (busy) return
        busy = true
        message = context.getString(R.string.backup_wait)
        scope.launch {
            message = try {
                withContext(Dispatchers.IO) { block() }
            } catch (e: BackupException) {
                context.getString(e.messageRes)
            } catch (e: Exception) {
                context.getString(R.string.backup_error_generic, e.message ?: "")
            }
            busy = false
        }
    }

    suspend fun restore(bytes: ByteArray): String {
        // NonCancellable: خروج از صفحه نباید بازیابی را نیمه‌کاره بگذارد.
        withContext(NonCancellable) {
            BackupManager.restore(app, bytes, password)
            // داده‌های داخل حافظه هنوز قدیمی‌اند و می‌توانند روی فایل‌های بازیابی‌شده نوشته شوند،
            // پس برنامه بلافاصله دوباره راه‌اندازی می‌شود.
            Handler(Looper.getMainLooper()).post { restartApp(app) }
        }
        return context.getString(R.string.backup_restored)
    }

    val createDocument = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri: Uri? ->
        if (uri != null) task {
            val bytes = BackupManager.create(app, password)
            app.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                ?: throw BackupException(R.string.backup_error_write_file)
            context.getString(R.string.backup_saved)
        }
    }
    val openDocument = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) task {
            val bytes = app.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: throw BackupException(R.string.backup_error_read_file)
            restore(bytes)
        }
    }

    fun fileName() = "nova-backup-" +
        SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date()) + ".nbk"

    fun passwordOk(): Boolean {
        if (password.length >= 6) return true
        message = context.getString(R.string.backup_password_short)
        return false
    }

    fun saveDirect() = task {
        val bytes = BackupManager.create(app, password)
        context.getString(
            R.string.backup_saved_path,
            BackupFiles.saveToDownloads(app, fileName(), bytes)
        )
    }

    fun showFiles() {
        files = BackupFiles.list(app)
        message = context.getString(
            if (files.isEmpty()) R.string.backup_none_found else R.string.backup_choose
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        when {
            result.isEmpty() || result.values.any { !it } ->
                message = context.getString(R.string.backup_permission_denied)
            pendingRead -> showFiles()
            passwordOk() -> saveDirect()
        }
    }

    fun withPermission(forRead: Boolean) {
        val missing = missingPermissions(context, forRead)
        if (missing.isNotEmpty()) {
            pendingRead = forRead
            runCatching { permissionLauncher.launch(missing) }.onFailure {
                message = context.getString(R.string.backup_permission_denied)
            }
        } else if (!forRead) {
            saveDirect()
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            !Environment.isExternalStorageManager()
        ) {
            askAllFiles = true
            message = context.getString(R.string.backup_all_files_explain)
        } else {
            askAllFiles = false
            showFiles()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(nova(0xFF07111F))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 48.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(stringResource(R.string.backup_title), color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text(
            stringResource(R.string.backup_hint),
            color = Color.LightGray, fontSize = 15.sp
        )
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text(stringResource(R.string.backup_password)) },
            singleLine = true
        )
        Button(onClick = {
            if (!busy && passwordOk()) {
                val opened = hasPicker(context, Intent.ACTION_CREATE_DOCUMENT) &&
                    runCatching { createDocument.launch(fileName()) }.isSuccess
                if (!opened) withPermission(forRead = false)
            }
        }) { Text(stringResource(R.string.backup_create)) }
        Button(onClick = {
            if (!busy && passwordOk()) {
                val opened = hasPicker(context, Intent.ACTION_OPEN_DOCUMENT) &&
                    runCatching { openDocument.launch(arrayOf("*/*")) }.isSuccess
                if (!opened) withPermission(forRead = true)
            }
        }) { Text(stringResource(R.string.backup_restore)) }
        if (message.isNotEmpty()) Text(message, color = Color.White, fontSize = 17.sp)
        if (askAllFiles) {
            Button(onClick = {
                askAllFiles = false
                message = context.getString(
                    if (openAllFilesSettings(context)) R.string.backup_after_permission
                    else R.string.backup_no_settings
                )
            }) { Text(stringResource(R.string.backup_open_settings)) }
        }
        files.forEach { file ->
            Button(onClick = {
                if (passwordOk()) task { restore(file.readBytes()) }
            }) {
                val date = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
                    .format(Date(file.lastModified()))
                Text("$date  •  ${file.name}")
            }
        }
    }
}
