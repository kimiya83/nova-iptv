package com.novaiptv.app.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.novaiptv.app.player.DecodeMode
import com.novaiptv.app.player.PlaySource
import com.novaiptv.app.player.VlcEngine
import kotlinx.coroutines.delay
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.util.VLCVideoLayout

/**
 * بالا/پایین = تعویض کیفیت
 * چپ = تعویض حالت دیکود (HW / HW+Texture / SW) برای رفع خط روی تصویر
 * OK = نمایش/مخفی کردن اطلاعات
 * Back = توسط BackHandler در MainActivity
 */
@Composable
fun PlayerScreen(
    title: String,
    sources: List<PlaySource>
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val focus = remember { FocusRequester() }

    var index by remember { mutableIntStateOf(0) }
    var buffering by remember { mutableIntStateOf(100) }
    var allFailed by remember { mutableStateOf(false) }
    var failedCount by remember { mutableIntStateOf(0) }
    var showInfo by remember { mutableStateOf(true) }
    var mode by remember { mutableStateOf(VlcEngine.mode(context)) }

    val layout = remember(mode) {
        VLCVideoLayout(context).apply { keepScreenOn = true }
    }
    val player = remember { VlcEngine.player(context) }

    fun changeSource(step: Int) {
        if (sources.isEmpty()) return
        index = (index + step + sources.size) % sources.size
        allFailed = false
        failedCount = 0
    }

    fun nextMode() {
        val all = DecodeMode.values()
        val m = all[(mode.ordinal + 1) % all.size]
        VlcEngine.setMode(context, m)
        mode = m
    }

    // رویدادهای پلیر (فقط یک بار)
    DisposableEffect(Unit) {
        player.setEventListener(object : MediaPlayer.EventListener {
            override fun onEvent(event: MediaPlayer.Event) {
                when (event.type) {
                    MediaPlayer.Event.Buffering -> {
                        buffering = event.buffering.toInt()
                    }
                    MediaPlayer.Event.Playing -> {
                        failedCount = 0
                        allFailed = false
                    }
                    MediaPlayer.Event.EncounteredError -> {
                        failedCount += 1
                        if (failedCount >= sources.size) {
                            allFailed = true
                        } else {
                            index = (index + 1) % sources.size
                        }
                    }
                    else -> Unit
                }
            }
        })
        onDispose {
            player.setEventListener(null)
            VlcEngine.stop()
        }
    }

    // اتصال تصویر؛ با عوض شدن حالت، دوباره ساخته می‌شه
    DisposableEffect(layout) {
        player.attachViews(layout, null, false, mode.textureView)
        onDispose { player.detachViews() }
    }

    // پخش منبع فعلی (و پخش دوباره وقتی حالت دیکود عوض شد)
    LaunchedEffect(index, mode) {
        if (sources.isNotEmpty()) {
            showInfo = true
            VlcEngine.play(context, sources[index].url)
            delay(3000)
            showInfo = false
        }
    }

    DisposableEffect(lifecycleOwner) {
        var wasStopped = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    wasStopped = true
                    VlcEngine.stop()
                }
                Lifecycle.Event.ON_START -> {
                    if (wasStopped && sources.isNotEmpty()) {
                        wasStopped = false
                        VlcEngine.play(context, sources[index].url)
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        runCatching { focus.requestFocus() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) {
                    false
                } else {
                    when (e.key) {
                        Key.DirectionUp -> {
                            changeSource(+1)
                            true
                        }
                        Key.DirectionDown -> {
                            changeSource(-1)
                            true
                        }
                        Key.DirectionLeft -> {
                            nextMode()
                            true
                        }
                        Key.DirectionCenter, Key.Enter -> {
                            showInfo = !showInfo
                            true
                        }
                        else -> false
                    }
                }
            }
            .focusRequester(focus)
            .focusable()
    ) {
        key(layout) {
            AndroidView(factory = { layout }, modifier = Modifier.fillMaxSize())
        }

        if (showInfo && sources.isNotEmpty()) {
            val label = sources[index].label
            val infoText = listOfNotNull(
                title,
                if (label.isEmpty()) null else label,
                mode.label
            ).joinToString("  •  ")
            Text(
                text = infoText,
                color = Color.White,
                fontSize = 20.sp,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(32.dp)
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
        if (buffering < 100 && !allFailed) {
            Text(
                text = "$buffering%",
                color = Color.White,
                fontSize = 22.sp,
                modifier = Modifier.align(Alignment.Center)
            )
        }
        if (allFailed) {
            Text(
                text = "پخش نشد. با بالا/پایین کیفیت دیگه رو امتحان کن",
                color = Color.White,
                fontSize = 20.sp,
                modifier = Modifier.align(Alignment.Center)
            )
        }
    }
}
