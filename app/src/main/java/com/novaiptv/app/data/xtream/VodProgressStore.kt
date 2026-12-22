package com.novaiptv.app.data.xtream

import android.content.Context

/** موقعیت آخرین پخش هر فیلم/قسمت (میلی‌ثانیه). در حافظهٔ خصوصی برنامه نگه داشته می‌شود. */
class VodProgressStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("vod_progress", Context.MODE_PRIVATE)

    fun get(key: String): Long = try {
        prefs.getLong(key, 0L)
    } catch (e: Exception) {
        0L
    }

    /** اگر به پایان نزدیک است یا خیلی اول است، ذخیره نمی‌شود (و مورد قبلی پاک می‌شود). */
    fun save(key: String, positionMs: Long, durationMs: Long) {
        try {
            val finished = durationMs > 0L && positionMs >= durationMs * 95 / 100
            if (positionMs < MIN_SAVE_MS || finished) {
                prefs.edit().remove(key).apply()
            } else {
                prefs.edit().putLong(key, positionMs).apply()
            }
        } catch (e: Exception) {
            // ignore
        }
    }

    fun clear(key: String) {
        try {
            prefs.edit().remove(key).apply()
        } catch (e: Exception) {
            // ignore
        }
    }

    fun clearPlaylist(playlistId: String) {
        try {
            val editor = prefs.edit()
            prefs.all.keys.filter { it.startsWith("$playlistId|") }.forEach { editor.remove(it) }
            editor.apply()
        } catch (e: Exception) {
            // ignore
        }
    }

    private companion object {
        const val MIN_SAVE_MS = 10_000L
    }
}
