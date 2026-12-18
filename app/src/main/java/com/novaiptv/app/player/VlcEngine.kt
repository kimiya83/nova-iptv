package com.novaiptv.app.player

import android.content.Context
import android.net.Uri
import android.util.Log
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer

data class PlaySource(val url: String, val label: String)

object VlcEngine {

    private const val TAG = "NOVA_VLC"

    private var libVlc: LibVLC? = null
    private var player: MediaPlayer? = null

    private val options = arrayListOf(
        "-vvv",
        "--network-caching=3000",
        "--live-caching=3000",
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

    fun play(context: Context, url: String, hardware: Boolean = true) {
        val p = player(context)
        val media = Media(lib(context), Uri.parse(url)).apply {
            setHWDecoderEnabled(hardware, false)
            addOption(":http-user-agent=VLC/3.0.20 LibVLC/3.0.20")
        }
        Log.d(TAG, "play hw=$hardware url=$url")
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
