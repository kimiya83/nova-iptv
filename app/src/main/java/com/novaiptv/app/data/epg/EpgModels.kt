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
    val loadedAt: Long
) {
    fun forChannel(channel: Channel): List<EpgProgram>? {
        val urls = listOf(channel.url) + channel.variants.map { it.url }
        // نرمال‌سازی شناسهٔ دستی برای تطبیق با کلیدهای lowercase شده در XmltvParser
        val manual = urls.firstNotNullOfOrNull {
            ChannelEpgPrefs.match(it)?.trim()?.lowercase()?.takeIf { id -> id.isNotEmpty() }
        }
        val list = if (manual != null) programs[manual] else automatic(channel)
        val offset = urls.firstNotNullOfOrNull { url ->
            ChannelEpgPrefs.offsetMinutes(url).takeIf { it != 0 }
        } ?: return list
        return list?.map { it.copy(start = it.start + offset * 60_000L, stop = it.stop + offset * 60_000L) }
    }

    private fun automatic(channel: Channel): List<EpgProgram>? {
        val id = channel.tvgId.trim().lowercase()
        if (id.isNotEmpty()) {
            val normId = normalizeChannelName(id)
            programs[id]?.let { return it }
            nameToId[normId]?.let { mapped ->
                programs[mapped]?.let { return it }
            }
            // انتخاب بهترین تطبیق شناسه به‌جای اولین مورد
            var bestIdKey: String? = null
            var bestIdScore = Int.MAX_VALUE
            for (key in programs.keys) {
                val score = when {
                    key == id -> 0
                    normId.isNotEmpty() && normalizeChannelName(key) == normId -> 1
                    key.endsWith(".$id") || id.endsWith(".$key") -> 10 + kotlin.math.abs(key.length - id.length)
                    else -> continue
                }
                if (score < bestIdScore) {
                    bestIdScore = score
                    bestIdKey = key
                }
            }
            bestIdKey?.let { programs[it]?.let { list -> return list } }
        }

        val names = (listOf(channel.name) + channel.variants.map { it.name })
            .map { normalizeChannelName(it) }
            .filter { it.isNotEmpty() }
            .distinct()

        for (norm in names) {
            nameToId[norm]?.let { programs[it]?.let { return it } }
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
            if (bestId != null) {
                programs[bestId]?.let { return it }
            }
        }

        // انتخاب بهترین تطبیق تقریبی در کلیدهای programs
        for (norm in names) {
            if (norm.length < 3) continue
            var bestKey: String? = null
            var bestScore = Int.MAX_VALUE
            for (key in programs.keys) {
                val kn = normalizeChannelName(key)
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
            bestKey?.let { programs[it]?.let { list -> return list } }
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

/**
 * نام کانال را برای تطبیق با display-name در XMLTV ساده می‌کند.
 */
fun normalizeChannelName(name: String): String {
    var s = name.lowercase()
        .replace('&', 'n')
        .filter { it.isLetterOrDigit() }
    if (s.isEmpty()) return s

    for (suffix in listOf(
        "fhdhevc", "hdhevc", "fhd", "uhd", "hdr", "hevc", "h265", "h264",
        "4k", "1080p", "720p", "hd", "sd", "hq", "lq", "raw"
    )) {
        if (s.length > suffix.length + 2 && s.endsWith(suffix)) {
            s = s.removeSuffix(suffix)
            break
        }
    }
    return s
}

fun namesLooselyMatch(a: String, b: String): Boolean {
    if (a.isEmpty() || b.isEmpty()) return false
    if (a == b) return true
    if (a.length >= 4 && b.length >= 4 && (a.contains(b) || b.contains(a))) return true
    return false
}
