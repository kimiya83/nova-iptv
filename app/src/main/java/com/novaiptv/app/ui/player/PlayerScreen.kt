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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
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

/** یک کانال قابل پخش؛ [sources] کیفیت‌ها/آدرس‌های جایگزین همان کانال هستند. */
data class PlayerChannel(
    val number: Int,
    val title: String,
    val sources: List<PlaySource>
)

private val AUTO_RETRY_DELAYS_MS = longArrayOf(2_000, 4_000, 8_000, 15_000, 30_000)
private const val INFO_VISIBLE_MS = 3_000L
private const val ZAP_DEBOUNCE_MS = 250L

/** سازگار با فراخوانی قبلی (یک کانال). */
@Composable
fun PlayerScreen(
    title: String,
    sources: List<PlaySource>
) {
    PlayerScreen(
        channels = listOf(PlayerChannel(number = 1, title = title, sources = sources)),
        startIndex = 0
    )
}

/**
 * بالا / پایین / CH+ / CH-  = کانال بعدی / قبلی
 * راست  = تعویض کیفیت (اگر چند منبع دارد)
 * چپ    = تعویض حالت دیکود (HW / HW+Texture / SW)
 * OK    = نمایش/مخفی کردن اطلاعات
 * Back  = توسط BackHandler در MainActivity
 *
 * [onChannelChanged] وقتی یک کانال واقعاً شروع به پخش کرد صدا زده می‌شود
 * (برای «آخرین کانال» و «تاریخچه» در مرحلهٔ ۳).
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
    var failedSession by remember { mutableIntStateOf(-1) }
    var reportedChannel by remember { mutableIntStateOf(-1) }
    var showInfo by remember { mutableStateOf(true) }
    var mode by remember { mutableStateOf(VlcEngine.mode(context)) }

    val latestChannels by rememberUpdatedState(channels)
    val latestOnChannelChanged by rememberUpdatedState(onChannelChanged)

    val channel = channels.getOrNull(channelIndex)
    val sources = channel?.sources.orEmpty()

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

    // رویدادهای پلیر (فقط یک بار ثبت می‌شود؛ همه‌چیز از state زنده خوانده می‌شود)
    DisposableEffect(Unit) {
        player.setEventListener(object : MediaPlayer.EventListener {

            private fun onFailure() {
                // برای هر تلاش پخش فقط اولین خطا حساب می‌شود
                if (failedSession == session) return
                failedSession = session

                val list = latestChannels.getOrNull(channelIndex)?.sources.orEmpty()
                if (list.isEmpty()) return

                failedCount += 1
                if (failedCount < list.size) {
                    // اول منبع‌های دیگر همین کانال را امتحان کن
                    sourceIndex = (sourceIndex + 1) % list.size
                } else {
                    val url = list.getOrNull(sourceIndex)?.url.orEmpty()
                    val s = session
                    scope.launch {
                        val reason = PlayerDiagnostics.classify(context, url)
                        // اگر در این فاصله پخش تازه‌ای شروع شده، نتیجهٔ قدیمی را دور بینداز
                        if (s == session && failedSession == s) error = reason
                    }
                }
            }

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
                            latestOnChannelChanged(channelIndex)
                        }
                    }
                    // در پخش زنده، پایان جریان یعنی قطع شدن اتصال.
                    // (برای فیلم‌ها در مرحلهٔ ۵ این مورد جدا می‌شود)
                    MediaPlayer.Event.EncounteredError,
                    MediaPlayer.Event.EndReached -> onFailure()
                    else -> Unit
                }
            }
        })
        onDispose {
            player.setEventListener(null)
            VlcEngine.stop()
        }
    }

    // اتصال تصویر؛ با عوض شدن حالت، دوباره ساخته می‌شود
    DisposableEffect(layout) {
        player.attachViews(layout, null, false, mode.textureView)
        onDispose { player.detachViews() }
    }

    // پخش منبع فعلی. با کلیدهای پشت‌سرهم، تأخیر کوتاه باعث می‌شود فقط آخرین کانال پخش شود.
    LaunchedEffect(channelIndex, sourceIndex, mode, playToken) {
        val url = latestChannels.getOrNull(channelIndex)
            ?.sources?.getOrNull(sourceIndex)?.url
            ?: return@LaunchedEffect
        delay(ZAP_DEBOUNCE_MS)
        session += 1
        VlcEngine.play(context, url)
    }

    // نمایش کوتاه نام و شمارهٔ کانال
    LaunchedEffect(channelIndex, sourceIndex, mode) {
        showInfo = true
        delay(INFO_VISIBLE_MS)
        showInfo = false
    }

    // تلاش خودکار با فاصلهٔ افزایشی (خطای 4xx دائمی است و خودکار تکرار نمی‌شود)
    LaunchedEffect(error) {
        val e = error ?: return@LaunchedEffect
        val permanent = e is PlayError.Http && e.code in 400..499 &&
            e.code != 408 && e.code != 429
        if (permanent) return@LaunchedEffect
        if (autoAttempt >= AUTO_RETRY_DELAYS_MS.size) return@LaunchedEffect
        delay(AUTO_RETRY_DELAYS_MS[autoAttempt])
        autoAttempt += 1
        retryNow()
    }

    // ادامهٔ پخش بعد از قطع و وصل شبکه
    DisposableEffect(Unit) {
        val cm = context.applicationContext
            .getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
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
        runCatching { cm?.registerDefaultNetworkCallback(callback) }
        onDispose {
            main.removeCallbacksAndMessages(null)
            runCatching { cm?.unregisterNetworkCallback(callback) }
        }
    }

    // برگشت از پس‌زمینه
    DisposableEffect(lifecycleOwner) {
        var wasStopped = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    wasStopped = true
                    VlcEngine.stop()
                }
                Lifecycle.Event.ON_START -> {
                    if (wasStopped) {
                        wasStopped = false
                        playToken += 1
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // فوکوس: روی «تلاش دوباره» وقتی خطا هست، وگرنه روی صفحه (برای کلیدهای ریموت)
    LaunchedEffect(error != null) {
        delay(50)
        runCatching {
            if (error != null) retryFocus.requestFocus() else mainFocus.requestFocus()
        }
    }

    // کنترل‌ها همیشه چپ‌به‌راست، حتی وقتی زبان برنامه فارسی است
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
                            Key.DirectionUp, Key.ChannelUp, Key.PageUp -> {
                                changeChannel(+1)
                                true
                            }
                            Key.DirectionDown, Key.ChannelDown, Key.PageDown -> {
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
                val details = listOfNotNull(
                    sources.getOrNull(sourceIndex)?.label?.takeIf { it.isNotEmpty() },
                    if (sources.size > 1) "${sourceIndex + 1}/${sources.size}" else null,
                    mode.label
                ).joinToString("  •  ")

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(32.dp)
                        .background(Color.Black.copy(alpha = 0.6f))
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = channel.number.toString(),
                        color = Color(0xFFFFC107),
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text(
                            text = channel.title,
                            color = Color.White,
                            fontSize = 24.sp,
                            style = TextStyle(textDirection = TextDirection.Content)
                        )
                        if (details.isNotEmpty()) {
                            Text(
                                text = details,
                                color = Color(0xFFBDBDBD),
                                fontSize = 16.sp
                            )
                        }
                    }
                }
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
                        text = currentError.message(),
                        color = Color.White,
                        fontSize = 20.sp,
                        textAlign = TextAlign.Center,
                        style = TextStyle(textDirection = TextDirection.Content)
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
private fun PlayError.message(): String = when (this) {
    PlayError.NoNetwork -> stringResource(R.string.error_no_internet_dns)
    PlayError.Timeout -> stringResource(R.string.error_timeout)
    is PlayError.Http -> stringResource(R.string.error_http_code, code)
    PlayError.Unplayable -> stringResource(R.string.player_error_unplayable)
}
