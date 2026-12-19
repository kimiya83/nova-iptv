package com.novaiptv.app.player

import android.content.Context
import android.view.SurfaceView
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory

/** رویدادهای Exo که PlayerScreen لازم دارد. همه روی ترد اصلی صدا زده می‌شوند. */
interface ExoCallbacks {
    fun onPlaying()
    fun onBuffering(active: Boolean)
    fun onFailure(reason: PlayError)
    fun onVideoAspect(aspect: Float)
}

@OptIn(UnstableApi::class)
object ExoEngine {

    private const val USER_AGENT = "VLC/3.0.18 LibVLC/3.0.18"

    private var player: ExoPlayer? = null
    private var listener: Player.Listener? = null

    private fun build(context: Context): ExoPlayer {
        val app = context.applicationContext
        val http = DefaultHttpDataSource.Factory()
            .setUserAgent(USER_AGENT)
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(10_000)
            .setReadTimeoutMs(10_000)
        val dataSource = DefaultDataSource.Factory(app, http)
        return ExoPlayer.Builder(app)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSource))
            .build()
    }

    fun player(context: Context): ExoPlayer =
        player ?: build(context).also { player = it }

    fun setSurface(context: Context, surface: SurfaceView) {
        try {
            player(context).setVideoSurfaceView(surface)
        } catch (e: Throwable) {
            // ignore
        }
    }

    fun clearSurface(surface: SurfaceView) {
        try {
            player?.clearVideoSurfaceView(surface)
        } catch (e: Throwable) {
            // ignore
        }
    }

    fun setCallbacks(context: Context, callbacks: ExoCallbacks?) {
        try {
            if (callbacks == null) {
                val p = player
                val l = listener
                if (p != null && l != null) p.removeListener(l)
                listener = null
                return
            }
            val p = player(context)
            listener?.let { p.removeListener(it) }
            val l = object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    if (isPlaying) callbacks.onPlaying()
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    when (playbackState) {
                        Player.STATE_BUFFERING -> callbacks.onBuffering(true)
                        Player.STATE_READY -> callbacks.onBuffering(false)
                        // در پخش زنده، پایان جریان یعنی قطع شدن اتصال
                        Player.STATE_ENDED -> callbacks.onFailure(PlayError.Unplayable)
                        else -> Unit
                    }
                }

                override fun onVideoSizeChanged(videoSize: VideoSize) {
                    if (videoSize.width > 0 && videoSize.height > 0) {
                        callbacks.onVideoAspect(
                            videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height
                        )
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    if (error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
                        try {
                            player?.seekToDefaultPosition()
                            player?.prepare()
                        } catch (e: Throwable) {
                            callbacks.onFailure(PlayError.Unplayable)
                        }
                        return
                    }
                    callbacks.onFailure(classify(error))
                }
            }
            p.addListener(l)
            listener = l
        } catch (e: Throwable) {
            // ignore
        }
    }

    /** تبدیل خطای Exo به دلیل قابل‌نمایش (بدون نیاز به درخواست اضافه). */
    fun classify(error: PlaybackException): PlayError {
        var cause: Throwable? = error.cause
        var depth = 0
        while (cause != null && depth < 8) {
            if (cause is HttpDataSource.InvalidResponseCodeException) {
                return PlayError.Http(cause.responseCode)
            }
            cause = cause.cause
            depth++
        }
        return when (error.errorCode) {
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT -> PlayError.Timeout
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED -> PlayError.NoNetwork
            else -> PlayError.Unplayable
        }
    }

    /** true اگر پخش شروع شد؛ خطا باعث کرش نمی‌شود. */
    fun play(context: Context, url: String): Boolean {
        return try {
            val p = player(context)
            p.setMediaItem(MediaItem.fromUri(url))
            p.prepare()
            p.playWhenReady = true
            true
        } catch (e: Throwable) {
            false
        }
    }

    fun stop() {
        try {
            player?.let {
                it.stop()
                it.clearMediaItems()
            }
        } catch (e: Throwable) {
            // ignore
        }
    }

    fun release() {
        try {
            val p = player
            val l = listener
            if (p != null && l != null) p.removeListener(l)
            p?.release()
        } catch (e: Throwable) {
            // ignore
        }
        listener = null
        player = null
    }
}
