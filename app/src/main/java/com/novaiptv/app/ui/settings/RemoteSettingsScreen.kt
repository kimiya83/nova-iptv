package com.novaiptv.app.ui.settings

import com.novaiptv.app.ui.theme.nova
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novaiptv.app.player.RemotePrefs

@Composable
fun RemoteSettingsScreen() {
    val context = LocalContext.current
    var longMs by remember { mutableStateOf(RemotePrefs.longPressMs(context)) }
    var sideBack by remember { mutableStateOf(RemotePrefs.sideKeyBack(context)) }
    var reverse by remember { mutableStateOf(RemotePrefs.reverseZap(context)) }
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(nova(0xFF0D1B2A))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 48.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("کنترل تلویزیون  Remote & Controls", color = Color.White, fontSize = 28.sp)
        OptionRow(
            title = "مدت نگه‌داشتن OK",
            subtitle = "برای باز شدن منوی ویرایش",
            value = "${longMs / 1000.0} ثانیه",
            onChange = { delta ->
                val list = RemotePrefs.longPressOptions
                longMs = list[(list.indexOf(longMs).coerceAtLeast(0) + delta + list.size) % list.size]
                RemotePrefs.setLongPressMs(context, longMs)
            },
            modifier = Modifier.focusRequester(first),
        )
        OptionRow(
            title = "برگشت با دکمه‌ی جهت",
            subtitle = "فارسی: دکمه‌ی راست، انگلیسی: دکمه‌ی چپ (Back همیشه کار می‌کند)",
            value = if (sideBack) "روشن" else "خاموش",
            onChange = {
                sideBack = !sideBack
                RemotePrefs.setSideKeyBack(context, sideBack)
            },
        )
        OptionRow(
            title = "عوض کردن کانال با بالا و پایین",
            subtitle = "در پخش تمام‌صفحه",
            value = if (reverse) "برعکس" else "معمولی",
            onChange = {
                reverse = !reverse
                RemotePrefs.setReverseZap(context, reverse)
            },
        )
        Text(
            "OK / Menu / Info / Play: نوار پخش\nNext / Previous: کانال بعدی و قبلی\nنگه‌داشتن OK: ویرایش دسته یا مورد علاقه",
            color = nova(0xFFB0C4D8), fontSize = 16.sp,
        )
    }
}
