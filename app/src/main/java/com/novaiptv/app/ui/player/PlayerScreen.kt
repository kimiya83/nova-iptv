package com.novaiptv.app.ui.player

import com.novaiptv.app.ui.theme.nova
import com.novaiptv.app.player.RemotePrefs
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.ContextWrapper
import android.net.ConnectivityManager
import android.net.Network
import android.net.TrafficStats
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.util.Rational
import android.view.SurfaceView
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.Hd
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.os.ConfigurationCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.TrackSelectionOverride
import coil.compose.AsyncImage
import com.novaiptv.app.R
import com.novaiptv.app.data.epg.EpgFormat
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
import com.novaiptv.app.player.SpeedRating
import com.novaiptv.app.player.VlcEngine
import com.novaiptv.app.ui.components.ChoiceOption
import com.novaiptv.app.ui.components.NovaChoiceDialog
import com.novaiptv.app.ui.components.engineLabel
import com.novaiptv.app.ui.components.speedColor
import com.novaiptv.app.ui.theme.NovaTextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.util.VLCVideoLayout
import java.util.Locale

data class PlayerChannel(
    val number: Int,
    val title: String,
    val sources: List<PlaySource>,
    val engine: PlayerBackend? = null,
    val logo: String = "",
    val group: String = ""
)

private val AUTO_RETRY_DELAYS_MS = longArrayOf(2000L, 4000L, 8000L, 15000L, 30000L)

private val HudNeonCyan get() = nova(0xFF00F0FF)
private val HudLiveGreen get() = nova(0xFF22FF66)
private val HudDisconnectedRed get() = nova(0xFFFF5252)
private val HudGoldStar get() = nova(0xFFFFD600)
private val HudDvrRed get() = nova(0xFFE53935)
private val HudPillDark get() = nova(0xB3091624)
private val HudPillBorder get() = nova(0x33FFFFFF)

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

    val currentNowNext = remember(channelIndex, nowMs) {
        epgNowNext(channelIndex)
    }
    val fallbackEpgLine = remember(channelIndex) {
        epgLine(channelIndex)
    }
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
            val nn = currentNowNext
            val options = buildList {
                if (nn?.now != null) {
                    add(
                        ChoiceOption(
                            "${stringResource(R.string.guide_now)}: ${nn.now.title} (${EpgFormat.range(context, nn.now)})"
                        ) {}
                    )
                }
                if (nn?.next != null) {
                    add(
                        ChoiceOption(
                            "${stringResource(R.string.guide_next)}: ${nn.next.title} (${EpgFormat.range(context, nn.next)})"
                        ) {}
                    )
                }
                if (isEmpty()) {
                    add(ChoiceOption(context.getString(R.string.guide_no_program)) {})
                }
            }
            NovaChoiceDialog(
                title = channel?.title ?: if (isPersian) "راهنمای برنامه" else "EPG",
                options = options,
                onDismiss = { activeDialog = null }
            )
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

