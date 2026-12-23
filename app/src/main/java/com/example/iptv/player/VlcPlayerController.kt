package com.example.iptv.player

import android.content.Context
import android.net.Uri
import android.view.SurfaceView
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer

/**
 * Real libVLC-backed player controller.
 * UI must call [attachSurface] with a SurfaceView so video can render.
 */
class VlcPlayerController(
    private val context: Context,
    private val onStateChanged: (isPlaying: Boolean, isBuffering: Boolean, errorMessage: String?) -> Unit
) : PlaybackController {

    override var activeEngine: PlayerEngineType = PlayerEngineType.VLC_FALLBACK
        private set

    private var libVlc: LibVLC? = null
    private var mediaPlayer: MediaPlayer? = null
    private var currentItem: MediaItemDescriptor? = null
    private var surfaceView: SurfaceView? = null
    private var isPlayingState: Boolean = false

    val currentPositionMs: Long
        get() = mediaPlayer?.time?.coerceAtLeast(0L) ?: 0L

    val durationMs: Long
        get() {
            val length = mediaPlayer?.length ?: -1L
            return if (length <= 0L) 0L else length
        }

    private fun ensurePlayer() {
        if (libVlc != null && mediaPlayer != null) return

        val options = arrayListOf(
            // Low-RAM friendly defaults
            "--network-caching=700",
            "--live-caching=700",
            "--file-caching=700",
            "--avcodec-hw=any",
            "--skip-frames",
            "--drop-late-frames",
            "--clock-jitter=0",
            "--clock-synchro=0",
            "--http-reconnect",
            "--no-audio-time-stretch"
        )
        val vlc = LibVLC(context.applicationContext, options)
        val player = MediaPlayer(vlc)
        player.setEventListener { event ->
            when (event.type) {
                MediaPlayer.Event.Opening,
                MediaPlayer.Event.Buffering -> {
                    val buffering = event.buffering in 0f..99.9f
                    onStateChanged(isPlayingState, buffering, null)
                }
                MediaPlayer.Event.Playing -> {
                    isPlayingState = true
                    onStateChanged(true, false, null)
                }
                MediaPlayer.Event.Paused,
                MediaPlayer.Event.Stopped -> {
                    isPlayingState = false
                    onStateChanged(false, false, null)
                }
                MediaPlayer.Event.EndReached -> {
                    isPlayingState = false
                    onStateChanged(false, false, null)
                }
                MediaPlayer.Event.EncounteredError -> {
                    isPlayingState = false
                    onStateChanged(false, false, "VLC playback error")
                }
            }
        }

        libVlc = vlc
        mediaPlayer = player
    }

    fun attachSurface(view: SurfaceView) {
        surfaceView = view
        val player = mediaPlayer ?: return
        runCatching { player.vlcVout.detachViews() }
        player.vlcVout.setVideoView(view)
        player.vlcVout.attachViews()
    }

    fun detachSurface() {
        runCatching { mediaPlayer?.vlcVout?.detachViews() }
        surfaceView = null
    }

    override fun prepare(item: MediaItemDescriptor) {
        currentItem = item
        ensurePlayer()
        val player = mediaPlayer ?: run {
            onStateChanged(false, false, "VLC player init failed")
            return
        }
        val vlc = libVlc ?: return

        runCatching { player.stop() }

        val media = Media(vlc, Uri.parse(item.streamUrl))
        media.setHWDecoderEnabled(true, false)
        media.addOption(":network-caching=700")
        media.addOption(":clock-jitter=0")
        media.addOption(":clock-synchro=0")

        if (item.category.isVod() && item.resumePositionMs > 0L) {
            media.addOption(":start-time=${item.resumePositionMs / 1000L}")
        }

        player.media = media
        media.release()

        surfaceView?.let { attachSurface(it) }

        player.play()
        onStateChanged(false, true, null)
    }

    fun pause() {
        mediaPlayer?.let { if (it.isPlaying) it.pause() }
    }

    fun restartFromBeginning() {
        val player = mediaPlayer ?: return
        player.time = 0L
        player.play()
        isPlayingState = true
        onStateChanged(true, false, null)
    }

    override fun togglePlayPause() {
        val player = mediaPlayer ?: return
        if (player.isPlaying) {
            player.pause()
        } else {
            player.play()
        }
    }

    override fun switchEngine(nextEngine: PlayerEngineType) {
        activeEngine = nextEngine
        if (nextEngine == PlayerEngineType.VLC_FALLBACK) {
            currentItem?.let(::prepare)
        } else {
            runCatching { mediaPlayer?.stop() }
            isPlayingState = false
        }
    }

    override fun release() {
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.vlcVout?.detachViews()
            mediaPlayer?.setEventListener(null)
            mediaPlayer?.release()
        }
        runCatching { libVlc?.release() }
        mediaPlayer = null
        libVlc = null
        surfaceView = null
        currentItem = null
        isPlayingState = false
    }
}
