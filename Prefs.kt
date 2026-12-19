package com.nova.iptv

import android.content.Context

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("nova_iptv", Context.MODE_PRIVATE)

    var playlistUrl: String?
        get() = sp.getString("playlist_url", null)
        set(value) = sp.edit().putString("playlist_url", value).apply()

    var lastChannelUrl: String?
        get() = sp.getString("last_channel_url", null)
        set(value) = sp.edit().putString("last_channel_url", value).apply()

    var engine: String
        get() = sp.getString("engine", "VLC") ?: "VLC"
        set(value) = sp.edit().putString("engine", value).apply()
}
