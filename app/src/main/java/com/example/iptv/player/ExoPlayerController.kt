package com.example.iptv.player

import android.content.Context
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer

class ExoPlayerController(
    private val context: Context,
    private val onStateChanged: (isPlaying: Boolean, isBuffering: Boolean, errorMessage: String?) -> Unit
) : PlaybackController {

    override var activeEngine: PlayerEngineType = PlayerEngineType.EXO_PLAYER
        private set

    private var exoPlayer: ExoPlayer? = null
    private var currentItem: MediaItemDescriptor? = null

    val player: Player?
        get() = exoPlayer

    val currentPositionMs: Long
        get() = exoPlayer?.currentPosition?.coerceAtLeast(0L) ?: 0L

    val durationMs: Long
        get() {
            val dur = exoPlayer?.duration ?: C.TIME_UNSET
            return if (dur == C.TIME_UNSET || dur < 0L) 0L else dur
        }

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            val buffering = exoPlayer?.playbackState == Player.STATE_BUFFERING
            onStateChanged(isPlaying, buffering, null)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val buffering = playbackState == Player.STATE_BUFFERING
            val playing = exoPlayer?.isPlaying == true
            onStateChanged(playing, buffering, null)
        }

        override fun onPlayerError(error: PlaybackException) {
            val msg = error.errorCodeName.ifBlank { error.message ?: "Playback error" }
            onStateChanged(false, false, msg)
        }
    }

    override fun prepare(item: MediaItemDescriptor) {
        currentItem = item
        activeEngine = PlayerEngineType.EXO_PLAYER

        val playerInstance = exoPlayer ?: ExoPlayer.Builder(context).build().also { created ->
            created.addListener(listener)
            created.playWhenReady = true
            exoPlayer = created
        }

        val mediaItem = MediaItem.fromUri(item.streamUrl)
        playerInstance.setMediaItem(mediaItem)
        if (item.category.isVod() && item.resumePositionMs > 0L) {
            playerInstance.seekTo(item.resumePositionMs)
        }
        playerInstance.prepare()
        playerInstance.play()
        onStateChanged(false, true, null)
    }

    fun pause() {
        exoPlayer?.pause()
    }

    fun restartFromBeginning() {
        val item = currentItem ?: return
        val resetItem = item.copy(resumePositionMs = 0L)
        currentItem = resetItem
        if (activeEngine == PlayerEngineType.EXO_PLAYER) {
            val playerInstance = exoPlayer ?: return
            playerInstance.seekTo(0L)
            playerInstance.play()
            onStateChanged(true, false, null)
        }
    }

    override fun togglePlayPause() {
        val current = exoPlayer ?: return
        if (current.isPlaying) {
            current.pause()
        } else {
            current.play()
        }
    }

    override fun switchEngine(nextEngine: PlayerEngineType) {
        activeEngine = nextEngine
        if (nextEngine == PlayerEngineType.EXO_PLAYER) {
            currentItem?.let(::prepare)
        } else {
            exoPlayer?.pause()
        }
    }

    override fun release() {
        exoPlayer?.removeListener(listener)
        exoPlayer?.release()
        exoPlayer = null
    }
}
