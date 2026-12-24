package com.novaiptv.app.ui.settings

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
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novaiptv.app.ui.theme.NovaPalette
import com.novaiptv.app.ui.theme.nova

@Composable
fun AppearanceScreen() {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(nova(0xFF07111F))
            .padding(48.dp)
    ) {
        Text("ظاهر برنامه  Appearance", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(24.dp))
        Button(onClick = { NovaPalette.nextAccent() }, modifier = Modifier.focusRequester(focus)) {
            Text("رنگ: " + NovaPalette.accent.title)
        }
        Spacer(Modifier.height(12.dp))
        Button(onClick = { NovaPalette.toggleBackground() }) {
            Text("پس‌زمینه: " + if (NovaPalette.blackBackground) "مشکی" else "سرمه‌ای")
        }
        Spacer(Modifier.height(12.dp))
        Button(onClick = { NovaPalette.toggleTextSize() }) {
            Text("اندازهٔ متن: " + if (NovaPalette.largeText) "بزرگ" else "معمولی")
        }
    }
}
