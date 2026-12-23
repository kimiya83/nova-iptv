package com.example.iptv.data

import com.example.iptv.player.ContentSection
import com.example.iptv.player.MediaItemDescriptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

object M3uParser {

    data class ParseResult(
        val items: List<MediaItemDescriptor>,
        val epgUrl: String = ""
    )

    fun parseText(content: String): List<MediaItemDescriptor> = parse(content)

    fun parse(content: String): List<MediaItemDescriptor> = parseWithMeta(content).items

    fun parseWithMeta(content: String): ParseResult {
        val lines = content.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        val items = ArrayList<MediaItemDescriptor>()
        val epgUrl = extractEpgUrl(content).orEmpty()
        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            if (!line.startsWith("#EXTINF", ignoreCase = true)) {
                i++
                continue
            }

            // Lines such as #EXTVLCOPT or #EXTGRP may sit between #EXTINF and the address.
            var next = i + 1
            var extGroup = ""
            while (next < lines.size && lines[next].startsWith("#") &&
                !lines[next].startsWith("#EXTINF", ignoreCase = true)
            ) {
                if (lines[next].startsWith("#EXTGRP:", ignoreCase = true)) {
                    extGroup = lines[next].substringAfter(":").trim()
                }
                next++
            }
            val url = lines.getOrNull(next)?.takeIf { !it.startsWith("#") }.orEmpty()
            if (url.isBlank()) {
                i = next
                continue
            }

            val title = extractTitle(line)
            val attrs = parseAttrs(line)
            val group = attrs["group-title"].orEmpty().ifBlank { extGroup }
            items.add(
                MediaItemDescriptor(
                    id = UUID.nameUUIDFromBytes((title + url).toByteArray()).toString(),
                    title = title,
                    streamUrl = url,
                    category = classify(title, group, url),
                    groupTitle = group,
                    logoUrl = attrs["tvg-logo"].orEmpty(),
                    tvgId = attrs["tvg-id"].orEmpty()
                )
            )
            i = next + 1
        }
        return ParseResult(items = items, epgUrl = epgUrl)
    }

    fun extractEpgUrl(content: String): String? {
        val header = content.lineSequence().firstOrNull {
            it.trimStart().startsWith("#EXTM3U", ignoreCase = true)
        } ?: return null
        val attrs = parseAttrs(header)
        return attrs["url-tvg"]?.takeIf { it.isNotBlank() }
            ?: attrs["x-tvg-url"]?.takeIf { it.isNotBlank() }
            ?: attrs["tvg-url"]?.takeIf { it.isNotBlank() }
    }

    suspend fun fetchFromUrlWithMeta(url: String): Result<ParseResult> = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL(url.trim()).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15000
                readTimeout = 30000
                requestMethod = "GET"
                setRequestProperty("User-Agent", "VLC/3.0.20 LibVLC/3.0.20")
                instanceFollowRedirects = true
            }
            try {
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                parseWithMeta(body)
            } finally {
                conn.disconnect()
            }
        }
    }

    /** The title follows the first comma that is not inside a quoted attribute. */
    private fun extractTitle(line: String): String {
        var quoted = false
        for (index in line.indices) {
            val c = line[index]
            if (c == '"') quoted = !quoted
            if (c == ',' && !quoted) {
                return line.substring(index + 1).trim().ifBlank { "Channel" }
            }
        }
        return line.substringAfterLast(",", "").trim().ifBlank { "Channel" }
    }

    private fun parseAttrs(line: String): Map<String, String> {
        val result = linkedMapOf<String, String>()
        val regex = Regex("""([a-zA-Z0-9\-]+)="([^"]*)"""")
        regex.findAll(line).forEach { m ->
            result[m.groupValues[1].lowercase()] = m.groupValues[2]
        }
        return result
    }

    fun classify(title: String, group: String, url: String = ""): ContentSection {
        val blob = "$title $group $url".lowercase()
        if (isSports(blob)) return ContentSection.SPORTS
        if (isSeries(blob)) return ContentSection.SERIES
        if (isMovie(blob)) return ContentSection.MOVIES
        if (listOf("/movie/", "/series/", "vod", "cinema").any { it in blob }) {
            return if (isSeries(blob)) ContentSection.SERIES else ContentSection.MOVIES
        }
        return ContentSection.LIVE_CHANNELS
    }

    private fun isSports(blob: String): Boolean {
        val keys = listOf("sport", "sports", "football", "soccer", "nba", "nfl", "ufc", "boxing", "tennis", "ورزش", "فوتبال")
        return keys.any { it in blob }
    }

    private fun isSeries(blob: String): Boolean {
        val keys = listOf(
            "series", "сериал", "season", "episode",
            "فصل", "قسمت", "سریال", "tv show", "tvshow"
        )
        if (keys.any { it in blob }) return true
        if (Regex("""(?<![a-z0-9])s\d{1,2}[\s._-]*e\d{1,3}(?![a-z0-9])""", RegexOption.IGNORE_CASE).containsMatchIn(blob)) return true
        if (Regex("""\bseason\s*\d+""", RegexOption.IGNORE_CASE).containsMatchIn(blob)) return true
        return false
    }

    private fun isMovie(blob: String): Boolean {
        val keys = listOf("movie", "movies", "cinema", "film", "vod", "سینما", "فیلم")
        return keys.any { it in blob }
    }
}
