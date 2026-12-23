package com.example.iptv.data

import android.content.Context
import androidx.compose.runtime.mutableStateMapOf
import com.example.iptv.player.MediaItemDescriptor

class QualitySelectionStore(context: Context) {
    private val prefs = context.getSharedPreferences("nova_quality_choices", Context.MODE_PRIVATE)
    private val choices = mutableStateMapOf<String, String>().apply {
        prefs.all.forEach { (key, value) -> if (value is String) put(key, value) }
    }

    fun selected(groupKey: String, variants: List<MediaItemDescriptor>): MediaItemDescriptor? {
        val url = choices[groupKey] ?: return null
        return variants.firstOrNull { it.streamUrl == url }
    }

    fun save(groupKey: String, item: MediaItemDescriptor) {
        choices[groupKey] = item.streamUrl
        prefs.edit().putString(groupKey, item.streamUrl).apply()
    }
}
