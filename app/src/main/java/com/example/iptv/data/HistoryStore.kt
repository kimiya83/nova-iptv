package com.example.iptv.data

import android.content.Context
import com.example.iptv.player.ContentSection
import com.example.iptv.player.MediaItemDescriptor
import org.json.JSONArray
import org.json.JSONObject

/** Keeps recently played streams (max 40). */
class HistoryStore(context: Context) {
    private val prefs = context.getSharedPreferences("iptv_history", Context.MODE_PRIVATE)

    fun record(item: MediaItemDescriptor) {
        val existing = load()
        val filtered = existing.filterNot { entry ->
            entry.id == item.id && entry.streamUrl == item.streamUrl
        }
        val next = ArrayList<MediaItemDescriptor>(filtered.size + 1)
        next.add(item.copy(resumePositionMs = 0L))
        next.addAll(filtered)
        save(next.take(40))
    }

    fun load(): List<MediaItemDescriptor> {
        val raw = prefs.getString(KEY, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            val out = ArrayList<MediaItemDescriptor>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val rawCat = o.optString("category", ContentSection.LIVE_CHANNELS.name)
                val cat = when (rawCat) {
                    "MOVIES_SERIES" -> ContentSection.MOVIES
                    else -> runCatching { ContentSection.valueOf(rawCat) }
                        .getOrDefault(ContentSection.LIVE_CHANNELS)
                }
                out.add(
                    MediaItemDescriptor(
                        id = o.optString("id"),
                        title = o.optString("title"),
                        streamUrl = o.optString("url"),
                        category = cat,
                        groupTitle = o.optString("group"),
                        logoUrl = o.optString("logo"),
                        tvgId = o.optString("tvg")
                    )
                )
            }
            out
        }.getOrDefault(emptyList())
    }

    fun clear() {
        prefs.edit().remove(KEY).apply()
    }

    private fun save(items: List<MediaItemDescriptor>) {
        val arr = JSONArray()
        for (item in items) {
            arr.put(
                JSONObject()
                    .put("id", item.id)
                    .put("title", item.title)
                    .put("url", item.streamUrl)
                    .put("category", item.category.name)
                    .put("group", item.groupTitle)
                    .put("logo", item.logoUrl)
                    .put("tvg", item.tvgId)
            )
        }
        prefs.edit().putString(KEY, arr.toString()).apply()
    }

    companion object {
        private const val KEY = "recent_items"
    }
}
