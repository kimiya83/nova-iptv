package com.nova.iptv

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Live-stream player on top of Media3 ExoPlayer, same reconnect behaviour as the VLC engine. */
@androidx.annotation.OptIn(UnstableApi::class)
class ExoPlayerController(
    context: Context,
    private val onGiveUp: () -> Unit = {},
) : PlayerEngine {

    private val player: ExoPlayer = buildPlayer(context.applicationContext)
    private val handler = Handler(Looper.getMainLooper())

    private val _state = MutableStateFlow<PlayerState>(PlayerState.Idle)
    override val state: StateFlow<PlayerState> = _state.asStateFlow()

    private var url: String? = null
    private var attempt = 0
    private var suspended = false
    private var view: PlayerView? = null

    private val retryRunnable = Runnable { startInternal() }
    private val stallRunnable = Runnable { onFailure() }

    init {
        player.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                when (playbackState) {
                    Player.STATE_BUFFERING -> {
                        _state.value = PlayerState.Buffering(player.bufferedPercentage)
                        armStall(STALL_TIMEOUT_MS)
                    }
                    Player.STATE_READY -> {
                        attempt = 0
                        clearStall()
                        _state.value = PlayerState.Playing
                    }
                    Player.STATE_ENDED -> onFailure()
                    else -> Unit
                }
            }

            override fun onPlayerError(error: PlaybackException) = onFailure()
        })
    }

    // ---- view binding -------------------------------------------------------

    fun attach(playerView: PlayerView) {
        view = playerView
        playerView.player = player
    }

    fun detach() {
        view?.player = null
        view = null
    }

    // ---- playback -----------------------------------------------------------

    override fun play(streamUrl: String) {
        url = streamUrl
        attempt = 0
        startInternal()
    }

    override fun stopPlayback() {
        url = null
        clearAll()
        player.stop()
        player.clearMediaItems()
        _state.value = PlayerState.Idle
    }

    private fun startInternal() {
        val u = url ?: return
        handler.removeCallbacks(retryRunnable)
        _state.value = if (attempt == 0) PlayerState.Loading else PlayerState.Retrying(attempt)

        player.stop()
        player.clearMediaItems()
        player.setMediaItem(MediaItem.fromUri(u))
        player.prepare()
        player.playWhenReady = true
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
        player.clearMediaItems()
    }

    override fun onHostStart() {
        if (!suspended) return
        suspended = false
        if (url != null) {
            attempt = 0
            startInternal()
        }
    }

    override fun release() {
        clearAll()
        detach()
        player.release()
    }

    private companion object {
        const val CONNECT_TIMEOUT_MS = 20_000L
        const val STALL_TIMEOUT_MS = 15_000L
        const val MAX_ATTEMPTS = 6

        fun buildPlayer(context: Context): ExoPlayer {
            val http = DefaultHttpDataSource.Factory()
                .setAllowCrossProtocolRedirects(true)
                .setUserAgent("NovaIptv/1.0")
                .setConnectTimeoutMs(10_000)
                .setReadTimeoutMs(15_000)
            val mediaSourceFactory = DefaultMediaSourceFactory(DefaultDataSource.Factory(context, http))
            val loadControl = DefaultLoadControl.Builder()
                .setBufferDurationsMs(5_000, 20_000, 1_500, 3_000)
                .build()
            return ExoPlayer.Builder(
                context,
                DefaultRenderersFactory(context).setEnableDecoderFallback(true),
            )
                .setMediaSourceFactory(mediaSourceFactory)
                .setLoadControl(loadControl)
                .build()
        }
    }
}
