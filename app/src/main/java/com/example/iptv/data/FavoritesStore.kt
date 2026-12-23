package com.example.iptv.data

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import com.example.iptv.player.MediaItemDescriptor

/** Persists favorite streams across app restarts and playlist refreshes. */
class FavoritesStore(context: Context) {
    private val prefs = context.getSharedPreferences("iptv_favorites", Context.MODE_PRIVATE)
    private val favoriteKeys = mutableStateListOf<String>().apply {
        addAll(prefs.getStringSet(KEYS, emptySet()).orEmpty())
    }

    fun isFavorite(item: MediaItemDescriptor): Boolean = keyFor(item) in favoriteKeys

    fun toggle(item: MediaItemDescriptor) {
        val key = keyFor(item)
        if (key in favoriteKeys) favoriteKeys.remove(key) else favoriteKeys.add(key)
        prefs.edit().putStringSet(KEYS, favoriteKeys.toSet()).apply()
    }

    fun filter(items: List<MediaItemDescriptor>): List<MediaItemDescriptor> =
        items.filter { isFavorite(it) }

    private fun keyFor(item: MediaItemDescriptor): String =
        "${item.id}_${item.streamUrl.hashCode()}"

    private companion object { const val KEYS = "favorite_stream_keys" }
}
