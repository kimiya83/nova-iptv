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
        val manual = urls.firstNotNullOfOrNull { ChannelEpgPrefs.match(it) }
        val list = if (manual != null) programs[manual] else automatic(channel)
        val offset = urls.firstNotNullOfOrNull { url ->
            ChannelEpgPrefs.offsetMinutes(url).takeIf { it != 0 }
        } ?: return list
        return list?.map { it.copy(start = it.start + offset * 60_000L, stop = it.stop + offset * 60_000L) }
    }

    private fun automatic(channel: Channel): List<EpgProgram>? {
        val id = channel.tvgId.trim().lowercase()
        if (id.isNotEmpty()) programs[id]?.let { return it }
        val names = listOf(channel.name) + channel.variants.map { it.name }
        val mapped = names.firstNotNullOfOrNull { nameToId[normalizeChannelName(it)] } ?: return null
        return programs[mapped]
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

/** نام کانال را برای تطبیق با display-name در XMLTV ساده می‌کند. */
fun normalizeChannelName(name: String): String {
    var s = name.lowercase().filter { it.isLetterOrDigit() }
    for (suffix in listOf("fhd", "uhd", "4k", "hd", "sd")) {
        if (s.length > suffix.length + 1 && s.endsWith(suffix)) {
            s = s.removeSuffix(suffix)
            break
        }
    }
    return s
}
