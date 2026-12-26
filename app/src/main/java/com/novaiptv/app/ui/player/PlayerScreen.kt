package com.novaiptv.app.ui.player

import com.novaiptv.app.ui.components.NovaChoiceDialog
import com.novaiptv.app.ui.components.ChoiceOption
import com.novaiptv.app.navigation.Screen
import com.novaiptv.app.navigation.colorActionFor
import com.novaiptv.app.data.remote.ColorButtonAction
import com.novaiptv.app.player.RemotePrefs
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import android.net.TrafficStats
import android.os.Process
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.os.ConfigurationCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.novaiptv.app.data.epg.ChannelEpgPrefs
import com.novaiptv.app.data.epg.EpgProgram
import com.novaiptv.app.data.epg.NowNext
import com.novaiptv.app.data.remote.RemoteControlSettings
import com.novaiptv.app.data.remote.OkButtonAction
import com.novaiptv.app.data.remote.LongPressOkAction
import com.novaiptv.app.data.remote.RemoteControlSettingsRepository
import com.novaiptv.app.player.ExoEngine
import com.novaiptv.app.player.MultiQualityMode
import com.novaiptv.app.player.PlayError
import com.novaiptv.app.player.PlaySource
import com.novaiptv.app.player.PlayerBackend
import com.novaiptv.app.player.PlayerDiagnostics
import com.novaiptv.app.player.PlayerPrefs
import com.novaiptv.app.player.PlayerSettings
import com.novaiptv.app.player.QualityMode
import com.novaiptv.app.player.QualityPrefs
import com.novaiptv.app.player.VlcEngine
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.videolan.libvlc.util.VLCVideoLayout

