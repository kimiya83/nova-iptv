package com.novaiptv.app.player

import android.content.Context

/** موتور پخش: Exo یا یکی از حالت‌های VLC. */
enum class PlayerBackend(val label: String, val decode: DecodeMode?) {
    EXO("Exo", null),
    VLC_HW("VLC HW", DecodeMode.HW),
    VLC_HW_TEXTURE("VLC HW+Texture", DecodeMode.HW_TEXTURE),
    VLC_SW("VLC SW", DecodeMode.SW);

    companion object {
        fun fromDecode(mode: DecodeMode): PlayerBackend = when (mode) {
            DecodeMode.HW -> VLC_HW
            DecodeMode.HW_TEXTURE -> VLC_HW_TEXTURE
            DecodeMode.SW -> VLC_SW
        }
    }
}

object PlayerPrefs {

    private const val PREFS = "player_prefs"
    private const val KEY_BACKEND = "backend"

    /** پیش‌فرض Exo است. */
    fun getBackend(context: Context): PlayerBackend {
        return try {
            val prefs = context.applicationContext
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val all = PlayerBackend.values()
            val i = prefs.getInt(KEY_BACKEND, 0)
            if (i in all.indices) all[i] else PlayerBackend.EXO
        } catch (e: Exception) {
            PlayerBackend.EXO
        }
    }

    fun setBackend(context: Context, backend: PlayerBackend) {
        try {
            context.applicationContext
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putInt(KEY_BACKEND, backend.ordinal)
                .apply()
        } catch (e: Exception) {
            // ignore
        }
    }
}
