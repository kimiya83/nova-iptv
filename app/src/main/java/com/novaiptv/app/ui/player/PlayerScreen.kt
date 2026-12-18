package com.novaiptv.app.ui.player

import android.util.Log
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
import com.novaiptv.app.player.PlaySource
import com.novaiptv.app.player.VlcEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.util.VLCVideoLayout

private const val TAG = "NOVA_VLC"

/** لینک را مستقل از VLC تست می‌کند تا علت خطا روی صفحه نمایش داده شود. */
private suspend fun probe(url: String): String = withContext(Dispatchers.IO) {
    try {
        val client = OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .build()
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "VLC/3.0.20 LibVLC/3.0.20")
            .build()
        client.newCall(request).execute().use { r ->
            val head = r.peekBody(64).string().trim().take(12)
            val type = r.header("Content-Type") ?: "?"
            if (r.isSuccessful) "OK (HTTP ${r.code}) type=$type start=$head"
            else "HTTP ${r.code} ${r.message}"
        }
    } catch (e: UnknownHostException) {
        "DNS failed: no internet or domain blocked"
    } catch (e: SocketTimeoutException) {
        "Timeout: server not responding"
    } catch (e: SSLException) {
        "SSL error: ${e.message}"
    } catch (e: Exception) {
        "${e.javaClass.simpleName}: ${e.message}"
    }
}

/**
 * بالا/پایین ریموت = تعویض کیفیت
 * OK = نمایش/مخفی کردن اطلاعات
 * Back = توسط BackHandler در MainActivity مدیریت می‌شود
 *
 * ترتیب تلاش بعد از خطا: همان منبع با دیکود سخت‌افزاری ← همان منبع با دیکود نرم‌افزاری ← منبع بعدی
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
    var useHw by remember { mutableStateOf(true) }
    var retryKey by remember { mutableIntStateOf(0) }
    var diag by remember { mutableStateOf("") }

    val layout = remember {
        VLCVideoLayout(context).apply { keepScreenOn = true }
    }
    val player = remember { VlcEngine.player(context) }

    fun changeSource(step: Int) {
        if (sources.isEmpty()) return
        index = (index + step + sources.size) % sources.size
        allFailed = false
        failedCount = 0
        useHw = true
        retryKey++ // حتی با یک منبع هم دوباره تلاش می‌کند
    }

    DisposableEffect(Unit) {
        player.attachViews(layout, null, false, false)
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
                        Log.e(
                            TAG,
                            "error idx=$index hw=$useHw url=${sources.getOrNull(index)?.url}"
                        )
                        if (useHw) {
                            // اول همین منبع را با دیکود نرم‌افزاری امتحان کن
                            useHw = false
                        } else {
                            useHw = true
                            failedCount += 1
                            if (failedCount >= sources.size) {
                                allFailed = true
                            } else {
                                index = (index + 1) % sources.size
                            }
                        }
                    }
                    else -> Unit
                }
            }
        })
        onDispose {
            player.setEventListener(null)
            player.detachViews()
            VlcEngine.stop()
        }
    }

    LaunchedEffect(index, useHw, retryKey) {
        if (sources.isNotEmpty()) {
            showInfo = true
            VlcEngine.play(context, sources[index].url, useHw)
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
                        VlcEngine.play(context, sources[index].url, useHw)
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(allFailed) {
        if (allFailed) {
            diag = "Checking links..."
            diag = sources.map { "${it.label}: ${probe(it.url)}" }.joinToString("\n")
        } else {
            diag = ""
        }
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
        AndroidView(factory = { layout }, modifier = Modifier.fillMaxSize())

        if (showInfo && sources.isNotEmpty()) {
            Text(
                text = "$title  •  ${sources[index].label}",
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
        if (allFailed && diag.isNotEmpty()) {
            Text(
                text = diag,
                color = Color(0xFFFFD54F),
                fontSize = 14.sp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(32.dp)
                    .background(Color.Black.copy(alpha = 0.6f))
                    .padding(12.dp)
            )
        }
    }
}
