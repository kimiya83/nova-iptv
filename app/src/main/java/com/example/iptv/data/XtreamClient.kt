package com.example.iptv.data

import com.example.iptv.player.ContentSection
import com.example.iptv.player.MediaItemDescriptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

object XtreamClient {

    data class Credentials(
        val serverUrl: String,
        val username: String,
        val password: String
    ) {
        fun normalizedBase(): String = serverUrl.trim().trimEnd('/')
    }

    suspend fun fetchAll(credentials: Credentials): Result<List<MediaItemDescriptor>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val base = credentials.normalizedBase()
                require(base.startsWith("http://") || base.startsWith("https://")) {
                    "Invalid server URL"
                }
                val user = credentials.username.trim()
                val pass = credentials.password
                require(user.isNotEmpty() && pass.isNotEmpty()) { "Username/password required" }

                val live = fetchLive(base, user, pass)
                val vod = fetchVod(base, user, pass)
                val series = fetchSeries(base, user, pass)
                live + vod + series
            }
        }

    /** A series row is only a container; it has to be expanded into episodes before playing. */
    fun isSeriesEntry(item: MediaItemDescriptor): Boolean =
        item.id.startsWith("series_") && item.streamUrl.contains("/series/")

    suspend fun fetchEpisodes(series: MediaItemDescriptor): Result<List<MediaItemDescriptor>> =
        withContext(Dispatchers.IO) {
            runCatching {
                // Stored form: base/series/user/pass/seriesId.mp4
                val base = series.streamUrl.substringBeforeLast("/series/")
                val parts = series.streamUrl.substringAfterLast("/series/").split("/")
                require(parts.size == 3) { "Invalid series address" }
                val (user, pass) = parts
                val seriesId = series.id.removePrefix("series_")
                val url = apiUrl(base, user, pass, "get_series_info") +
                    "&series_id=" + URLEncoder.encode(seriesId, "UTF-8")

                val root = JSONObject(download(url))
                val seasons: List<JSONArray> = when (val node = root.opt("episodes")) {
                    is JSONObject -> node.keys().asSequence().toList()
                        .sortedBy { it.toIntOrNull() ?: Int.MAX_VALUE }
                        .mapNotNull { node.optJSONArray(it) }
                    is JSONArray -> (0 until node.length()).mapNotNull { node.optJSONArray(it) }
                    else -> emptyList()
                }

                seasons.flatMap { season ->
                    (0 until season.length()).mapNotNull { i ->
                        val obj = season.optJSONObject(i) ?: return@mapNotNull null
                        val id = obj.optString("id")
                        if (id.isBlank()) return@mapNotNull null
                        val ext = obj.optString("container_extension").ifBlank { "mp4" }
                        val name = obj.optString("title").ifBlank { "Episode ${obj.optString("episode_num")}" }
                        series.copy(
                            id = "ep_$id",
                            title = if (name.contains(series.title, true)) name else "${series.title} - $name",
                            streamUrl = "$base/series/$user/$pass/$id.$ext",
                            resumePositionMs = 0L
                        )
                    }
                }
            }
        }

    private fun download(url: String): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15000
            readTimeout = 30000
            setRequestProperty("User-Agent", "VLC/3.0.20 LibVLC/3.0.20")
        }
        return try {
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun fetchLive(base: String, user: String, pass: String): List<MediaItemDescriptor> {
        val categories = fetchCategories(base, user, pass, "get_live_categories")
        val array = getJsonArray(apiUrl(base, user, pass, "get_live_streams"))
        val items = ArrayList<MediaItemDescriptor>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val streamId = obj.optString("stream_id").ifBlank { obj.optString("id") }
            if (streamId.isBlank()) continue
            val name = obj.optString("name").ifBlank { "Channel $streamId" }
            val logo = obj.optString("stream_icon")
            val group = groupName(obj, categories, "Live")
            val ext = obj.optString("container_extension").ifBlank { "ts" }
            val streamUrl = "$base/live/$user/$pass/$streamId.$ext"
            val section = if (M3uParser.classify(name, group).let { it == ContentSection.SPORTS }) {
                ContentSection.SPORTS
            } else ContentSection.LIVE_CHANNELS
            items.add(
                MediaItemDescriptor(
                    id = "live_$streamId",
                    title = name,
                    streamUrl = streamUrl,
                    category = section,
                    groupTitle = group,
                    logoUrl = logo,
                    tvgId = obj.optString("epg_channel_id")
                )
            )
        }
        return items
    }

    private fun fetchVod(base: String, user: String, pass: String): List<MediaItemDescriptor> {
        val categories = fetchCategories(base, user, pass, "get_vod_categories")
        val array = getJsonArray(apiUrl(base, user, pass, "get_vod_streams"))
        val items = ArrayList<MediaItemDescriptor>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val streamId = obj.optString("stream_id").ifBlank { obj.optString("id") }
            if (streamId.isBlank()) continue
            val name = obj.optString("name").ifBlank { "Movie $streamId" }
            val logo = obj.optString("stream_icon")
            val group = groupName(obj, categories, "Movies")
            val ext = obj.optString("container_extension").ifBlank { "mp4" }
            val streamUrl = "$base/movie/$user/$pass/$streamId.$ext"
            items.add(
                MediaItemDescriptor(
                    id = "vod_$streamId",
                    title = name,
                    streamUrl = streamUrl,
                    category = ContentSection.MOVIES,
                    groupTitle = group,
                    logoUrl = logo
                )
            )
        }
        return items
    }

    private fun fetchSeries(base: String, user: String, pass: String): List<MediaItemDescriptor> {
        val categories = fetchCategories(base, user, pass, "get_series_categories")
        val array = runCatching { getJsonArray(apiUrl(base, user, pass, "get_series")) }
            .getOrDefault(JSONArray())
        val items = ArrayList<MediaItemDescriptor>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val seriesId = obj.optString("series_id").ifBlank { obj.optString("id") }
            if (seriesId.isBlank()) continue
            val name = obj.optString("name").ifBlank { "Series $seriesId" }
            val logo = obj.optString("cover").ifBlank { obj.optString("stream_icon") }
            val group = groupName(obj, categories, "Series")
            // Prefer first episode stream when available via get_series_info is heavy;
            // use series play path as placeholder playable entry for list browsing.
            val streamUrl = "$base/series/$user/$pass/$seriesId.mp4"
            items.add(
                MediaItemDescriptor(
                    id = "series_$seriesId",
                    title = name,
                    streamUrl = streamUrl,
                    category = ContentSection.SERIES,
                    groupTitle = group,
                    logoUrl = logo
                )
            )
        }
        return items
    }

    /** Stream lists usually carry only category_id; the names come from a separate call. */
    private fun fetchCategories(base: String, user: String, pass: String, action: String): Map<String, String> =
        runCatching {
            val array = getJsonArray(apiUrl(base, user, pass, action))
            (0 until array.length()).mapNotNull { array.optJSONObject(it) }
                .associate { it.optString("category_id") to it.optString("category_name") }
        }.getOrDefault(emptyMap())

    private fun groupName(obj: JSONObject, categories: Map<String, String>, fallback: String): String =
        categories[obj.optString("category_id")]?.takeIf { it.isNotBlank() }
            ?: obj.optString("category_name").ifBlank { fallback }

    private fun apiUrl(base: String, user: String, pass: String, action: String): String {
        val u = URLEncoder.encode(user, "UTF-8")
        val p = URLEncoder.encode(pass, "UTF-8")
        return "$base/player_api.php?username=$u&password=$p&action=$action"
    }

    private fun getJsonArray(url: String): JSONArray {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15000
            readTimeout = 30000
            requestMethod = "GET"
            setRequestProperty("User-Agent", "VLC/3.0.20 LibVLC/3.0.20")
        }
        return conn.inputStream.bufferedReader().use { reader ->
            val body = reader.readText()
            when {
                body.trimStart().startsWith("[") -> JSONArray(body)
                else -> JSONArray()
            }
        }.also { conn.disconnect() }
    }
}
