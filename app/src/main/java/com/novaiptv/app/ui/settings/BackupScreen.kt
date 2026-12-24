package com.novaiptv.app.ui.settings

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

@Composable
fun BackupScreen() {
    val context = LocalContext.current
    val app = context.applicationContext
    val scope = rememberCoroutineScope()
    var password by rememberSaveable { mutableStateOf("") }
    var message by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    fun task(block: suspend () -> String) {
        if (busy) return
        busy = true
        message = "لطفاً صبر کنید…"
        scope.launch {
            message = try {
                withContext(Dispatchers.IO) { block() }
            } catch (e: Exception) {
                "خطا: ${e.message}"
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
        return "بازیابی شد. برنامه دوباره راه‌اندازی می‌شود…"
    }

    val createDocument = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri: Uri? ->
        if (uri != null) task {
            val bytes = BackupManager.create(app, password)
            app.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                ?: error("نوشتن فایل ممکن نشد")
            "پشتیبان ذخیره شد."
        }
    }
    val openDocument = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) task {
            val bytes = app.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: error("خواندن فایل ممکن نشد")
            restore(bytes)
        }
    }

    fun fileName() = "nova-backup-" +
        SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date()) + ".nbk"

    fun passwordOk(): Boolean {
        if (password.length >= 6) return true
        message = "رمز باید حداقل ۶ حرف باشد."
        return false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(nova(0xFF07111F))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 48.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("پشتیبان‌گیری  Backup", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text(
            "فایل با رمز شما قفل می‌شود. رمز را نگه دارید؛ بدون آن بازیابی ممکن نیست.",
            color = Color.LightGray, fontSize = 15.sp
        )
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("رمز پشتیبان") },
            singleLine = true
        )
        Button(onClick = {
            if (passwordOk()) {
                // اگر تلویزیون انتخابگر فایل نداشته باشد، در Download ذخیره می‌شود
                runCatching { createDocument.launch(fileName()) }.onFailure {
                    task {
                        val bytes = BackupManager.create(app, password)
                        "ذخیره شد: " + BackupFiles.saveToDownloads(app, fileName(), bytes)
                    }
                }
            }
        }) { Text("گرفتن پشتیبان") }
        Button(onClick = {
            if (passwordOk()) {
                runCatching { openDocument.launch(arrayOf("*/*")) }.onFailure {
                    task {
                        val bytes = BackupFiles.readLatest(app) ?: error("پشتیبانی در Download پیدا نشد")
                        restore(bytes)
                    }
                }
            }
        }) { Text("بازیابی از فایل (جایگزین داده‌های فعلی)") }
        if (message.isNotEmpty()) Text(message, color = Color.White, fontSize = 17.sp)
    }
}
