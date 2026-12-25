package com.novaiptv.app.data.epg

import com.novaiptv.app.data.Channel

data class EpgProgram(
    val start: Long,
    val stop: Long,
    val title: String,
    val desc: String = ""
)

data class NowNext(val now: EpgProgram?, val next: EpgProgram?)

/** برنامه‌های هر کانال (فقط کانال‌های لیست و فقط بازهٔ زمانی نزدیک). */
class EpgData(
    val programs: Map<String, List<EpgProgram>>,
    val nameToId: Map<String, String>,
    val loadedAt: Long,
    /** شناسهٔ کانال در EPG ← آدرس لوگو. */
    val icons: Map<String, String> = emptyMap()
) {
    /** لوگوی EPG کانال؛ حتی اگر برای آن برنامه‌ای در بازهٔ فعلی نباشد. */
    fun logoFor(channel: Channel): String? {
        if (icons.isEmpty()) return null
        val manual = (listOf(channel.url) + channel.variants.map { it.url }).firstNotNullOfOrNull {
            ChannelEpgPrefs.match(it)?.trim()?.lowercase()?.takeIf { id -> id.isNotEmpty() }
        }
        if (manual != null) return icons[manual]
        val tvgId = channel.tvgId.trim().lowercase()
        icons[tvgId]?.let { return it }
        val keys = sequenceOf(tvgId, channel.name) + channel.variants.asSequence().map { it.name }
        return keys.map { normalizeChannelName(it) }
            .filter { it.isNotEmpty() }
            .firstNotNullOfOrNull { key -> nameToId[key]?.let { icons[it] } }
    }

    // کش محدود برای جلوگیری از محاسبهٔ تکراری تطبیق خودکار در حلقه‌های کانال‌ها
    private val autoMatchCache = java.util.concurrent.ConcurrentHashMap<String, String>()
    private val normalizedProgramKeys: List<Pair<String, String>> by lazy {
        programs.keys.map { it to normalizeChannelName(it) }
    }

    fun forChannel(channel: Channel): List<EpgProgram>? {
        val urls = listOf(channel.url) + channel.variants.map { it.url }
        // نرمال‌سازی شناسهٔ دستی برای تطبیق با کلیدهای lowercase شده در XmltvParser
        val manual = urls.firstNotNullOfOrNull {
            ChannelEpgPrefs.match(it)?.trim()?.lowercase()?.takeIf { id -> id.isNotEmpty() }
        }
        val list = if (manual != null) {
            programs[manual]
        } else {
            val cacheKey = buildAutoCacheKey(channel)
            val cachedId = autoMatchCache[cacheKey]
            when {
                cachedId == null -> {
                    val foundId = findAutomaticId(channel)
                    if (autoMatchCache.size >= MAX_AUTO_MATCH_CACHE) autoMatchCache.clear()
                    autoMatchCache[cacheKey] = foundId ?: NO_MATCH_SENTINEL
                    foundId?.let { programs[it] }
                }
                cachedId == NO_MATCH_SENTINEL -> null
                else -> programs[cachedId]
            }
        }
        val offset = urls.firstNotNullOfOrNull { url ->
            ChannelEpgPrefs.offsetMinutes(url).takeIf { it != 0 }
        } ?: return list
        return list?.map { it.copy(start = it.start + offset * 60_000L, stop = it.stop + offset * 60_000L) }
    }

    private fun buildAutoCacheKey(channel: Channel): String {
        if (channel.variants.isEmpty()) return "${channel.tvgId}\u0000${channel.name}"
        val sb = StringBuilder(channel.tvgId.length + channel.name.length + 32)
        sb.append(channel.tvgId).append('\u0000').append(channel.name)
        for (v in channel.variants) sb.append('\u0001').append(v.name)
        return sb.toString()
    }

    private fun findAutomaticId(channel: Channel): String? {
        val id = channel.tvgId.trim().lowercase()
        if (id.isNotEmpty()) {
            val normId = normalizeChannelName(id)
            if (id in programs) return id
            nameToId[normId]?.let { mapped ->
                if (mapped in programs) return mapped
            }
            // انتخاب بهترین تطبیق شناسه به‌جای اولین مورد
            var bestIdKey: String? = null
            var bestIdScore = Int.MAX_VALUE
            for ((key, keyNorm) in normalizedProgramKeys) {
                val score = when {
                    key == id -> 0
                    normId.isNotEmpty() && keyNorm == normId -> 1
                    key.endsWith(".$id") || id.endsWith(".$key") -> 10 + kotlin.math.abs(key.length - id.length)
                    else -> continue
                }
                if (score < bestIdScore) {
                    bestIdScore = score
                    bestIdKey = key
                }
            }
            if (bestIdKey != null) return bestIdKey
        }

        val names = (listOf(channel.name) + channel.variants.map { it.name })
            .map { normalizeChannelName(it) }
            .filter { it.isNotEmpty() }
            .distinct()

        for (norm in names) {
            nameToId[norm]?.let { if (it in programs) return it }
        }

        // انتخاب بهترین تطبیق تقریبی در نام‌های EPG بر اساس کمترین اختلاف طول و شروع مشترک
        for (norm in names) {
            if (norm.length < 4) continue
            var bestId: String? = null
            var bestScore = Int.MAX_VALUE
            for ((k, targetId) in nameToId) {
                if (k.length < 4 || (!k.contains(norm) && !norm.contains(k))) continue
                val diff = kotlin.math.abs(k.length - norm.length)
                val prefixPenalty = if (k.startsWith(norm) || norm.startsWith(k)) 0 else 100
                val score = prefixPenalty + diff * 2 + k.length
                if (score < bestScore && targetId in programs) {
                    bestScore = score
                    bestId = targetId
                }
            }
            if (bestId != null) return bestId
        }

        // انتخاب بهترین تطبیق تقریبی در کلیدهای programs با استفاده از کلیدهای از پیش نرمال‌شده
        for (norm in names) {
            if (norm.length < 3) continue
            var bestKey: String? = null
            var bestScore = Int.MAX_VALUE
            for ((key, kn) in normalizedProgramKeys) {
                val score = when {
                    kn == norm -> 0
                    kn.length >= 4 && norm.length >= 4 && (kn.contains(norm) || norm.contains(kn)) -> {
                        val diff = kotlin.math.abs(kn.length - norm.length)
                        val prefixPenalty = if (kn.startsWith(norm) || norm.startsWith(kn)) 0 else 100
                        10 + prefixPenalty + diff * 2 + kn.length
                    }
                    else -> continue
                }
                if (score < bestScore) {
                    bestScore = score
                    bestKey = key
                }
            }
            if (bestKey != null) return bestKey
        }

        return null
    }

    fun nowNext(channel: Channel, nowMs: Long): NowNext {
        val list = forChannel(channel) ?: return NowNext(null, null)
        val i = list.indexOfFirst { it.stop > nowMs }
        if (i < 0) return NowNext(null, null)
        val first = list[i]
        return if (first.start <= nowMs) {
            NowNext(first, list.getOrNull(i + 1))
        } else {
            NowNext(null, first)
        }
    }
}

