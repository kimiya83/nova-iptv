package com.nova.iptv

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

class ChannelRepository(private val context: Context, private val prefs: Prefs) {

    /** Loads the playlist from the saved URL (with offline cache), or from the bundled sample. */
    suspend fun load(): List<IptvChannel> = withContext(Dispatchers.IO) {
        val url = prefs.playlistUrl
        val text = if (url.isNullOrBlank()) {
            context.assets.open("channels.m3u").bufferedReader().use { it.readText() }
        } else {
            val cache = File(context.filesDir, "playlist_${url.hashCode()}.m3u")
            try {
                download(url).also { cache.writeText(it) }
            } catch (e: IOException) {
                if (cache.exists()) cache.readText() else throw e
            }
        }
        M3uParser.parse(text)
    }

    private fun download(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 10_000
            c.readTimeout = 25_000
            c.instanceFollowRedirects = true
            c.setRequestProperty("User-Agent", "VLC/3.0 NovaIptv")
            if (c.responseCode !in 200..299) throw IOException("HTTP ${c.responseCode}")
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally {
            c.disconnect()
        }
    }
}
