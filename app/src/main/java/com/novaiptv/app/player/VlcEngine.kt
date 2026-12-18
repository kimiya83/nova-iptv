package com.novaiptv.app.player

import android.content.Context
import android.net.Uri
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer

data class PlaySource(val url: String, val label: String)

object VlcEngine {

    private var libVlc: LibVLC? = null
    private var player: MediaPlayer? = null

    private val options = arrayListOf(
        "--network-caching=1200",
        "--live-caching=1200",
        "--file-caching=1000",
        "--clock-jitter=0",
        "--clock-synchro=0",
        "--drop-late-frames",
        "--skip-frames",
        "--avcodec-hw=any",
        "--http-reconnect",
        "--rtsp-tcp",
        "--no-stats",
        "--no-osd",
        "--no-snapshot-preview",
        "--no-sub-autodetect-file"
    )

    private fun lib(context: Context): LibVLC =
        libVlc ?: LibVLC(context.applicationContext, options).also { libVlc = it }

    fun player(context: Context): MediaPlayer =
        player ?: MediaPlayer(lib(context)).also { player = it }

    fun play(context: Context, url: String) {
        val p = player(context)
        val media = Media(lib(context), Uri.parse(url))
        media.setHWDecoderEnabled(true, false)
        p.media = media
        media.release()
        p.play()
    }

    fun stop() {
        player?.stop()
    }

    fun release() {
        player?.release()
        libVlc?.release()
        player = null
        libVlc = null
    }
}
