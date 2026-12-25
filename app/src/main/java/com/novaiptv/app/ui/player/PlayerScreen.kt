package com.novaiptv.app.ui.player

import com.novaiptv.app.player.RemotePrefs
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.TrafficStats
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.core.os.ConfigurationCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.C
import com.novaiptv.app.R
import com.novaiptv.app.data.epg.ChannelEpgPrefs
import com.novaiptv.app.data.epg.EpgFormat
import com.novaiptv.app.data.epg.EpgProgram
import com.novaiptv.app.data.epg.NowNext
import com.novaiptv.app.localization.LocaleFormatter
import com.novaiptv.app.player.ExoCallbacks
import com.novaiptv.app.player.ExoEngine
import com.novaiptv.app.player.PlayError
import com.novaiptv.app.player.PlaySource
import com.novaiptv.app.player.PlayerBackend
import com.novaiptv.app.player.PlayerDiagnostics
import com.novaiptv.app.player.PlayerPrefs
import com.novaiptv.app.player.PlayerSettings
import com.novaiptv.app.player.MultiQualityMode
import com.novaiptv.app.player.QualityMode
import com.novaiptv.app.player.QualityPrefs
import com.novaiptv.app.player.VlcEngine
import com.novaiptv.app.ui.components.ChoiceOption
import com.novaiptv.app.ui.components.NovaChoiceDialog
import com.novaiptv.app.ui.components.engineLabel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.util.VLCVideoLayout

data class PlayerChannel(
    val number: Int,
    val title: String,
    val sources: List<PlaySource>,
    val engine: PlayerBackend? = null,
    val logo: String = "",
    val group: String = ""
)

private val AUTO_RETRY_DELAYS_MS = longArrayOf(2000L, 4000L, 8000L, 15000L, 30000L)

private enum class PlayerDialog {
    EPG,
    AUDIO,
    SUBTITLES,
    QUALITY,
    ENGINE
}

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

