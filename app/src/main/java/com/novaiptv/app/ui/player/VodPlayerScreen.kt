package com.novaiptv.app.ui.player

import com.novaiptv.app.ui.theme.nova
import android.view.SurfaceView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.novaiptv.app.R
import com.novaiptv.app.data.xtream.VodPlayItem
import com.novaiptv.app.data.xtream.VodProgressStore
import com.novaiptv.app.player.ExoCallbacks
import com.novaiptv.app.player.ExoEngine
import com.novaiptv.app.player.PlayError
import com.novaiptv.app.player.PlayerBackend
import com.novaiptv.app.player.PlayerDiagnostics
import com.novaiptv.app.player.PlayerPrefs
import com.novaiptv.app.player.VlcEngine
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.util.VLCVideoLayout

private const val CONTROLS_HIDE_MS = 4000L
private const val SAVE_EVERY_MS = 10_000L
private val AUTO_RETRY_MS = longArrayOf(3000L, 6000L, 12000L)

/**
 * پلیر فیلم و سریال. همیشه چپ‌به‌راست (حتی در فارسی).
 * چپ/راست = پرش ±۱۰ ثانیه (نگه داشتن = پرش بزرگ‌تر)، OK = توقف/ادامه،
 * بالا/پایین = نمایش نوار، CH+ / CH- یا کلیدهای رسانه = قسمت بعدی / قبلی.
 * پخش با Exo شروع می‌شود و اگر نشد، با VLC ادامه می‌یابد؛ از همان نقطه.
 */
