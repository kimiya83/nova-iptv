package com.novaiptv.app.player

import android.content.Context
import android.net.Uri
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer

data class PlaySource(val url: String, val label: String)

enum class DecodeMode(
    val label: String,
    val hardware: Boolean,
    val textureView: Boolean
) {
    HW("HW", true, false),
    HW_TEXTURE("HW+Texture", true, true),
    SW("SW", false, false)
}

object VlcEngine {

    private const val PREFS = "player_prefs"
    private const val KEY_MODE = "decode_mode"

    private var libVlc: LibVLC? = null
    private var player: MediaPlayer? = null

    private val options = arrayListOf(
        "--network-caching=1200",
        "--live-caching=1200",
        "--file-caching=1000",
        "--clock-jitter=0",
        "--clock-synchro=0",
        "--drop-late-frames",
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

    fun mode(context: Context): DecodeMode {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val all = DecodeMode.values()
        val i = prefs.getInt(KEY_MODE, 0)
        return if (i in all.indices) all[i] else DecodeMode.HW
    }

    fun setMode(context: Context, mode: DecodeMode) {
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_MODE, mode.ordinal)
            .apply()
    }

    fun play(context: Context, url: String) {
        val p = player(context)
        val media = Media(lib(context), Uri.parse(url))
        media.setHWDecoderEnabled(mode(context).hardware, false)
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