sealed interface EpgState {
    data object Idle : EpgState
    data object Loading : EpgState
    data class Ready(val data: EpgData) : EpgState
    data class Failed(val message: String) : EpgState
}

private const val MAX_AUTO_MATCH_CACHE = 10_000
private const val MAX_NORMALIZE_CACHE = 20_000
private const val NO_MATCH_SENTINEL = "\u0000"
private const val CODES =
    "IRN|IR|PER|FA|UK|USA|US|CA|FR|DE|IT|ES|TR|ARB|AR|AF|PT|NL|PL|RU|IN|PK|AE|SA|QA|EG|IQ|AZ|AM|KU|EN|SE|NO|DK|FI|BE|CH|AT|GR|RO|BG|AL|BR|MX|AU"
private val COUNTRY_PREFIX = Regex(
    """^\s*(?:[\[(]\s*(?:$CODES)\s*[\])]|\|\s*(?:$CODES)\s*\||(?:$CODES)(?:\s*[|:]|\s+[-–]\s))\s*"""
)
private val normalizeCache = java.util.concurrent.ConcurrentHashMap<String, String>()

/**
 * نام کانال را برای تطبیق با display-name در XMLTV ساده می‌کند و نتیجه را در حافظه کش می‌کند.
 */
fun normalizeChannelName(name: String): String {
    normalizeCache[name]?.let { return it }
    // پیشوند کشور مثل «IR: » یا «UK| » حذف می‌شود
    val bare = COUNTRY_PREFIX.replaceFirst(name, "")
        .takeIf { rest -> rest.any { it.isLetterOrDigit() } } ?: name
    var s = bare.lowercase()
        .replace('&', 'n')
        .replace('ي', 'ی')
        .replace('ك', 'ک')
        .map { if (it.isDigit()) Character.digit(it, 10).digitToChar() else it }
        .joinToString("")
        .filter { it.isLetterOrDigit() }
    if (s.isNotEmpty()) {
        for (suffix in listOf(
            "fhdhevc", "hdhevc", "fhd", "uhd", "hdr", "hevc", "h265", "h264",
            "4k", "1080p", "720p", "hd", "sd", "hq", "lq", "raw"
        )) {
            if (s.length > suffix.length + 2 && s.endsWith(suffix)) {
                s = s.removeSuffix(suffix)
                break
            }
        }
    }
    if (normalizeCache.size >= MAX_NORMALIZE_CACHE) normalizeCache.clear()
    normalizeCache[name] = s
    return s
}

fun namesLooselyMatch(a: String, b: String): Boolean {
    if (a.isEmpty() || b.isEmpty()) return false
    if (a == b) return true
    if (a.length >= 4 && b.length >= 4 && (a.contains(b) || b.contains(a))) return true
    return false
}