data class PlayerChannel(
    val number: Int,
    val title: String,
    val sources: List<PlaySource>,
    val engine: PlayerBackend? = null,
    val logo: String = "",
    val group: String = ""
)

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
internal fun PlayerScreen(
    channels: List<PlayerChannel>,
    startIndex: Int = 0,
    onChannelChanged: (Int) -> Unit = {},
    epgLine: (Int) -> String = { "" },
    epgNowNext: (Int) -> NowNext? = { null },
    epgPrograms: (Int) -> List<EpgProgram> = { emptyList() },
    epgVersionKey: Any? = null,
    isFavorite: (Int) -> Boolean = { false },
    onToggleFavorite: (Int) -> Unit = {},
    onQuickNavigate: (Screen) -> Unit = {}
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
    val remoteRepo = remember(context) { RemoteControlSettingsRepository(context) }
    val remoteSettings by remoteRepo.settingsFlow.collectAsStateWithLifecycle(
        initialValue = RemoteControlSettings.Default
    )
    val sideKeyBack = remoteSettings.sideKeyBack
    val zapStep = if (remoteSettings.reverseZap) -1 else 1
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
        val nextIndex = if (remoteSettings.loopChannelList) {
            (channelIndex + step + channels.size) % channels.size
        } else {
            (channelIndex + step).coerceIn(0, channels.lastIndex)
        }
        if (nextIndex == channelIndex) return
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

    PlayerVlcEffects(
        context = context,
        isVlc = isVlc,
        layout = layout,
        backend = backend,
        onBuffering = {
            percentKnown = true
            buffering = it
        },
        onStartedPlaying = ::onStartedPlaying,
        onFailure = ::handleFailure,
        onFatalError = { error = it }
    )

    PlayerExoEffects(
        context = context,
        isVlc = isVlc,
        onStartedPlaying = ::onStartedPlaying,
        onBuffering = { active ->
            percentKnown = false
            buffering = if (active) 0 else 100
            if (active && isPlayingActive) noteStall()
        },
        onFailure = ::handleFailure,
        onVideoAspect = { videoAspect = it },
        onResolution = { resolutionLabel = it }
    )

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

    PlayerConnectivityEffect(
        context = context,
        onOnlineChange = { isOnline = it },
        onReconnected = {
            autoAttempt = 0
            retryNow()
        }
    )

    PlayerLifecycleStopEffect(
        lifecycleOwner = lifecycleOwner,
        onRestart = { playToken += 1 }
    )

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
    // OK is acted on at key release, so a short and a long press can be told apart.
    var okPressed by remember { mutableStateOf(false) }
    var paused by remember { mutableStateOf(false) }
    var showQuickMenu by remember { mutableStateOf(false) }
    LaunchedEffect(channelIndex, sourceIndex, backend, playToken) { paused = false }

    fun toast(fa: String, en: String) {
        Toast.makeText(context, if (isPersian) fa else en, Toast.LENGTH_SHORT).show()
    }

    fun onOkShortPress() {
        when (remoteSettings.okButtonAction) {
            OkButtonAction.PLAY_PAUSE -> {
                paused = !paused
                if (backend == PlayerBackend.EXO) ExoEngine.setPaused(paused)
                else VlcEngine.setPaused(paused)
                if (paused) toast("مکث", "Paused") else toast("ادامه پخش", "Playing")
            }
            OkButtonAction.OPEN_DETAILS -> pokeHud()
            OkButtonAction.QUICK_MENU -> {
                pokeHud()
                activeDialog = PlayerDialog.ENGINE
            }
        }
    }

    fun onOkLongPress() {
        when (remoteSettings.longPressOkAction) {
            LongPressOkAction.TOGGLE_FAVORITE -> {
                onToggleFavorite(channelIndex)
            }
            LongPressOkAction.SHOW_CHANNEL_INFO -> pokeHud()
            LongPressOkAction.QUICK_MENU -> showQuickMenu = true
            LongPressOkAction.LOCK_CHANNEL ->
                toast("قفل کانال هنوز پشتیبانی نمی‌شود", "Channel lock is not supported yet")
        }
    }
    val favState = isFavorite(channelIndex)
    val brightness = rememberBrightnessState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onKeyEvent { e ->
                val isOk = e.key == Key.DirectionCenter ||
                    e.key == Key.Enter ||
                    e.key == Key.NumPadEnter
                if (isOk && e.type == KeyEventType.KeyDown && !showInfo) {
                    if (e.nativeKeyEvent.repeatCount == 0) okPressed = true
                    return@onKeyEvent true
                }
                if (isOk && e.type == KeyEventType.KeyUp && okPressed) {
                    okPressed = false
                    val heldMs = e.nativeKeyEvent.eventTime - e.nativeKeyEvent.downTime
                    if (heldMs >= remoteSettings.longPressSensitivity.durationMs) onOkLongPress()
                    else onOkShortPress()
                    return@onKeyEvent true
                }
                if (e.type == KeyEventType.KeyDown &&
                    colorActionFor(e.nativeKeyEvent.keyCode, remoteSettings) == ColorButtonAction.INFO
                ) {
                    pokeHud()
                    return@onKeyEvent true
                }
                handlePlayerKeyEvent(
                    e = e,
                    showInfo = showInfo,
                    sideKeyBack = sideKeyBack,
                    backSideKey = backSideKey,
                    backDispatcher = backDispatcher,
                    zapStep = zapStep,
                    zapBehavior = remoteSettings.channelZapBehavior,
                    preferredBackendOrdinal = preferredBackend.ordinal,
                    onChangeChannel = ::changeChannel,
                    onChangeSource = ::changeSource,
                    onSelectBackend = ::selectBackend,
                    onPokeHud = ::pokeHud
                )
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
            PlayerBufferingOverlay(
                context = context,
                buffering = buffering,
                percentKnown = percentKnown,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        val currentError = error
        if (currentError != null) {
            PlayerErrorOverlay(
                error = currentError,
                retryFocus = retryFocus,
                onRetry = {
                    autoAttempt = 0
                    retryNow()
                },
                modifier = Modifier.align(Alignment.Center)
            )
        }

        BrightnessIndicator(brightness)
    }

    if (showQuickMenu) {
        fun item(fa: String, en: String, action: () -> Unit) =
            ChoiceOption(if (isPersian) fa else en, action)
        NovaChoiceDialog(
            title = if (isPersian) "منوی سریع" else "Quick menu",
            options = listOf(
                item("علاقه‌مندی (افزودن / حذف)", "Add / remove favorite") { onToggleFavorite(channelIndex) },
                item("کیفیت پخش", "Quality") { pokeHud(); activeDialog = PlayerDialog.QUALITY },
                item("صدا", "Audio") { pokeHud(); activeDialog = PlayerDialog.AUDIO },
                item("زیرنویس", "Subtitles") { pokeHud(); activeDialog = PlayerDialog.SUBTITLES },
                item("موتور پخش", "Player engine") { pokeHud(); activeDialog = PlayerDialog.ENGINE },
                item("لیست کانال‌ها", "Channel list") { onQuickNavigate(Screen.CHANNELS) },
                item("جست‌وجو", "Search") { onQuickNavigate(Screen.SEARCH) },
                item("ورزش", "Sports") { onQuickNavigate(Screen.SPORTS) },
                item("تاریخچه", "History") { onQuickNavigate(Screen.HISTORY) },
                item("تنظیمات", "Settings") { onQuickNavigate(Screen.SETTINGS) }
            ),
            onDismiss = { showQuickMenu = false }
        )
    }

    PlayerActiveDialog(
        activeDialog = activeDialog,
        context = context,
        isPersian = isPersian,
        channel = channel,
        sources = sources,
        sourceIndex = sourceIndex,
        backend = backend,
        resolutionLabel = resolutionLabel,
        qualityMode = qualityMode,
        multiMode = multiMode,
        currentNowNext = currentNowNext,
        currentUpcomingPrograms = currentUpcomingPrograms,
        selectedEpgProgram = selectedEpgProgram,
        brightness = brightness,
        onSelectEpgProgram = { selectedEpgProgram = it },
        onSelectAutoQuality = {
            qualityMode = QualityMode.AUTO
            stallTimes.clear()
            pokeHud()
        },
        onSelectSource = { idx ->
            sourceIndex = idx
            failedCount = 0
            error = null
            resolutionLabel = ""
            isPlayingActive = false
            pinQuality(idx)
        },
        onSelectBackend = ::selectBackend,
        onDismiss = { activeDialog = null }
    )
}