@Composable
fun VodPlayerScreen(
    items: List<VodPlayItem>,
    startIndex: Int,
    progressStore: VodProgressStore,
    onFinished: () -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val mainFocus = remember { FocusRequester() }
    val retryFocus = remember { FocusRequester() }

    var index by remember { mutableIntStateOf(startIndex.coerceIn(0, maxOf(items.size - 1, 0))) }
    var backend by remember { mutableStateOf(PlayerBackend.EXO) }
    var fellBack by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<PlayError?>(null) }
    var autoAttempt by remember { mutableIntStateOf(0) }
    var buffering by remember { mutableStateOf(true) }
    var paused by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var controlsTick by remember { mutableIntStateOf(0) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var videoAspect by remember { mutableFloatStateOf(16f / 9f) }
    var playToken by remember { mutableIntStateOf(0) }
    var failureHandled by remember { mutableStateOf(false) }
    // از کجا شروع شود: ذخیره‌شده، یا آخرین موقعیت هنگام تلاش مجدد
    var resumeAt by remember { mutableLongStateOf(0L) }
    var itemLoaded by remember { mutableIntStateOf(-1) }

    val latestItems by rememberUpdatedState(items)
    val item = items.getOrNull(index)
    val isVlc = backend != PlayerBackend.EXO

    val layout = remember(backend) {
        if (backend != PlayerBackend.EXO) {
            VLCVideoLayout(context).apply { keepScreenOn = true }
        } else {
            null
        }
    }

    fun currentPosition(): Long =
        if (backend == PlayerBackend.EXO) ExoEngine.positionMs() else VlcEngine.positionMs()

    fun currentDuration(): Long =
        if (backend == PlayerBackend.EXO) ExoEngine.durationMs() else VlcEngine.durationMs()

    fun saveProgress() {
        val it = latestItems.getOrNull(index) ?: return
        if (itemLoaded != index) return
        val pos = currentPosition()
        val dur = currentDuration()
        if (pos > 0L) progressStore.save(it.progressKey, pos, dur)
    }

    fun showControls() {
        controlsVisible = true
        controlsTick += 1
    }

    fun goTo(newIndex: Int) {
        if (newIndex !in items.indices || newIndex == index) return
        saveProgress()
        index = newIndex
        error = null
        autoAttempt = 0
        fellBack = false
        failureHandled = false
        paused = false
        positionMs = 0L
        durationMs = 0L
        resumeAt = 0L
        itemLoaded = -1
        backend = PlayerBackend.EXO
        showControls()
    }

    fun seekBy(deltaMs: Long) {
        val dur = currentDuration()
        val pos = currentPosition()
        var target = (pos + deltaMs).coerceAtLeast(0L)
        if (dur > 0L) target = target.coerceAtMost((dur - 1000L).coerceAtLeast(0L))
        if (backend == PlayerBackend.EXO) ExoEngine.seekTo(target) else VlcEngine.seekTo(target)
        positionMs = target
        showControls()
    }

    fun retryNow() {
        // از جایی که بودیم ادامه بده
        val pos = if (positionMs > 0L) positionMs else resumeAt
        resumeAt = pos
        error = null
        failureHandled = false
        playToken += 1
    }

    fun handleFailure(engineReason: PlayError?) {
        if (failureHandled) return
        failureHandled = true
        val pos = currentPosition()
        if (pos > 0L) {
            positionMs = pos
            resumeAt = pos
        }

        if (backend == PlayerBackend.EXO && !fellBack && engineReason !is PlayError.NoNetwork) {
            fellBack = true
            backend = PlayerBackend.fromDecode(VlcEngine.mode(context))
            return
        }
        if (engineReason != null) {
            error = engineReason
            return
        }
        val url = latestItems.getOrNull(index)?.url ?: ""
        scope.launch {
            error = PlayerDiagnostics.classify(context, url)
        }
    }

    fun handleEnded() {
        val current = latestItems.getOrNull(index) ?: return
        progressStore.clear(current.progressKey)
        if (index + 1 < latestItems.size) {
            goTo(index + 1)
        } else {
            onFinished()
        }
    }

    fun onStarted() {
        error = null
        autoAttempt = 0
        buffering = false
    }

    // رویدادهای VLC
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
                            MediaPlayer.Event.Buffering -> buffering = event.buffering < 100f
                            MediaPlayer.Event.Playing -> onStarted()
                            MediaPlayer.Event.EncounteredError -> handleFailure(null)
                            MediaPlayer.Event.EndReached -> handleEnded()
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

    // اتصال تصویر VLC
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

    // رویدادهای Exo
    DisposableEffect(isVlc) {
        if (!isVlc) {
            ExoEngine.setCallbacks(context, object : ExoCallbacks {
                override fun onPlaying() {
                    onStarted()
                }

                override fun onBuffering(active: Boolean) {
                    buffering = active
                }

                override fun onFailure(reason: PlayError) {
                    handleFailure(reason)
                }

                override fun onVideoAspect(aspect: Float) {
                    if (aspect > 0f) videoAspect = aspect
                }

                override fun onEnded() {
                    handleEnded()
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
        onDispose {
            saveProgress()
            ExoEngine.release()
        }
    }

    // شروع پخش
    LaunchedEffect(index, backend, playToken) {
        val current = latestItems.getOrNull(index)
        if (current != null) {
            delay(250)
            failureHandled = false
            buffering = true
            paused = false
            val start = if (resumeAt > 0L) resumeAt else progressStore.get(current.progressKey)
            positionMs = start
            val started = if (backend == PlayerBackend.EXO) {
                VlcEngine.stop()
                ExoEngine.play(context, current.url, start)
            } else {
                ExoEngine.stop()
                VlcEngine.play(context, current.url, start)
            }
            itemLoaded = index
            if (!started) handleFailure(null)
        }
    }

    // به‌روزرسانی موقعیت و ذخیرهٔ دوره‌ای
    LaunchedEffect(index, backend) {
        var sinceSave = 0L
        while (true) {
            delay(500)
            if (error == null && itemLoaded == index) {
                val pos = currentPosition()
                val dur = currentDuration()
                if (pos > 0L || !buffering) positionMs = pos
                if (dur > 0L) durationMs = dur
                sinceSave += 500
                if (sinceSave >= SAVE_EVERY_MS) {
                    sinceSave = 0L
                    saveProgress()
                }
            }
        }
    }

    // توقف/ادامه
    LaunchedEffect(paused, backend, itemLoaded) {
        if (backend == PlayerBackend.EXO) ExoEngine.setPaused(paused) else VlcEngine.setPaused(paused)
    }

    // مخفی شدن خودکار نوار
    LaunchedEffect(controlsTick, paused, index) {
        controlsVisible = true
        if (!paused) {
            delay(CONTROLS_HIDE_MS)
            controlsVisible = false
        }
    }

    // تلاش خودکار بعد از خطا
    LaunchedEffect(error) {
        if (error != null && autoAttempt < AUTO_RETRY_MS.size) {
            val e = error
            val permanent = e is PlayError.Http && e.code in 400..499 &&
                e.code != 408 && e.code != 429
            if (!permanent) {
                delay(AUTO_RETRY_MS[autoAttempt])
                autoAttempt += 1
                retryNow()
            }
        }
    }

    // پس‌زمینه / برگشت
    DisposableEffect(lifecycleOwner) {
        var wasStopped = false
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                wasStopped = true
                saveProgress()
                resumeAt = currentPosition()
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

    LaunchedEffect(error != null) {
        delay(50)
        try {
            if (error != null) retryFocus.requestFocus() else mainFocus.requestFocus()
        } catch (e: Exception) {
        }
    }

    val brightness = rememberBrightnessState()

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .onKeyEvent { e ->
                    if (e.type != KeyEventType.KeyDown) {
                        false
                    } else {
                        val repeat = e.nativeKeyEvent.repeatCount
                        val step = when {
                            repeat >= 8 -> 60_000L
                            repeat >= 3 -> 30_000L
                            else -> 10_000L
                        }
                        when (e.key) {
                            Key.DirectionRight, Key.MediaFastForward -> {
                                seekBy(step)
                                true
                            }
                            Key.DirectionLeft, Key.MediaRewind -> {
                                seekBy(-step)
                                true
                            }
                            Key.DirectionCenter, Key.Enter, Key.MediaPlayPause,
                            Key.Spacebar -> {
                                paused = !paused
                                showControls()
                                true
                            }
                            Key.MediaPlay -> {
                                paused = false
                                showControls()
                                true
                            }
                            Key.MediaPause -> {
                                paused = true
                                showControls()
                                true
                            }
                            Key.DirectionUp, Key.DirectionDown -> {
                                // روی تلویزیون بالا/پایین نور تصویر را تنظیم می‌کند.
                                if (brightness.isTv) {
                                    brightness.adjust(if (e.key == Key.DirectionUp) 0.1f else -0.1f)
                                }
                                showControls()
                                true
                            }
                            Key.ChannelUp, Key.MediaNext -> {
                                goTo(index + 1)
                                true
                            }
                            Key.ChannelDown, Key.MediaPrevious -> {
                                goTo(index - 1)
                                true
                            }
                            else -> false
                        }
                    }
                }
                .brightnessDrag(brightness)
                .focusRequester(mainFocus)
                .focusable()
        ) {
            if (isVlc) {
                val l = layout
                if (l != null) {
                    key(l) {
                        AndroidView(factory = { l }, modifier = Modifier.fillMaxSize())
                    }
                }
            } else {
                VodExoSurface(aspect = videoAspect)
            }

            DimLayer(brightness)

            if (buffering && error == null) {
                CircularProgressIndicator(
                    color = Color.White,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            if (controlsVisible && item != null && error == null) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.65f))
                        .padding(horizontal = 40.dp, vertical = 24.dp)
                ) {
                    Text(
                        text = item.title,
                        color = Color.White,
                        fontSize = 22.sp,
                        maxLines = 1
                    )
                    if (item.subtitle.isNotBlank()) {
                        Text(
                            text = item.subtitle,
                            color = nova(0xFFB4C2D3),
                            fontSize = 16.sp,
                            maxLines = 1
                        )
                    }
                    SeekBar(position = positionMs, duration = durationMs)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = formatClock(positionMs),
                            color = Color.White,
                            fontSize = 16.sp
                        )
                        Text(
                            text = if (paused) "❚❚" else "▶",
                            color = Color.White,
                            fontSize = 16.sp
                        )
                        Text(
                            text = if (durationMs > 0L) formatClock(durationMs) else "--:--",
                            color = Color.White,
                            fontSize = 16.sp
                        )
                    }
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
                        .background(Color.Black.copy(alpha = 0.7f))
                        .padding(32.dp)
                ) {
                    Text(
                        text = when (currentError) {
                            is PlayError.Http -> stringResource(R.string.error_http_code, currentError.code)
                            is PlayError.NoNetwork -> stringResource(R.string.error_no_internet_dns)
                            is PlayError.Timeout -> stringResource(R.string.error_timeout)
                            is PlayError.Unplayable -> stringResource(R.string.vod_error_unplayable)
                        },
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

            BrightnessIndicator(brightness)
        }
    }
}

@Composable
private fun SeekBar(position: Long, duration: Long) {
    val fraction = if (duration > 0L) {
        (position.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(14.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.25f))
        )
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction)
                .height(6.dp)
                .clip(CircleShape)
                .background(nova(0xFF4DDDE6))
        )
    }
}

@Composable
private fun VodExoSurface(aspect: Float) {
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

private fun formatClock(ms: Long): String {
    val total = (ms.coerceAtLeast(0L) / 1000L)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) {
        String.format(java.util.Locale.US, "%d:%02d:%02d", h, m, s)
    } else {
        String.format(java.util.Locale.US, "%02d:%02d", m, s)
    }
}
