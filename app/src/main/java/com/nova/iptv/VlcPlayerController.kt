package com.nova.iptv

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.util.VLCVideoLayout

/**
 * Live-stream player on top of libvlc.
 * - HW decoding first, automatic fallback to software on the 2nd retry
 * - Automatic reconnect with backoff, stall watchdog
 * - The previous Media is always released before a new one is created
 */
class VlcPlayerController(
    context: Context,
    private val onGiveUp: () -> Unit = {},
) : PlayerEngine {

    private val libVlc = LibVLC(
        context.applicationContext,
        arrayListOf(
            "--network-caching=$NETWORK_CACHING_MS",
            "--http-reconnect",
        ),
    )
    private val player = MediaPlayer(libVlc)
    private val handler = Handler(Looper.getMainLooper())

    private val _state = MutableStateFlow<PlayerState>(PlayerState.Idle)
    override val state: StateFlow<PlayerState> = _state.asStateFlow()

    private var url: String? = null
    private var attempt = 0
    private var softwareOnly = false
    private var suspended = false

    private var layout: VLCVideoLayout? = null
    private var attached = false

    private val retryRunnable = Runnable { startInternal() }
    private val stallRunnable = Runnable { onFailure() }

    init {
        player.setEventListener(MediaPlayer.EventListener { event ->
            when (event.type) {
                MediaPlayer.Event.Playing -> {
                    attempt = 0
                    clearStall()
                    _state.value = PlayerState.Playing
                }
                MediaPlayer.Event.Buffering -> {
                    if (event.buffering < 100f) {
                        _state.value = PlayerState.Buffering(event.buffering.toInt())
                        armStall(STALL_TIMEOUT_MS)
                    } else {
                        clearStall()
                        _state.value = PlayerState.Playing
                    }
                }
                // For a live channel, "end" means the connection dropped.
                MediaPlayer.Event.EncounteredError,
                MediaPlayer.Event.EndReached -> onFailure()
            }
        })
    }

    // ---- view binding -------------------------------------------------------

    fun attach(videoLayout: VLCVideoLayout) {
        if (attached && layout === videoLayout) return
        if (attached) player.detachViews()
        layout = videoLayout
        player.attachViews(videoLayout, null, false, false)
        attached = true
    }

    fun detach() {
        if (attached) player.detachViews()
        attached = false
        layout = null
    }

    // ---- playback -----------------------------------------------------------

    override fun play(streamUrl: String) {
        url = streamUrl
        attempt = 0
        softwareOnly = false
        startInternal()
    }

    override fun stopPlayback() {
        url = null
        clearAll()
        player.stop()
        _state.value = PlayerState.Idle
    }

    private fun startInternal() {
        val u = url ?: return
        handler.removeCallbacks(retryRunnable)
        _state.value = if (attempt == 0) PlayerState.Loading else PlayerState.Retrying(attempt)

        player.stop()
        val media = Media(libVlc, Uri.parse(u)).apply {
            setHWDecoderEnabled(!softwareOnly, false)
            addOption(":network-caching=$NETWORK_CACHING_MS")
        }
        player.media = media
        media.release()   // the player keeps its own reference
        player.play()
        armStall(CONNECT_TIMEOUT_MS)
    }

    private fun onFailure() {
        clearStall()
        if (url == null) return
        attempt++
        if (attempt > MAX_ATTEMPTS) {
            player.stop()
            _state.value = PlayerState.Failed
            onGiveUp()
            return
        }
        if (attempt == 2) softwareOnly = true   // HW decoder likely the problem
        val delayMs = when (attempt) {
            1 -> 500L
            2 -> 1_000L
            else -> minOf(2_000L shl (attempt - 3), 8_000L)
        }
        _state.value = PlayerState.Retrying(attempt)
        handler.removeCallbacks(retryRunnable)
        handler.postDelayed(retryRunnable, delayMs)
    }

    private fun armStall(ms: Long) {
        handler.removeCallbacks(stallRunnable)
        handler.postDelayed(stallRunnable, ms)
    }

    private fun clearStall() = handler.removeCallbacks(stallRunnable)

    private fun clearAll() {
        handler.removeCallbacks(stallRunnable)
        handler.removeCallbacks(retryRunnable)
    }

    // ---- activity lifecycle -------------------------------------------------

    override fun onHostStop() {
        suspended = true
        clearAll()
        player.stop()
        if (attached) player.detachViews()
        attached = false
    }

    override fun onHostStart() {
        if (!suspended) return
        suspended = false
        layout?.let { attach(it) }
        if (url != null) {
            attempt = 0
            softwareOnly = false
            startInternal()
        }
    }

    override fun release() {
        clearAll()
        player.setEventListener(null)
        player.stop()
        if (attached) player.detachViews()
        player.release()
        libVlc.release()
    }

    private companion object {
        const val NETWORK_CACHING_MS = 1500
        const val CONNECT_TIMEOUT_MS = 20_000L
        const val STALL_TIMEOUT_MS = 15_000L
        const val MAX_ATTEMPTS = 6
    }
}
