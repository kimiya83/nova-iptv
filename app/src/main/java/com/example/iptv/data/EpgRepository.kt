package com.example.iptv.data

import android.content.Context
import com.example.iptv.player.MediaItemDescriptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.zip.GZIPInputStream

data class EpgProgram(
    val title: String,
    val startMs: Long,
    val endMs: Long
)

data class NowNext(
    val now: EpgProgram?,
    val next: EpgProgram?
)

/**
 * Lightweight XMLTV loader.
 * Matches programmes by tvg-id first, then by channel name.
 */
class EpgRepository(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("iptv_epg_store", Context.MODE_PRIVATE)

    @Volatile
    private var programsByChannel: Map<String, List<EpgProgram>> = emptyMap()

    fun nowNextFor(item: MediaItemDescriptor, nowMs: Long = System.currentTimeMillis()): NowNext {
        val keys = buildList {
            if (item.tvgId.isNotBlank()) add(normalizeKey(item.tvgId))
            add(normalizeKey(item.title))
            if (item.groupTitle.isNotBlank()) add(normalizeKey("${item.groupTitle}|${item.title}"))
        }
        val list = keys.firstNotNullOfOrNull { programsByChannel[it] } ?: return NowNext(null, null)
        val now = list.firstOrNull { nowMs in it.startMs until it.endMs }
        val next = list.firstOrNull { it.startMs >= nowMs }
            ?: list.firstOrNull { it.startMs > (now?.startMs ?: -1L) }
        return NowNext(now = now, next = next)
    }

    fun hasData(): Boolean = programsByChannel.isNotEmpty()

    suspend fun loadFromUrl(url: String, force: Boolean = false): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = url.trim()
            require(trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                "Invalid EPG URL"
            }
            val cacheKey = "epg_$trimmed"
            val cachedAt = prefs.getLong("${cacheKey}_at", 0L)
            if (!force && cachedAt > 0L && System.currentTimeMillis() - cachedAt < TTL_MS) {
                val cached = prefs.getString(cacheKey, null)
                if (!cached.isNullOrBlank()) {
                    programsByChannel = deserialize(cached)
                    return@runCatching programsByChannel.size
                }
            }

            val body = downloadText(trimmed)
            val parsed = parseXmltv(body)
            programsByChannel = parsed
            prefs.edit()
                .putString(cacheKey, serialize(parsed))
                .putLong("${cacheKey}_at", System.currentTimeMillis())
                .apply()
            parsed.size
        }
    }

    fun clearMemory() {
        programsByChannel = emptyMap()
    }

    private fun downloadText(urlString: String): String {
        val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 60_000
            setRequestProperty("User-Agent", "Mozilla/5.0 IPTV-TV")
            setRequestProperty("Accept-Encoding", "gzip")
            instanceFollowRedirects = true
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) error("EPG HTTP $code")
            var input = BufferedInputStream(connection.inputStream)
            val encoding = connection.contentEncoding?.lowercase(Locale.US).orEmpty()
            if (encoding.contains("gzip") || urlString.endsWith(".gz")) {
                input = BufferedInputStream(GZIPInputStream(input))
            }
            return BufferedReader(InputStreamReader(input, Charsets.UTF_8)).use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private fun parseXmltv(xml: String): Map<String, List<EpgProgram>> {
        val map = LinkedHashMap<String, MutableList<EpgProgram>>()
        // Very small/simple scanner for <programme ...> ... </programme>
        val programmeRegex = Regex(
            """<programme\s+([^>]+)>(.*?)</programme>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )
        val attrRegex = Regex("""([a-zA-Z-]+)="([^"]*)"""")
        val titleRegex = Regex("""<title[^>]*>(.*?)</title>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))

        for (match in programmeRegex.findAll(xml)) {
            val attrs = match.groupValues[1]
            val body = match.groupValues[2]
            var channel = ""
            var start = ""
            var stop = ""
            for (a in attrRegex.findAll(attrs)) {
                when (a.groupValues[1].lowercase(Locale.US)) {
                    "channel" -> channel = a.groupValues[2]
                    "start" -> start = a.groupValues[2]
                    "stop" -> stop = a.groupValues[2]
                }
            }
            if (channel.isBlank() || start.isBlank() || stop.isBlank()) continue
            val startMs = parseXmltvTime(start) ?: continue
            val endMs = parseXmltvTime(stop) ?: continue
            if (endMs <= startMs) continue
            val title = titleRegex.find(body)?.groupValues?.getOrNull(1)
                ?.replace(Regex("<[^>]+>"), "")
                ?.trim()
                .orEmpty()
                .ifBlank { "Program" }
            val key = normalizeKey(channel)
            map.getOrPut(key) { mutableListOf() }.add(
                EpgProgram(title = decodeXml(title), startMs = startMs, endMs = endMs)
            )
        }
        // sort each channel timeline
        map.values.forEach { list -> list.sortBy { it.startMs } }
        return map
    }

    private fun parseXmltvTime(value: String): Long? {
        // Formats like 20261222183000 +0000 or 20261222183000
        val cleaned = value.trim()
        val core = cleaned.take(14)
        if (core.length < 14) return null
        return runCatching {
            val sdf = SimpleDateFormat("yyyyMMddHHmmss", Locale.US)
            // If timezone present, apply; else assume UTC
            val tzPart = cleaned.drop(14).trim()
            sdf.timeZone = when {
                tzPart.startsWith("+") || tzPart.startsWith("-") -> {
                    val sign = tzPart[0]
                    val hh = tzPart.substring(1, 3).toIntOrNull() ?: 0
                    val mm = if (tzPart.length >= 5) tzPart.substring(3, 5).toIntOrNull() ?: 0 else 0
                    val custom = TimeZone.getTimeZone("GMT$sign%02d:%02d".format(hh, mm))
                    custom
                }
                else -> TimeZone.getTimeZone("UTC")
            }
            sdf.parse(core)?.time
        }.getOrNull()
    }

    private fun normalizeKey(value: String): String =
        value.trim().lowercase(Locale.US).replace(Regex("\\s+"), " ")

    private fun decodeXml(value: String): String =
        value.replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")

    private fun serialize(map: Map<String, List<EpgProgram>>): String {
        // Keep cache small: only near/now window would be ideal; store compact lines
        val sb = StringBuilder()
        val nowMs = System.currentTimeMillis()
        map.forEach { (key, list) ->
            // limit programmes per channel for memory, skipping the ones already over
            list.filter { it.endMs > nowMs }.take(40).forEach { p ->
                sb.append(key).append('\t')
                    .append(p.startMs).append('\t')
                    .append(p.endMs).append('\t')
                    .append(p.title.replace('\t', ' ').replace('\n', ' '))
                    .append('\n')
            }
        }
        return sb.toString()
    }

    private fun deserialize(raw: String): Map<String, List<EpgProgram>> {
        val map = LinkedHashMap<String, MutableList<EpgProgram>>()
        raw.lineSequence().forEach { line ->
            val parts = line.split('\t')
            if (parts.size < 4) return@forEach
            val key = parts[0]
            val start = parts[1].toLongOrNull() ?: return@forEach
            val end = parts[2].toLongOrNull() ?: return@forEach
            val title = parts.subList(3, parts.size).joinToString("\t")
            map.getOrPut(key) { mutableListOf() }.add(EpgProgram(title, start, end))
        }
        map.values.forEach { it.sortBy { p -> p.startMs } }
        return map
    }

    companion object {
        private const val TTL_MS = 6L * 60L * 60L * 1000L
    }
}
