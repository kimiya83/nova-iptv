package com.example.iptv.data

import android.content.Context
import com.example.iptv.player.MediaItemDescriptor
import com.example.iptv.player.isVod

class WatchProgressStore(context: Context) {
    private val prefs = context.getSharedPreferences("iptv_watch_progress", Context.MODE_PRIVATE)

    fun saveProgress(item: MediaItemDescriptor, positionMs: Long, durationMs: Long = 0L) {
        if (!item.category.isVod()) return
        if (positionMs < 5_000L) return
        val nearEnd = durationMs > 0L && positionMs >= (durationMs - 10_000L)
        val editor = prefs.edit()
        if (nearEnd) editor.remove(keyFor(item)) else editor.putLong(keyFor(item), positionMs)
        editor.apply()
    }

    fun getProgress(item: MediaItemDescriptor): Long {
        if (!item.category.isVod()) return 0L
        return prefs.getLong(keyFor(item), 0L).coerceAtLeast(0L)
    }

    fun clearProgress(item: MediaItemDescriptor) {
        prefs.edit().remove(keyFor(item)).apply()
    }

    private fun keyFor(item: MediaItemDescriptor): String =
        "${item.id}_${item.streamUrl.hashCode()}"
}
