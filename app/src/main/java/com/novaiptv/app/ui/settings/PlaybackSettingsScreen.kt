package com.novaiptv.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novaiptv.app.player.BufferProfile
import com.novaiptv.app.player.ExoEngine
import com.novaiptv.app.player.PlayerBackend
import com.novaiptv.app.player.PlayerPrefs
import com.novaiptv.app.player.PlayerSettings
import com.novaiptv.app.player.QualityMode
import com.novaiptv.app.player.QualityPrefs
import com.novaiptv.app.player.VlcEngine
import com.novaiptv.app.ui.components.novaFocusSurface

private val Cyan = Color(0xFF00D4F0)
private val BgTop = Color(0xFF050B14)
private val BgBottom = Color(0xFF0D1B2A)
private val CardNormal = Color(0xFF0E2236)
private val CardBorder = Color(0xFF1E3A55)
private val TextSecondary = Color(0xFFB0C4D8)

/**
 * صفحه «پخش و تصویر». هر تغییر همان لحظه ذخیره می‌شود و روی پخش بعدی اعمال می‌شود.
 * Back را SettingsHost مدیریت می‌کند.
 */
@Composable
fun PlaybackSettingsScreen() {
    val context = LocalContext.current

    var backend by remember { mutableStateOf(PlayerPrefs.getBackend(context)) }
    var buffer by remember { mutableStateOf(PlayerSettings.bufferProfile(context)) }
    var retries by remember { mutableStateOf(PlayerSettings.retryCount(context)) }
    var previewMuted by remember { mutableStateOf(PlayerSettings.previewMuted(context)) }
    var qualityMode by remember { mutableStateOf(QualityPrefs.mode(context)) }
    var speedOn by remember { mutableStateOf(PlayerSettings.speedIndicator(context)) }

    val backends = remember { PlayerBackend.values().toList() }
    val buffers = remember { BufferProfile.values().toList() }
    val retryList = remember { PlayerSettings.retryOptions }

    val firstRow = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { firstRow.requestFocus() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(BgTop, BgBottom)))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 64.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Filled.PlayCircle,
                contentDescription = null,
                tint = Cyan,
                modifier = Modifier.size(44.dp),
            )
            Spacer(Modifier.width(14.dp))
            Column {
                Text("پخش و تصویر", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                Text("Playback & Video", color = TextSecondary, fontSize = 16.sp)
            }
        }

        Spacer(Modifier.height(8.dp))

        // 1) Player engine
        OptionRow(
            title = "موتور پخش  Player engine",
            subtitle = if (backend == PlayerBackend.EXO) {
                "با ExoPlayer شروع می‌شود و اگر خطا داد، خودکار به VLC می‌رود"
            } else {
                "فقط با VLC پخش می‌شود و رفتن خودکار به موتور دیگر خاموش است"
            },
            value = backendLabel(backend),
            onChange = { delta ->
                val next = cycle(backends, backend, delta)
                backend = next
                PlayerPrefs.setBackend(context, next)
                next.decode?.let { VlcEngine.setMode(context, it) }
            },
            modifier = Modifier.focusRequester(firstRow),
        )

        // 2) Buffer profile
        OptionRow(
            title = "بافر  Buffer",
            subtitle = when (buffer) {
                BufferProfile.FAST -> "شروع و تعویض کانال سریع‌تر؛ مناسب اینترنت پایدار"
                BufferProfile.BALANCED -> "تعادل بین سرعت شروع و پایداری"
                BufferProfile.STABLE -> "کمتر می‌پرد؛ مناسب اینترنت ناپایدار (پیشنهادی)"
            },
            value = buffer.label,
            onChange = { delta ->
                val next = cycle(buffers, buffer, delta)
                buffer = next
                PlayerSettings.setBufferProfile(context, next)
                // موتورها بافر را موقع ساخته‌شدن می‌خوانند؛ پخش بعدی با مقدار جدید ساخته می‌شود
                ExoEngine.release()
                VlcEngine.release()
            },
        )

        // 3) Retries
        OptionRow(
            title = "تلاش مجدد  Retries",
            subtitle = "هنگام قطع شدن اتصال، قبل از اعلام خطا چند بار دوباره تلاش کند",
            value = "$retries بار",
            onChange = { delta ->
                val next = cycle(retryList, retries, delta)
                retries = next
                PlayerSettings.setRetryCount(context, next)
                ExoEngine.release()
            },
        )

        // 4) Quality mode (auto / manual)
        OptionRow(
            title = "کیفیت پخش  Quality",
            subtitle = "خودکار: با بهترین کیفیت شروع می‌شود و در صورت لگ یک پله پایین می‌آید. دستی: کیفیتی که انتخاب کنی ثابت می‌ماند",
            value = if (qualityMode == QualityMode.AUTO) "خودکار" else "دستی",
            onChange = {
                qualityMode = if (qualityMode == QualityMode.AUTO) QualityMode.MANUAL else QualityMode.AUTO
                QualityPrefs.setMode(context, qualityMode)
            },
        )

        // 5) Preview sound
        OptionRow(
            title = "صدای پیش‌نمایش  Preview sound",
            subtitle = "پیش‌نمایش داخل لیست کانال‌ها بی‌صدا یا با صدا پخش شود",
            value = if (previewMuted) "بی‌صدا" else "با صدا",
            onChange = {
                previewMuted = !previewMuted
                PlayerSettings.setPreviewMuted(context, previewMuted)
            },
        )

        // 6) Speed indicator
        OptionRow(
            title = "سرعت کانال  Speed indicator",
            subtitle = "سرعت دریافت کانال در لیست و پلیر با رنگ سبز (خوب)، زرد (متوسط) و قرمز (ضعیف) نشان داده شود",
            value = if (speedOn) "روشن" else "خاموش",
            onChange = {
                speedOn = !speedOn
                PlayerSettings.setSpeedIndicator(context, speedOn)
            },
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = "◀ ▶ تغییر مقدار   •   OK مقدار بعدی   •   Back بازگشت",
            color = TextSecondary,
            fontSize = 14.sp,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

private fun backendLabel(backend: PlayerBackend): String = when (backend) {
    PlayerBackend.EXO -> "ExoPlayer (پیشنهادی)"
    PlayerBackend.VLC_HW -> "VLC سخت‌افزاری"
    PlayerBackend.VLC_HW_TEXTURE -> "VLC سخت‌افزاری + Texture"
    PlayerBackend.VLC_SW -> "VLC نرم‌افزاری"
}

private fun <T> cycle(list: List<T>, current: T, delta: Int): T {
    val index = list.indexOf(current).let { if (it < 0) 0 else it }
    return list[(index + delta + list.size) % list.size]
}

/**
 * یک ردیف تنظیم: دکمه‌های چپ/راست ریموت مقدار را عوض می‌کنند، OK هم مقدار بعدی را می‌گذارد.
 * در حالت راست‌به‌چپ جهت چپ/راست برعکس می‌شود تا با جهت نمایش هماهنگ باشد.
 */
@Composable
private fun OptionRow(
    title: String,
    subtitle: String,
    value: String,
    onChange: (delta: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    // onKeyEvent باید قبل از novaFocusSurface بیاید تا کلیدهای ردیف فوکوس‌شده را بگیرد.
    Row(
        modifier = modifier
            .fillMaxWidth()
            .onKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) {
                    false
                } else when (event.key) {
                    Key.DirectionRight -> {
                        onChange(if (rtl) -1 else 1)
                        true
                    }
                    Key.DirectionLeft -> {
                        onChange(if (rtl) 1 else -1)
                        true
                    }
                    else -> false
                }
            }
            .novaFocusSurface(
                interactionSource = interactionSource,
                shape = RoundedCornerShape(16.dp),
                unfocusedContainerColor = CardNormal,
                unfocusedBorderColor = CardBorder,
                onClick = { onChange(1) },
            )
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Spacer(Modifier.height(4.dp))
            Text(subtitle, color = TextSecondary, fontSize = 14.sp, maxLines = 2)
        }
        Spacer(Modifier.width(16.dp))
        Text("‹", color = Cyan, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(10.dp))
        Text(value, color = Cyan, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Spacer(Modifier.width(10.dp))
        Text("›", color = Cyan, fontSize = 28.sp, fontWeight = FontWeight.Bold)
    }
}