@Composable
private fun PlayerHudOverlay(
    channel: PlayerChannel,
    isPersian: Boolean,
    resolutionLabel: String,
    bitrateMbps: Float,
    qualityHint: String,
    showSpeed: Boolean,
    nowMs: Long,
    nowNext: NowNext?,
    fallbackEpgLine: String,
    isOnline: Boolean,
    isFavorite: Boolean,
    epgFocusRequester: FocusRequester,
    onToggleFavorite: () -> Unit,
    onOpenEpg: () -> Unit,
    onOpenAudio: () -> Unit,
    onOpenSubtitles: () -> Unit,
    onOpenQuality: () -> Unit,
    onOpenPiP: () -> Unit,
    onOpenDvr: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val cur = nowNext?.now
    val nxt = nowNext?.next

    Box(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
    ) {
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(horizontal = 24.dp, vertical = 18.dp)
                .clip(RoundedCornerShape(50))
                .background(HudPillDark)
                .border(1.dp, HudPillBorder, RoundedCornerShape(50))
                .padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val dotColor = if (isOnline) HudLiveGreen else HudDisconnectedRed
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .shadow(6.dp, CircleShape, ambientColor = dotColor, spotColor = dotColor)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = stringResource(
                    if (isOnline) R.string.status_connected else R.string.status_disconnected
                ),
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            nova(0xA6030912),
                            nova(0xEB02060D)
                        )
                    )
                )
                .padding(horizontal = 28.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val chPrefix = if (isPersian) {
                    "کانال ${EpgFormat.digits(context, String.format(Locale.US, "%03d", channel.number))}"
                } else {
                    String.format(Locale.US, "CH %03d", channel.number)
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(HudPillDark)
                        .border(1.dp, HudPillBorder, RoundedCornerShape(50))
                        .padding(horizontal = 14.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "$chPrefix  |  ${channel.title}",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(nova(0x660B4A27))
                        .border(1.dp, HudLiveGreen.copy(alpha = 0.7f), RoundedCornerShape(50))
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(HudLiveGreen)
                    )
                    Text(
                        text = if (isPersian) "پخش زنده" else "LIVE",
                        color = nova(0xFFA7FFCA),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Row(
                    modifier = Modifier.weight(0.55f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    ChannelHudLogo(
                        title = channel.title,
                        logoUrl = channel.logo
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = cur?.title ?: channel.title,
                                color = Color.White,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    textDirection = TextDirection.Content
                                ),
                                modifier = Modifier.weight(1f, fill = false)
                            )

                            if (resolutionLabel.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(nova(0x99202B38))
                                        .border(1.dp, HudPillBorder, RoundedCornerShape(6.dp))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = EpgFormat.digits(context, resolutionLabel),
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        val subText = when {
                            cur != null && cur.desc.isNotBlank() -> cur.desc
                            nxt != null -> "${stringResource(R.string.guide_next)}: ${nxt.title}"
                            fallbackEpgLine.isNotBlank() -> fallbackEpgLine
                            channel.group.isNotBlank() -> channel.group
                            else -> stringResource(R.string.guide_no_program)
                        }
                        Text(
                            text = subText,
                            color = NovaTextSecondary,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                textDirection = TextDirection.Content
                            )
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(0.45f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val totalMs = if (cur != null) (cur.stop - cur.start).coerceAtLeast(1L) else 1L
                    val progress = if (cur != null) {
                        ((nowMs - cur.start).toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
                    } else {
                        1f
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (cur != null) EpgFormat.range(context, cur) else "--:--",
                            color = NovaTextSecondary,
                            fontSize = 13.sp,
                            style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Ltr)
                        )
                        Text(
                            text = EpgFormat.clock(context, nowMs),
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Ltr)
                        )
                        if (showSpeed) Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(HudPillDark)
                                .border(1.dp, HudPillBorder, RoundedCornerShape(50))
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            val speedLevel = if (bitrateMbps > 0.05f) {
                                SpeedRating.level(bitrateMbps, "${channel.title} $qualityHint")
                            } else {
                                null
                            }
                            val speedTint = speedLevel?.let { speedColor(it) } ?: HudNeonCyan
                            Icon(
                                imageVector = Icons.Outlined.Speed,
                                contentDescription = null,
                                tint = speedTint,
                                modifier = Modifier.size(16.dp)
                            )
                            val speedText = if (bitrateMbps > 0.05f) {
                                val num = String.format(Locale.US, "%.1f", bitrateMbps)
                                if (isPersian) "${EpgFormat.digits(context, num)} مگابیت" else "$num Mbps"
                            } else {
                                if (isPersian) "پخش زنده" else "LIVE"
                            }
                            Text(
                                text = speedText,
                                color = if (speedLevel != null) speedTint else Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(nova(0x33FFFFFF)),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(progress)
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .background(HudNeonCyan)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(nova(0x66111F2E))
                                .border(1.dp, HudPillBorder, RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = if (isPersian) "زنده" else "LIVE",
                                color = NovaTextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                HudActionItem(
                    icon = if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                    label = if (isPersian) "علاقه‌مندی" else "FAV",
                    iconTint = if (isFavorite) HudGoldStar else HudNeonCyan,
                    onClick = onToggleFavorite
                )

                HudActionItem(
                    icon = Icons.Outlined.Info,
                    label = if (isPersian) "راهنما" else "EPG",
                    iconTint = HudNeonCyan,
                    modifier = Modifier.focusRequester(epgFocusRequester),
                    onClick = onOpenEpg
                )

                HudSeparator()

                HudActionItem(
                    icon = Icons.AutoMirrored.Outlined.VolumeUp,
                    label = if (isPersian) "صدا" else "Audio",
                    iconTint = Color.White,
                    onClick = onOpenAudio
                )

                HudActionItem(
                    icon = Icons.Outlined.ClosedCaption,
                    label = if (isPersian) "زیرنویس" else "Subtitles",
                    iconTint = Color.White,
                    onClick = onOpenSubtitles
                )

                HudActionItem(
                    icon = Icons.Outlined.Hd,
                    label = if (isPersian) "کیفیت" else "Quality",
                    iconTint = Color.White,
                    onClick = onOpenQuality
                )

                HudActionItem(
                    icon = Icons.Outlined.PictureInPictureAlt,
                    label = if (isPersian) "تصویر در تصویر" else "PiP",
                    iconTint = Color.White,
                    onClick = onOpenPiP
                )

                HudSeparator()

                HudDvrItem(
                    label = if (isPersian) "ضبط" else "DVR",
                    onClick = onOpenDvr
                )

                HudActionItem(
                    icon = Icons.Outlined.Settings,
                    label = "",
                    iconTint = Color.White,
                    onClick = onOpenSettings
                )
            }
        }
    }
}

@Composable
private fun ChannelHudLogo(title: String, logoUrl: String) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(shape)
            .background(nova(0x9912243A))
            .border(1.dp, HudPillBorder, shape),
        contentAlignment = Alignment.Center
    ) {
        if (logoUrl.isNotBlank()) {
            AsyncImage(
                model = logoUrl,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp)
            )
        } else {
            val initials = title.trim().split(" ").filter { it.isNotBlank() }.let { parts ->
                when {
                    parts.size >= 2 -> "${parts[0].first()}${parts[1].first()}".uppercase(Locale.US)
                    title.length >= 2 -> title.take(2).uppercase(Locale.US)
                    else -> title.take(1).uppercase(Locale.US)
                }
            }
            Text(
                text = initials,
                color = HudNeonCyan,
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

@Composable
private fun HudSeparator() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(24.dp)
            .background(HudPillBorder)
    )
}

@Composable
private fun HudActionItem(
    icon: ImageVector,
    label: String,
    iconTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (isFocused) 1.07f else 1f, label = "hud_btn_scale")
    val borderColor by animateColorAsState(
        if (isFocused) HudNeonCyan else Color.Transparent,
        label = "hud_btn_border"
    )
    val shape = RoundedCornerShape(50)

    Row(
        modifier = modifier
            .scale(scale)
            .drawBehind {
                if (isFocused) {
                    val cr = CornerRadius(size.height / 2f, size.height / 2f)
                    val alphas = floatArrayOf(0.24f, 0.14f, 0.07f)
                    alphas.forEachIndexed { idx, a ->
                        drawRoundRect(
                            color = HudNeonCyan.copy(alpha = a),
                            cornerRadius = cr,
                            style = Stroke(width = ((idx + 1) * 5).dp.toPx())
                        )
                    }
                }
            }
            .clip(shape)
            .background(if (isFocused) nova(0x66062D3E) else Color.Transparent, shape)
            .border(if (isFocused) 2.dp else 0.dp, borderColor, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label.ifBlank { null },
            tint = if (isFocused) HudNeonCyan else iconTint,
            modifier = Modifier.size(22.dp)
        )
        if (label.isNotEmpty()) {
            Text(
                text = label,
                color = if (isFocused) Color.White else nova(0xFFE6EEF8),
                fontSize = 14.sp,
                fontWeight = if (isFocused) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun HudDvrItem(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (isFocused) 1.07f else 1f, label = "dvr_scale")
    val shape = RoundedCornerShape(50)

    Row(
        modifier = modifier
            .scale(scale)
            .clip(shape)
            .background(if (isFocused) nova(0x55E53935) else Color.Transparent, shape)
            .border(if (isFocused) 2.dp else 0.dp, if (isFocused) HudNeonCyan else Color.Transparent, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .border(1.5.dp, HudDvrRed, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(HudDvrRed)
            )
        }
        Text(
            text = label,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

private fun buildTrackOptions(
    context: Context,
    backend: PlayerBackend,
    trackType: Int,
    isPersian: Boolean
): List<ChoiceOption> {
    if (backend != PlayerBackend.EXO) {
        return listOf(
            ChoiceOption(
                if (isPersian) "انتخاب مسیر در حالت ExoPlayer در دسترس است"
                else "Track selection is available with ExoPlayer"
            ) {}
        )
    }

    val player = ExoEngine.player(context)
    val groups = player.currentTracks.groups.filter { it.type == trackType }
    val options = ArrayList<ChoiceOption>()

    if (trackType == C.TRACK_TYPE_TEXT) {
        val disabled = player.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT)
        val offLabel = if (isPersian) "خاموش" else "Off"
        options.add(
            ChoiceOption((if (disabled) "✓ " else "") + offLabel) {
                player.trackSelectionParameters = player.trackSelectionParameters
                    .buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                    .build()
            }
        )
    }

    groups.forEachIndexed { gIdx, group ->
        for (tIdx in 0 until group.length) {
            val format = group.getTrackFormat(tIdx)
            val lang = format.language?.takeIf { it.isNotBlank() && it != "und" }
            val label = format.label?.takeIf { it.isNotBlank() }
            val fallbackName = if (isPersian) {
                "مسیر ${LocaleFormatter.formatNumber(context, gIdx + 1)}"
            } else {
                "Track ${gIdx + 1}"
            }
            val title = listOfNotNull(label, lang?.uppercase(Locale.US))
                .joinToString(" • ")
                .ifBlank { fallbackName }
            val selected = group.isTrackSelected(tIdx)
            options.add(
                ChoiceOption((if (selected) "✓ " else "") + title) {
                    player.trackSelectionParameters = player.trackSelectionParameters
                        .buildUpon()
                        .setTrackTypeDisabled(trackType, false)
                        .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, tIdx))
                        .build()
                }
            )
        }
    }

    if (options.isEmpty()) {
        options.add(
            ChoiceOption(
                if (isPersian) "گزینه دیگری موجود نیست" else "No tracks available"
            ) {}
        )
    }
    return options
}

private fun enterPipIfSupported(context: Context, aspect: Float): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
    val activity = context.findActivity() ?: return false
    return runCatching {
        val safeAspect = aspect.coerceIn(0.5f, 2.39f)
        val params = PictureInPictureParams.Builder()
            .setAspectRatio(Rational((safeAspect * 100).toInt(), 100))
            .build()
        activity.enterPictureInPictureMode(params)
        true
    }.getOrDefault(false)
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
private fun ExoSurface(aspect: Float) {
    val context = LocalContext.current
    val surface = remember { SurfaceView(context).apply { keepScreenOn = true } }
    DisposableEffect(surface) {
        ExoEngine.setSurface(context, surface)
        onDispose { ExoEngine.clearSurface(surface) }
    }
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        AndroidView(
            factory = { surface },
            modifier = Modifier.aspectRatio(if (aspect > 0f) aspect else 16f / 9f)
        )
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

private fun resolutionLabelFor(height: Int): String = when {
    height >= 2100 -> "4K UHD"
    height >= 1000 -> "1080p"
    height >= 700 -> "720p"
    else -> "${height}p"
}

private fun qualityKey(ch: PlayerChannel?): String = "${ch?.group.orEmpty()}|${ch?.title.orEmpty()}"

/** حالت دستی: با کیفیتی شروع می‌شود که کاربر آخرین بار برای این کانال انتخاب کرده؛ وگرنه بهترین. */
private fun initialSourceIndex(context: Context, ch: PlayerChannel?, mode: QualityMode): Int {
    if (ch == null || ch.sources.size < 2 || mode != QualityMode.MANUAL) return 0
    val label = QualityPrefs.rememberedLabel(context, qualityKey(ch)) ?: return 0
    return ch.sources.indexOfFirst { it.label == label }.coerceAtLeast(0)
}
