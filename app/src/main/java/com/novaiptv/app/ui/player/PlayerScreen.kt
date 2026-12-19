package com.novaiptv.app.ui.player

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.novaiptv.app.R
import com.novaiptv.app.player.DecodeMode
import com.novaiptv.app.player.PlayError
import com.novaiptv.app.player.PlayerDiagnostics
import com.novaiptv.app.player.PlaySource
import com.novaiptv.app.player.VlcEngine
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.util.VLCVideoLayout

/** یک کانال قابل پخش؛ sources کیفیت‌ها/آدرس‌های جایگزین همان کانال است. */
data class PlayerChannel(
    val number: Int,
    val title: String,
    val sources: List<PlaySource>
)

private val AUTO_RETRY_DELAYS_MS = longArrayOf(2000L, 4000L, 8000L, 15000L, 30000L)

/** سازگار با فراخوانی قبلی (یک کانال). */
@Composable
fun PlayerScreen(
    title: String,
    sources: List<PlaySource>
) {
    PlayerScreen(
        channels = listOf(PlayerChannel(1, title, sources)),
        startIndex = 0
    )
}

/**
 * بالا / پایین / CH+ / CH-  = کانال بعدی / قبلی
 * راست = تعویض کیفیت،  چپ = حالت دیکود،  OK = نمایش/مخفی اطلاعات
 */
