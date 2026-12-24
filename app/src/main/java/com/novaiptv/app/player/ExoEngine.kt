package com.novaiptv.app.player

import com.novaiptv.app.data.NovaUserAgent
import android.content.Context
import android.view.SurfaceView
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy

/** رویدادهای Exo که PlayerScreen لازم دارد. همه روی ترد اصلی صدا زده می‌شوند. */
interface ExoCallbacks {
    fun onPlaying()
    fun onBuffering(active: Boolean)
    fun onFailure(reason: PlayError)
    fun onVideoAspect(aspect: Float)

    /** پایان پخش. در پخش زنده یعنی قطع جریان؛ پخش فیلم این را override می‌کند. */
    fun onEnded() {
        onFailure(PlayError.Unplayable)
    }
}

@OptIn(UnstableApi::class)
object ExoEngine {


    private var player: ExoPlayer? = null
    private var httpFactory: DefaultHttpDataSource.Factory? = null
    private var listener: Player.Listener? = null

    // مقادیر بافر و تعداد تلاش مجدد از PlayerSettings خوانده می‌شوند (تنظیمات ← پخش و تصویر).
    private const val MAX_BUFFER_BYTES = 48 * 1024 * 1024  // سقف حافظه بافر، برای محافظت از رم (۱٫۵ گیگ)

    private val audioAttributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(C.USAGE_MEDIA)
        .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
        .build()

    /** پیش‌نمایش بی‌صدا نباید Audio Focus بگیرد، وگرنه صدای برنامه‌های دیگر قطع می‌شود. */
    fun setAudioFocus(context: Context, enabled: Boolean) {
        try {
            player(context).setAudioAttributes(audioAttributes, enabled)
        } catch (e: Throwable) {
            // ignore
        }
    }

    private fun build(context: Context): ExoPlayer {
        val app = context.applicationContext
        val profile = PlayerSettings.bufferProfile(app)
        val retries = PlayerSettings.retryCount(app)
        val http = DefaultHttpDataSource.Factory()
            .setUserAgent(NovaUserAgent.value)
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(10_000)
            .setReadTimeoutMs(15_000)
        httpFactory = http
        val dataSource = DefaultDataSource.Factory(app, http)

        val mediaSourceFactory = DefaultMediaSourceFactory(dataSource)
            .setLoadErrorHandlingPolicy(DefaultLoadErrorHandlingPolicy(retries))

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                profile.exoMinMs,
                profile.exoMaxMs,
                profile.exoStartMs,
                profile.exoRebufferMs
            )
            .setTargetBufferBytes(MAX_BUFFER_BYTES)
            .setPrioritizeTimeOverSizeThresholds(false)
            .build()

        // اگر دکودر اول باز نشد، خودکار دکودر دیگر را امتحان کند
        val renderers = DefaultRenderersFactory(app)
            .setEnableDecoderFallback(true)

        return ExoPlayer.Builder(app, renderers)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
    }

    fun player(context: Context): ExoPlayer {
        // تغییر User-Agent روی اتصال‌های بعدی اعمال می‌شود
        httpFactory?.setUserAgent(NovaUserAgent.value)
        return player ?: build(context).also { player = it }
    }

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
                        Player.STATE_ENDED -> callbacks.onEnded()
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
    fun play(context: Context, url: String, startMs: Long = 0L): Boolean {
        return try {
            val p = player(context)
            if (startMs > 0L) {
                p.setMediaItem(MediaItem.fromUri(url), startMs)
            } else {
                p.setMediaItem(MediaItem.fromUri(url))
            }
            p.prepare()
            p.playWhenReady = true
            true
        } catch (e: Throwable) {
            false
        }
    }

    fun positionMs(): Long = try {
        player?.currentPosition ?: 0L
    } catch (e: Throwable) {
        0L
    }

    /** 0 اگر مدت هنوز معلوم نیست. */
    fun durationMs(): Long = try {
        val d = player?.duration ?: C.TIME_UNSET
        if (d == C.TIME_UNSET || d < 0L) 0L else d
    } catch (e: Throwable) {
        0L
    }

    fun seekTo(ms: Long) {
        try {
            player?.seekTo(ms.coerceAtLeast(0L))
        } catch (e: Throwable) {
            // ignore
        }
    }

    fun setPaused(paused: Boolean) {
        try {
            player?.playWhenReady = !paused
        } catch (e: Throwable) {
            // ignore
        }
    }

    /** ۰ تا ۱؛ پیش‌نمایش لیست با ۰ (بی‌صدا) پخش می‌شود. */
    fun setVolume(volume: Float) {
        try {
            player?.volume = volume.coerceIn(0f, 1f)
        } catch (e: Throwable) {
            // ignore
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