@Composable
fun PlayerScreen(
    channels: List<PlayerChannel>,
    startIndex: Int = 0,
    onChannelChanged: (Int) -> Unit = {},
    epgLine: (Int) -> String = { "" },
    epgNowNext: (Int) -> NowNext? = { null },
    epgPrograms: (Int) -> List<EpgProgram> = { emptyList() },
    epgVersionKey: Any? = null,
    isFavorite: (Int) -> Boolean = { false },
    onToggleFavorite: (Int) -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val mainFocus = remember { FocusRequester() }
    val retryFocus = remember { FocusRequester() }
    val epgActionFocus = remember { FocusRequester() }

    val isPersian = remember(context.resources.configuration) {
        ConfigurationCompat.getLocales(context.resources.configuration).get(0)?.language == "fa"
    }
    val appLayoutDirection = LocalLayoutDirection.current
    val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    val sideKeyBack = remember { RemotePrefs.sideKeyBack(context) }
    val zapStep = remember { if (RemotePrefs.reverseZap(context)) -1 else 1 }
    val backSideKey = if (appLayoutDirection == LayoutDirection.Rtl) Key.DirectionRight else Key.DirectionLeft

    var channelIndex by remember {
        mutableIntStateOf(startIndex.coerceIn(0, maxOf(channels.size - 1, 0)))
    }
    val multiMode = remember { QualityPrefs.multiMode(context) }
    var qualityMode by remember { mutableStateOf(QualityPrefs.mode(context)) }
    val speedOn = remember { PlayerSettings.speedIndicator(context) }
    val stallTimes = remember { mutableListOf<Long>() }
    var sourceIndex by remember {
        mutableIntStateOf(
            initialSourceIndex(
                context,
                channels.getOrNull(startIndex.coerceIn(0, maxOf(channels.size - 1, 0))),
                qualityMode
            )
        )
    }
    var buffering by remember { mutableIntStateOf(100) }
    var percentKnown by remember { mutableStateOf(true) }
    var failedCount by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<PlayError?>(null) }
    var autoAttempt by remember { mutableIntStateOf(0) }
    var playToken by remember { mutableIntStateOf(0) }
    var session by remember { mutableIntStateOf(0) }
    var failureHandled by remember { mutableStateOf(false) }
    var reportedChannel by remember { mutableIntStateOf(-1) }
    var showInfo by remember { mutableStateOf(true) }
    var hudTick by remember { mutableIntStateOf(0) }
    var activeDialog by remember { mutableStateOf<PlayerDialog?>(null) }
    var videoAspect by remember { mutableFloatStateOf(16f / 9f) }
    var resolutionLabel by remember { mutableStateOf("") }
    var bitrateMbps by remember { mutableFloatStateOf(0f) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var isOnline by remember { mutableStateOf(PlayerDiagnostics.isOnline(context)) }
    var isPlayingActive by remember { mutableStateOf(false) }

    var preferredBackend by remember { mutableStateOf(PlayerPrefs.getBackend(context)) }
    var backend by remember { mutableStateOf(channels.getOrNull(channelIndex)?.engine ?: preferredBackend) }
    var fallbackTried by remember { mutableStateOf(false) }

    val latestChannels by rememberUpdatedState(channels)
    val latestCallback by rememberUpdatedState(onChannelChanged)

    val channel = channels.getOrNull(channelIndex)
    val sources = channel?.sources ?: emptyList()
    val isVlc = backend != PlayerBackend.EXO

    val layout = remember(backend) {
        if (backend != PlayerBackend.EXO) {
            VLCVideoLayout(context).apply { keepScreenOn = true }
        } else {
            null
        }
    }

    fun pokeHud() {
        showInfo = true
        hudTick += 1
    }

    fun retryNow() {
        error = null
        failedCount = 0
        playToken += 1
    }

    /** انتخاب دستی کیفیت: حالت دستی روشن می‌شود و انتخاب برای همین کانال یادآوری می‌شود. */
    fun pinQuality(idx: Int) {
        // فقط برای همین بار تماشا: خودکار متوقف می‌شود. در حالت «انتخاب کیفیت» برای دفعهٔ بعد هم یادآوری می‌شود.
        qualityMode = QualityMode.MANUAL
        val ch = channels.getOrNull(channelIndex)
        val src = ch?.sources?.getOrNull(idx)
        if (src != null) {
            if (multiMode == MultiQualityMode.ASK) {
                QualityPrefs.remember(context, qualityKey(ch), src.label)
            }
            Toast.makeText(context, src.label, Toast.LENGTH_SHORT).show()
        }
        stallTimes.clear()
    }

    fun changeChannel(step: Int) {
        if (channels.size < 2) return
        val nextIndex = (channelIndex + step + channels.size) % channels.size
        channelIndex = nextIndex
        if (multiMode == MultiQualityMode.AUTO) qualityMode = QualityMode.AUTO
        sourceIndex = initialSourceIndex(context, channels.getOrNull(nextIndex), qualityMode)
        stallTimes.clear()
        failedCount = 0
        autoAttempt = 0
        error = null
        fallbackTried = false
        isPlayingActive = false
        resolutionLabel = ""
        backend = channels.getOrNull(channelIndex)?.engine ?: preferredBackend
        pokeHud()
    }

    fun changeSource(step: Int) {
        if (sources.size < 2) return
        sourceIndex = (sourceIndex + step + sources.size) % sources.size
        failedCount = 0
        error = null
        resolutionLabel = ""
        isPlayingActive = false
        pinQuality(sourceIndex)
        pokeHud()
    }

    fun selectBackend(selected: PlayerBackend) {
        PlayerPrefs.setBackend(context, selected)
        selected.decode?.let { VlcEngine.setMode(context, it) }
        preferredBackend = selected
        backend = selected
        fallbackTried = false
        failedCount = 0
        error = null
        resolutionLabel = ""
        pokeHud()
    }

    fun handleFailure(engineReason: PlayError?) {
        if (failureHandled) return
        failureHandled = true
        isPlayingActive = false

        val list = latestChannels.getOrNull(channelIndex)?.sources ?: emptyList()
        if (list.isEmpty()) return

        failedCount += 1
        if (failedCount < list.size) {
            sourceIndex = (sourceIndex + 1) % list.size
            return
        }

        if (backend == PlayerBackend.EXO && !fallbackTried &&
            engineReason !is PlayError.NoNetwork
        ) {
            fallbackTried = true
            failedCount = 0
            sourceIndex = 0
            backend = PlayerBackend.fromDecode(VlcEngine.mode(context))
            return
        }

        if (engineReason != null) {
            error = engineReason
            return
        }

        val url = list.getOrNull(sourceIndex)?.url ?: ""
        val stamp = session
        scope.launch {
            val reason = PlayerDiagnostics.classify(context, url)
            if (stamp == session) error = reason
        }
    }

    /** حالت خودکار: اگر در ۴۰ ثانیه سه بار بافر شد، یک پله به کیفیت پایین‌تر می‌رود. */
    fun noteStall() {
        if (qualityMode != QualityMode.AUTO) return
        val list = latestChannels.getOrNull(channelIndex)?.sources ?: return
        if (sourceIndex >= list.size - 1) return
        val now = System.currentTimeMillis()
        stallTimes.add(now)
        stallTimes.removeAll { now - it > 40_000L }
        if (stallTimes.size >= 3) {
            stallTimes.clear()
            sourceIndex += 1
            failedCount = 0
            error = null
            resolutionLabel = ""
            isPlayingActive = false
            val prefix = if (isPersian) "کیفیت خودکار: " else "Auto quality: "
            Toast.makeText(context, prefix + list[sourceIndex].label, Toast.LENGTH_SHORT).show()
            pokeHud()
        }
    }

    fun onStartedPlaying() {
        failedCount = 0
        autoAttempt = 0
        error = null
        buffering = 100
        isPlayingActive = true
        if (backend == PlayerBackend.EXO) {
            runCatching {
                val h = ExoEngine.player(context).videoSize.height
                if (h > 0) resolutionLabel = resolutionLabelFor(h)
            }
        }
        if (reportedChannel != channelIndex) {
            reportedChannel = channelIndex
            latestCallback(channelIndex)
        }
    }

    BackHandler(enabled = activeDialog != null) {
        activeDialog = null
        pokeHud()
    }

    DisposableEffect(isVlc) {
        if (isVlc) {
            val vlc = try {
                VlcEngine.player(context)
            } catch (e: Throwable) {
                null
            }
            if (vlc == null) {
                error = PlayError.Unplayable
            } else {
                vlc.setEventListener(object : MediaPlayer.EventListener {
                    override fun onEvent(event: MediaPlayer.Event) {
                        when (event.type) {
                            MediaPlayer.Event.Buffering -> {
                                percentKnown = true
                                buffering = event.buffering.toInt()
                            }
                            MediaPlayer.Event.Playing -> onStartedPlaying()
                            MediaPlayer.Event.EncounteredError -> handleFailure(null)
                            MediaPlayer.Event.EndReached -> handleFailure(null)
                            else -> Unit
                        }
                    }
                })
            }
            onDispose {
                try {
                    vlc?.setEventListener(null)
                } catch (e: Throwable) {
                }
                VlcEngine.stop()
            }
        } else {
            onDispose { }
        }
    }

    DisposableEffect(layout) {
        val l = layout
        val vlc = if (l != null) {
            try {
                VlcEngine.player(context)
            } catch (e: Throwable) {
                null
            }
        } else {
            null
        }
        if (l != null && vlc != null) {
            try {
                vlc.attachViews(l, null, false, backend.decode?.textureView ?: false)
            } catch (e: Throwable) {
                error = PlayError.Unplayable
            }
        }
        onDispose {
            if (l != null && vlc != null) {
                try {
                    vlc.detachViews()
                } catch (e: Throwable) {
                }
            }
        }
    }

    DisposableEffect(isVlc) {
        if (!isVlc) {
            ExoEngine.setCallbacks(context, object : ExoCallbacks {
                override fun onPlaying() {
                    onStartedPlaying()
                }

                override fun onBuffering(active: Boolean) {
                    percentKnown = false
                    buffering = if (active) 0 else 100
                    if (active && isPlayingActive) noteStall()
                }

                override fun onFailure(reason: PlayError) {
                    handleFailure(reason)
                }

                override fun onVideoAspect(aspect: Float) {
                    if (aspect > 0f) videoAspect = aspect
                    runCatching {
                        val h = ExoEngine.player(context).videoSize.height
                        if (h > 0) resolutionLabel = resolutionLabelFor(h)
                    }
                }
            })
            onDispose {
                ExoEngine.setCallbacks(context, null)
                ExoEngine.stop()
            }
        } else {
            onDispose { }
        }
    }

    DisposableEffect(Unit) {
        onDispose { ExoEngine.release() }
    }

    LaunchedEffect(channelIndex, sourceIndex, backend, playToken) {
        val url = latestChannels.getOrNull(channelIndex)
            ?.sources?.getOrNull(sourceIndex)?.url
        if (url != null) {
            delay(250)
            session += 1
            failureHandled = false
            isPlayingActive = false
            val started = if (backend == PlayerBackend.EXO) {
                VlcEngine.stop()
                ExoEngine.setVolume(1f)
                ExoEngine.play(context, url)
            } else {
                ExoEngine.stop()
                VlcEngine.play(context, url)
            }
            if (!started) handleFailure(null)
        }
    }

    LaunchedEffect(channelIndex, sourceIndex, backend, hudTick, activeDialog) {
        if (activeDialog != null) {
            showInfo = true
            return@LaunchedEffect
        }
        showInfo = true
        delay(5000)
        showInfo = false
    }

    LaunchedEffect(isPlayingActive, channelIndex) {
        val uid = Process.myUid()
        var lastBytes = TrafficStats.getUidRxBytes(uid)
        var lastTime = System.currentTimeMillis()
        while (true) {
            delay(1500)
            nowMs = System.currentTimeMillis()
            val nowBytes = TrafficStats.getUidRxBytes(uid)
            val dtSec = ((nowMs - lastTime).coerceAtLeast(1L)) / 1000f
            if (isPlayingActive && lastBytes >= 0L && nowBytes >= lastBytes) {
                bitrateMbps = ((nowBytes - lastBytes) * 8f) / (dtSec * 1_000_000f)
            } else if (!isPlayingActive) {
                bitrateMbps = 0f
            }
            lastBytes = nowBytes
            lastTime = System.currentTimeMillis()
        }
    }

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

    DisposableEffect(Unit) {
        val cm = try {
            context.applicationContext
                .getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        } catch (e: Exception) {
            null
        }
        val main = Handler(Looper.getMainLooper())
        var wasOffline = !PlayerDiagnostics.isOnline(context)
        isOnline = !wasOffline
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onLost(network: Network) {
                main.post {
                    wasOffline = true
                    isOnline = false
                }
            }

            override fun onAvailable(network: Network) {
                main.post {
                    isOnline = true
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
        }
        onDispose {
            main.removeCallbacksAndMessages(null)
            try {
                cm?.unregisterNetworkCallback(callback)
            } catch (e: Exception) {
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        var wasStopped = false
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                wasStopped = true
                VlcEngine.stop()
                ExoEngine.stop()
            } else if (event == Lifecycle.Event.ON_START && wasStopped) {
                wasStopped = false
                playToken += 1
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(error != null, showInfo) {
        delay(50)
        try {
            when {
                error != null -> retryFocus.requestFocus()
                showInfo -> epgActionFocus.requestFocus()
                else -> mainFocus.requestFocus()
            }
        } catch (e: Exception) {
        }
    }

    // بازمحاسبهٔ اطلاعات EPG با تغییر کانال، زمان، وضعیت EPG یا تنظیمات دستی
    val epgPrefsVersion = ChannelEpgPrefs.version
    val currentNowNext = remember(channelIndex, nowMs, epgVersionKey, epgPrefsVersion) {
        epgNowNext(channelIndex)
    }
    val fallbackEpgLine = remember(channelIndex, epgVersionKey, epgPrefsVersion) {
        epgLine(channelIndex)
    }
    val currentUpcomingPrograms = remember(channelIndex, nowMs, epgVersionKey, epgPrefsVersion) {
        epgPrograms(channelIndex)
    }
    var selectedEpgProgram by remember { mutableStateOf<EpgProgram?>(null) }
    val favState = isFavorite(channelIndex)
    val brightness = rememberBrightnessState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) {
                    false
                } else if (!showInfo && sideKeyBack && e.key == backSideKey) {
                    backDispatcher?.onBackPressed()
                    true
                } else if (!showInfo && sideKeyBack && (e.key == Key.DirectionLeft || e.key == Key.DirectionRight)) {
                    changeSource(+1)
                    true
                } else if (!showInfo) {
                    when (e.key) {
                        Key.DirectionUp, Key.ChannelUp -> {
                            changeChannel(zapStep)
                            true
                        }
                        Key.DirectionDown, Key.ChannelDown -> {
                            changeChannel(-zapStep)
                            true
                        }
                        Key.MediaNext -> {
                            changeChannel(+1)
                            true
                        }
                        Key.MediaPrevious -> {
                            changeChannel(-1)
                            true
                        }
                        Key.DirectionRight -> {
                            changeSource(+1)
                            true
                        }
                        Key.DirectionLeft -> {
                            val all = PlayerBackend.values()
                            selectBackend(all[(preferredBackend.ordinal + 1) % all.size])
                            true
                        }
                        // Google TV remotes and the phone remote have no channel keys on some models.
                        Key.DirectionCenter, Key.Enter, Key.Menu, Key.Info, Key.MediaPlayPause -> {
                            pokeHud()
                            true
                        }
                        else -> false
                    }
                } else {
                    when (e.key) {
                        Key.ChannelUp, Key.DirectionUp -> {
                            changeChannel(+1)
                            true
                        }
                        Key.ChannelDown, Key.DirectionDown -> {
                            changeChannel(-1)
                            true
                        }
                        else -> false
                    }
                }
            }
            .brightnessDrag(brightness)
            .focusRequester(mainFocus)
            .focusable()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                if (showInfo) {
                    showInfo = false
                } else {
                    pokeHud()
                }
            }
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            if (isVlc) {
                val l = layout
                if (l != null) {
                    key(l) {
                        AndroidView(factory = { l }, modifier = Modifier.fillMaxSize())
                    }
                }
            } else {
                ExoSurface(aspect = videoAspect)
            }
        }

        DimLayer(brightness)

        CompositionLocalProvider(LocalLayoutDirection provides appLayoutDirection) {
            AnimatedVisibility(
                visible = showInfo && channel != null && error == null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                if (channel != null) {
                    PlayerHudOverlay(
                        channel = channel,
                        isPersian = isPersian,
                        resolutionLabel = resolutionLabel,
                        bitrateMbps = bitrateMbps,
                        qualityHint = sources.getOrNull(sourceIndex)?.label.orEmpty(),
                        showSpeed = speedOn,
                        nowMs = nowMs,
                        nowNext = currentNowNext,
                        fallbackEpgLine = fallbackEpgLine,
                        isOnline = isOnline,
                        isFavorite = favState,
                        epgFocusRequester = epgActionFocus,
                        onToggleFavorite = {
                            pokeHud()
                            onToggleFavorite(channelIndex)
                        },
                        onOpenEpg = {
                            pokeHud()
                            activeDialog = PlayerDialog.EPG
                        },
                        onOpenAudio = {
                            pokeHud()
                            activeDialog = PlayerDialog.AUDIO
                        },
                        onOpenSubtitles = {
                            pokeHud()
                            activeDialog = PlayerDialog.SUBTITLES
                        },
                        onOpenQuality = {
                            pokeHud()
                            activeDialog = PlayerDialog.QUALITY
                        },
                        onOpenPiP = {
                            pokeHud()
                            val entered = enterPipIfSupported(context, videoAspect)
                            if (!entered) {
                                Toast.makeText(
                                    context,
                                    if (isPersian) "تصویر در تصویر در این دستگاه پشتیبانی نمی‌شود"
                                    else "Picture-in-Picture is not supported on this device",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        onOpenDvr = {
                            pokeHud()
                            Toast.makeText(
                                context,
                                if (isPersian) "ضبط برنامه برای این شبکه در دسترس نیست"
                                else "DVR recording is not available for this stream",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        onOpenSettings = {
                            pokeHud()
                            activeDialog = PlayerDialog.ENGINE
                        }
                    )
                }
            }
        }

        if (buffering < 100 && error == null) {
            if (percentKnown) {
                Text(
                    text = EpgFormat.digits(context, "$buffering%"),
                    color = Color.White,
                    fontSize = 22.sp,
                    modifier = Modifier.align(Alignment.Center)
                )
            } else {
                CircularProgressIndicator(
                    color = HudNeonCyan,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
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
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.Black.copy(alpha = 0.8f))
                    .border(1.dp, HudNeonCyan.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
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
                            color = HudNeonCyan
                        )
                ) {
                    Text(stringResource(R.string.action_retry))
                }
            }
        }

        BrightnessIndicator(brightness)
    }

    when (activeDialog) {
        PlayerDialog.EPG -> {
            val detail = selectedEpgProgram
            if (detail != null) {
                AlertDialog(
                    onDismissRequest = { selectedEpgProgram = null },
                    title = { Text(detail.title) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(EpgFormat.range(context, detail))
                            Text(
                                detail.desc.ifBlank {
                                    stringResource(R.string.epg_no_description)
                                }
                            )
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { selectedEpgProgram = null }) {
                            Text(stringResource(R.string.settings_back))
                        }
                    }
                )
            } else {
                val nn = currentNowNext
                val upcoming = currentUpcomingPrograms
                val nowLabel = stringResource(R.string.guide_now)
                val nextLabel = stringResource(R.string.guide_next)
                val options = buildList {
                    if (nn?.now != null) {
                        add(
                            ChoiceOption(
                                "$nowLabel: ${nn.now.title} (${EpgFormat.range(context, nn.now)})"
                            ) { selectedEpgProgram = nn.now }
                        )
                    }
                    if (nn?.next != null) {
                        add(
                            ChoiceOption(
                                "$nextLabel: ${nn.next.title} (${EpgFormat.range(context, nn.next)})"
                            ) { selectedEpgProgram = nn.next }
                        )
                    }
                    // برنامه‌های آیندهٔ بیشتر (به جز مواردی که بالا نمایش داده شدند)
                    val shownKeys = setOfNotNull(
                        nn?.now?.let { "${it.start}|${it.title}" },
                        nn?.next?.let { "${it.start}|${it.title}" }
                    )
                    val rest = upcoming.filter { "${it.start}|${it.title}" !in shownKeys }
                    if (rest.isNotEmpty()) {
                        rest.forEach { program ->
                            add(
                                ChoiceOption(
                                    "${program.title} (${EpgFormat.range(context, program)})"
                                ) { selectedEpgProgram = program }
                            )
                        }
                    }
                    if (isEmpty()) {
                        add(ChoiceOption(context.getString(R.string.guide_no_program)) {})
                    }
                }
                NovaChoiceDialog(
                    title = channel?.title ?: stringResource(R.string.epg_dialog_title),
                    options = options,
                    onDismiss = {
                        selectedEpgProgram = null
                        activeDialog = null
                    }
                )
            }
        }

        PlayerDialog.AUDIO -> {
            val options = buildTrackOptions(context, backend, C.TRACK_TYPE_AUDIO, isPersian)
            NovaChoiceDialog(
                title = if (isPersian) "مسیر صدا" else "Audio Track",
                options = options,
                onDismiss = { activeDialog = null }
            )
        }

        PlayerDialog.SUBTITLES -> {
            val options = buildTrackOptions(context, backend, C.TRACK_TYPE_TEXT, isPersian)
            NovaChoiceDialog(
                title = if (isPersian) "زیرنویس" else "Subtitles",
                options = options,
                onDismiss = { activeDialog = null }
            )
        }

        PlayerDialog.QUALITY -> {
            val options = if (sources.size > 1) {
                val isAuto = qualityMode == QualityMode.AUTO
                val autoRow = ChoiceOption(
                    (if (isAuto) "✓ " else "") + (if (isPersian) "خودکار" else "Auto")
                ) {
                    qualityMode = QualityMode.AUTO
                    stallTimes.clear()
                    pokeHud()
                }
                val rows = sources.mapIndexed { idx, src ->
                    val prefix = when {
                        idx == sourceIndex && !isAuto -> "✓ "
                        idx == sourceIndex -> "● "
                        else -> ""
                    }
                    val defaultLabel = if (isPersian) {
                        "منبع ${LocaleFormatter.formatNumber(context, idx + 1)}"
                    } else {
                        "Source ${idx + 1}"
                    }
                    val name = src.label.ifBlank { defaultLabel }
                    ChoiceOption("$prefix$name") {
                        sourceIndex = idx
                        failedCount = 0
                        error = null
                        resolutionLabel = ""
                        isPlayingActive = false
                        pinQuality(idx)
                    }
                }
                if (multiMode == MultiQualityMode.AUTO) listOf(autoRow) + rows else rows
            } else {
                val shown = if (resolutionLabel.isNotEmpty()) {
                    "$resolutionLabel (${backend.label})"
                } else {
                    backend.label
                }
                listOf(ChoiceOption("✓ $shown") {})
            }
            NovaChoiceDialog(
                title = if (isPersian) "کیفیت پخش" else "Quality",
                options = options,
                onDismiss = { activeDialog = null }
            )
        }

        PlayerDialog.ENGINE -> {
            val engines = PlayerBackend.values().map { option ->
                val prefix = if (option == backend) "✓ " else ""
                ChoiceOption("$prefix${engineLabel(option)}") {
                    selectBackend(option)
                }
            }
            val levels = listOf(100, 75, 50, 30).map { percent ->
                ChoiceOption(context.getString(R.string.brightness_level, percent)) {
                    brightness.set(percent / 100f)
                }
            }
            val options = engines + levels
            NovaChoiceDialog(
                title = stringResource(R.string.settings_player_engine_dialog_title),
                options = options,
                onDismiss = { activeDialog = null }
            )
        }

        null -> Unit
    }
}