@Composable
fun PlayerScreen(
    channels: List<PlayerChannel>,
    startIndex: Int = 0,
    onChannelChanged: (Int) -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val mainFocus = remember { FocusRequester() }
    val retryFocus = remember { FocusRequester() }

    var channelIndex by remember {
        mutableIntStateOf(startIndex.coerceIn(0, maxOf(channels.size - 1, 0)))
    }
    var sourceIndex by remember { mutableIntStateOf(0) }
    var buffering by remember { mutableIntStateOf(100) }
    var failedCount by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<PlayError?>(null) }
    var autoAttempt by remember { mutableIntStateOf(0) }
    var playToken by remember { mutableIntStateOf(0) }
    var session by remember { mutableIntStateOf(0) }
    var failureHandled by remember { mutableStateOf(false) }
    var reportedChannel by remember { mutableIntStateOf(-1) }
    var showInfo by remember { mutableStateOf(true) }
    var mode by remember { mutableStateOf(VlcEngine.mode(context)) }

    val latestChannels by rememberUpdatedState(channels)
    val latestCallback by rememberUpdatedState(onChannelChanged)

    val channel = channels.getOrNull(channelIndex)
    val sources = channel?.sources ?: emptyList()

    val layout = remember(mode) {
        VLCVideoLayout(context).apply { keepScreenOn = true }
    }
    val player = remember { VlcEngine.player(context) }

    fun retryNow() {
        error = null
        failedCount = 0
        playToken += 1
    }

    fun changeChannel(step: Int) {
        if (channels.size < 2) return
        channelIndex = (channelIndex + step + channels.size) % channels.size
        sourceIndex = 0
        failedCount = 0
        autoAttempt = 0
        error = null
    }

    fun changeSource(step: Int) {
        if (sources.size < 2) return
        sourceIndex = (sourceIndex + step + sources.size) % sources.size
        failedCount = 0
        error = null
    }

    fun nextMode() {
        val all = DecodeMode.values()
        val m = all[(mode.ordinal + 1) % all.size]
        VlcEngine.setMode(context, m)
        mode = m
    }

    fun handleFailure() {
        if (failureHandled) return
        failureHandled = true
        val list = latestChannels.getOrNull(channelIndex)?.sources ?: emptyList()
        if (list.isEmpty()) return
        failedCount += 1
        if (failedCount < list.size) {
            sourceIndex = (sourceIndex + 1) % list.size
        } else {
            val url = list.getOrNull(sourceIndex)?.url ?: ""
            val stamp = session
            scope.launch {
                val reason = PlayerDiagnostics.classify(context, url)
                if (stamp == session) error = reason
            }
        }
    }

    // رویدادهای پلیر
    DisposableEffect(Unit) {
        player.setEventListener(object : MediaPlayer.EventListener {
            override fun onEvent(event: MediaPlayer.Event) {
                when (event.type) {
                    MediaPlayer.Event.Buffering -> {
                        buffering = event.buffering.toInt()
                    }
                    MediaPlayer.Event.Playing -> {
                        failedCount = 0
                        autoAttempt = 0
                        error = null
                        buffering = 100
                        if (reportedChannel != channelIndex) {
                            reportedChannel = channelIndex
                            latestCallback(channelIndex)
                        }
                    }
                    MediaPlayer.Event.EncounteredError -> handleFailure()
                    MediaPlayer.Event.EndReached -> handleFailure()
                    else -> Unit
                }
            }
        })
        onDispose {
            player.setEventListener(null)
            VlcEngine.stop()
        }
    }

    // اتصال تصویر
    DisposableEffect(layout) {
        player.attachViews(layout, null, false, mode.textureView)
        onDispose { player.detachViews() }
    }

    // پخش (تأخیر کوتاه برای زدن پشت‌سرهم کلیدها)
    LaunchedEffect(channelIndex, sourceIndex, mode, playToken) {
        val url = latestChannels.getOrNull(channelIndex)
            ?.sources?.getOrNull(sourceIndex)?.url
        if (url != null) {
            delay(250)
            session += 1
            failureHandled = false
            VlcEngine.play(context, url)
        }
    }

    // نمایش کوتاه اطلاعات کانال
    LaunchedEffect(channelIndex, sourceIndex, mode) {
        showInfo = true
        delay(3000)
        showInfo = false
    }

    // تلاش خودکار با فاصلهٔ افزایشی
    LaunchedEffect(error) {
        val e = error
        if (e != null && autoAttempt < AUTO_RETRY_DELAYS_MS.size) {
            val permanent = e is PlayError.Http && e.code in 400..499 &&
                e.code != 408 && e.code != 429
            if (!permanent) {
                delay(AUTO_RETRY_DELAYS_MS[autoAttempt])
                autoAttempt += 1
                retryNow()
            }
        }
    }

    // ادامه بعد از قطع و وصل شبکه
    DisposableEffect(Unit) {
        val cm = try {
            context.applicationContext
                .getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        } catch (e: Exception) {
            null
        }
        val main = Handler(Looper.getMainLooper())
        var wasOffline = !PlayerDiagnostics.isOnline(context)
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onLost(network: Network) {
                main.post { wasOffline = true }
            }

            override fun onAvailable(network: Network) {
                main.post {
                    if (wasOffline) {
                        wasOffline = false
                        autoAttempt = 0
                        retryNow()
                    }
                }
            }
        }
        try {
            cm?.registerDefaultNetworkCallback(callback)
        } catch (e: Exception) {
            // بدون پشتیبانی شبکه، فقط تلاش خودکار کار می‌کند
        }
        onDispose {
            main.removeCallbacksAndMessages(null)
            try {
                cm?.unregisterNetworkCallback(callback)
            } catch (e: Exception) {
            }
        }
    }

    // برگشت از پس‌زمینه
    DisposableEffect(lifecycleOwner) {
        var wasStopped = false
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                wasStopped = true
                VlcEngine.stop()
            } else if (event == Lifecycle.Event.ON_START && wasStopped) {
                wasStopped = false
                playToken += 1
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // فوکوس: روی «تلاش مجدد» هنگام خطا، وگرنه روی صفحه
    LaunchedEffect(error != null) {
        delay(50)
        try {
            if (error != null) retryFocus.requestFocus() else mainFocus.requestFocus()
        } catch (e: Exception) {
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .onKeyEvent { e ->
                    if (e.type != KeyEventType.KeyDown) {
                        false
                    } else {
                        when (e.key) {
                            Key.DirectionUp, Key.ChannelUp -> {
                                changeChannel(+1)
                                true
                            }
                            Key.DirectionDown, Key.ChannelDown -> {
                                changeChannel(-1)
                                true
                            }
                            Key.DirectionRight -> {
                                changeSource(+1)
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
                .focusRequester(mainFocus)
                .focusable()
        ) {
            key(layout) {
                AndroidView(factory = { layout }, modifier = Modifier.fillMaxSize())
            }

            if (showInfo && channel != null) {
                val label = sources.getOrNull(sourceIndex)?.label ?: ""
                val parts = ArrayList<String>()
                parts.add(channel.number.toString() + "  " + channel.title)
                if (label.isNotEmpty()) parts.add(label)
                if (sources.size > 1) parts.add("${sourceIndex + 1}/${sources.size}")
                parts.add(mode.label)
                Text(
                    text = parts.joinToString("  •  "),
                    color = Color.White,
                    fontSize = 20.sp,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(32.dp)
                        .background(Color.Black.copy(alpha = 0.6f))
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }

            if (buffering < 100 && error == null) {
                Text(
                    text = "$buffering%",
                    color = Color.White,
                    fontSize = 22.sp,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            val currentError = error
            if (currentError != null) {
                var retryFocused by remember { mutableStateOf(false) }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(48.dp)
                        .background(Color.Black.copy(alpha = 0.7f))
                        .padding(32.dp)
                ) {
                    Text(
                        text = errorMessage(currentError),
                        color = Color.White,
                        fontSize = 20.sp,
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = {
                            autoAttempt = 0
                            retryNow()
                        },
                        modifier = Modifier
                            .focusRequester(retryFocus)
                            .onFocusChanged { retryFocused = it.isFocused }
                            .border(
                                width = if (retryFocused) 3.dp else 0.dp,
                                color = Color.White
                            )
                    ) {
                        Text(stringResource(R.string.action_retry))
                    }
                }
            }
        }
    }
}

@Composable
private fun errorMessage(error: PlayError): String {
    return when (error) {
        is PlayError.Http -> stringResource(R.string.error_http_code, error.code)
        is PlayError.NoNetwork -> stringResource(R.string.error_no_internet_dns)
        is PlayError.Timeout -> stringResource(R.string.error_timeout)
        is PlayError.Unplayable -> stringResource(R.string.player_error_unplayable)
    }
}
