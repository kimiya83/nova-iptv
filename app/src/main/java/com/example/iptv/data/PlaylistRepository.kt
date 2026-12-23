package com.example.iptv.data

import android.content.Context
import com.example.iptv.player.ContentSection
import com.example.iptv.player.MediaItemDescriptor
import org.json.JSONArray
import org.json.JSONObject

class PlaylistRepository(context: Context) {
    private val prefs = context.getSharedPreferences("iptv_playlist_store", Context.MODE_PRIVATE)

    fun getSavedSource(): String = prefs.getString(KEY_SOURCE, "") ?: ""

    fun getSavedItems(): List<MediaItemDescriptor> {
        val rawJson = prefs.getString(KEY_ITEMS_JSON, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(rawJson)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        MediaItemDescriptor(
                            id = obj.optString("id", "item_$i"),
                            title = obj.optString("title", ""),
                            streamUrl = obj.optString("streamUrl", ""),
                            category = runCatching {
                                val raw = obj.optString("category")
                                when (raw) {
                                    "MOVIES_SERIES" -> ContentSection.MOVIES
                                    else -> ContentSection.valueOf(raw)
                                }
                            }.getOrDefault(ContentSection.LIVE_CHANNELS),
                            groupTitle = obj.optString("groupTitle", ""),
                            logoUrl = obj.optString("logoUrl", ""),
                            tvgId = obj.optString("tvgId", ""),
                            resumePositionMs = obj.optLong("resumePositionMs", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun getSavedEpgUrl(): String = prefs.getString(KEY_EPG_URL, "") ?: ""

    /** Pass epgUrl = null to keep the stored guide address (e.g. after reordering). */
    fun savePlaylist(sourceLabel: String, items: List<MediaItemDescriptor>, epgUrl: String? = null) {
        val array = JSONArray()
        items.forEach { item ->
            val obj = JSONObject().apply {
                put("id", item.id)
                put("title", item.title)
                put("streamUrl", item.streamUrl)
                put("category", item.category.name)
                put("groupTitle", item.groupTitle)
                put("logoUrl", item.logoUrl)
                put("tvgId", item.tvgId)
                put("resumePositionMs", item.resumePositionMs)
            }
            array.put(obj)
        }
        val editor = prefs.edit()
            .putString(KEY_SOURCE, sourceLabel)
            .putString(KEY_ITEMS_JSON, array.toString())
        if (epgUrl != null) editor.putString(KEY_EPG_URL, epgUrl)
        editor.apply()
    }

    fun clear() {
        prefs.edit().clear().apply()
    }

    companion object {
        private const val KEY_EPG_URL = "playlist_epg_url"
        private const val KEY_SOURCE = "playlist_source"
        private const val KEY_ITEMS_JSON = "playlist_items_json"
    }
}
