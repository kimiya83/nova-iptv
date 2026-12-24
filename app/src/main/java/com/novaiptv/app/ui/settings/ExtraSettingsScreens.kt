package com.novaiptv.app.ui.settings

import com.novaiptv.app.data.RefreshPrefs
import com.novaiptv.app.ui.theme.nova
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novaiptv.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
private fun SimplePage(
    title: String,
    text: String,
    buttonText: String? = null,
    onClick: () -> Unit = {}
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(nova(0xFF07111F))
            .padding(48.dp)
    ) {
        Text(title, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(20.dp))
        Text(text, color = nova(0xFFB0C4D8), fontSize = 18.sp)
        if (buttonText != null) {
            Spacer(Modifier.height(28.dp))
            Button(onClick = onClick, modifier = Modifier.focusRequester(focus)) { Text(buttonText) }
        }
    }
}

@Composable
fun PrivacyScreen(onClearHistory: () -> Unit) {
    var done by remember { mutableStateOf(false) }
    SimplePage(
        title = "حریم خصوصی  Privacy",
        text = if (done) "تاریخچه پاک شد." else "تاریخچهٔ تماشا پاک می‌شود. علاقه‌مندی‌ها می‌مانند.",
        buttonText = "پاک کردن تاریخچه  Clear history",
        onClick = {
            onClearHistory()
            done = true
        }
    )
}

@Composable
fun PerformanceScreen() {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var done by remember { mutableStateOf(false) }
    var hours by remember { mutableStateOf(RefreshPrefs.hours(context)) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(nova(0xFF07111F))
            .padding(48.dp)
    ) {
        Text("عملکرد و سرعت  Performance", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(20.dp))
        Text(
            "لیست کانال‌ها بعد از این مدت، در پس‌زمینه دوباره دانلود می‌شود.",
            color = Color(0xFFB0C4D8),
            fontSize = 18.sp
        )
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = { hours = RefreshPrefs.next(context) },
            modifier = Modifier.focusRequester(focus)
        ) { Text("آپدیت لیست: هر " + RefreshPrefs.label(hours)) }
        Spacer(Modifier.height(32.dp))
        Text(
            if (done) "حافظهٔ موقت پاک شد." else "لوگوها و راهنمای برنامه‌ها دوباره دانلود می‌شوند.",
            color = Color(0xFFB0C4D8),
            fontSize = 18.sp
        )
        Spacer(Modifier.height(12.dp))
        Button(onClick = {
            scope.launch {
                withContext(Dispatchers.IO) {
                    context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
                }
                done = true
            }
        }) { Text("پاک کردن کش  Clear cache") }
    }
}

@Composable
fun AboutScreen() {
    SimplePage(
        title = "درباره NovaIptv  About",
        text = "نسخه: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"
    )
}
