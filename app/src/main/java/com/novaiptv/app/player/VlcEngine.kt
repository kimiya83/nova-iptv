package com.novaiptv.app.player

import com.novaiptv.app.data.NovaUserAgent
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

    private fun buildOptions(context: Context): ArrayList<String> {
        val caching = PlayerSettings.bufferProfile(context).vlcCachingMs
        return arrayListOf(
            "--network-caching=$caching",
            "--live-caching=$caching",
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
    }

    private fun lib(context: Context): LibVLC =
        libVlc ?: LibVLC(context.applicationContext, buildOptions(context)).also { libVlc = it }

    fun player(context: Context): MediaPlayer =
        player ?: MediaPlayer(lib(context)).also { player = it }

    fun mode(context: Context): DecodeMode {
        return try {
            val prefs = context.applicationContext
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val all = DecodeMode.values()
            val i = prefs.getInt(KEY_MODE, 0)
            if (i in all.indices) all[i] else DecodeMode.HW
        } catch (e: Exception) {
            DecodeMode.HW
        }
    }

    fun setMode(context: Context, mode: DecodeMode) {
        try {
            context.applicationContext
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putInt(KEY_MODE, mode.ordinal)
                .apply()
        } catch (e: Exception) {
            // ignore
        }
    }

    /** true اگر پخش شروع شد؛ خطای LibVLC باعث کرش نمی‌شود. */
    fun play(context: Context, url: String, startMs: Long = 0L): Boolean {
        return try {
            val p = player(context)
            val media = Media(lib(context), Uri.parse(url))
            try {
                media.setHWDecoderEnabled(mode(context).hardware, false)
                media.addOption(":http-user-agent=${NovaUserAgent.value}")
                if (startMs > 0L) media.addOption(":start-time=${startMs / 1000}")
                p.media = media
            } finally {
                media.release()
            }
            p.play()
            true
        } catch (e: Throwable) {
            false
        }
    }

    fun positionMs(): Long = try {
        player?.time ?: 0L
    } catch (e: Throwable) {
        0L
    }

    fun durationMs(): Long = try {
        val l = player?.length ?: 0L
        if (l < 0L) 0L else l
    } catch (e: Throwable) {
        0L
    }

    fun seekTo(ms: Long) {
        try {
            player?.time = ms.coerceAtLeast(0L)
        } catch (e: Throwable) {
            // ignore
        }
    }

    fun setPaused(paused: Boolean) {
        try {
            val p = player ?: return
            if (paused) {
                if (p.isPlaying) p.pause()
            } else {
                if (!p.isPlaying) p.play()
            }
        } catch (e: Throwable) {
            // ignore
        }
    }

    fun stop() {
        try {
            player?.stop()
        } catch (e: Throwable) {
            // ignore
        }
    }

    fun release() {
        try {
            player?.release()
        } catch (e: Throwable) {
        }
        try {
            libVlc?.release()
        } catch (e: Throwable) {
        }
        player = null
        libVlc = null
    }
}
