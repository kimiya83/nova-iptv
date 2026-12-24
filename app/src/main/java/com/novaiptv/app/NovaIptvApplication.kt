package com.novaiptv.app.data.epg

import android.util.Xml
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import org.xmlpull.v1.XmlPullParser
import java.io.InputStream

class XmltvResult(
    val programs: Map<String, List<EpgProgram>>,
    val nameToId: Map<String, String>
)

/**
 * پارس جریانی XMLTV: فقط کانال‌های لازم و برنامه‌های بازهٔ نزدیک نگه داشته می‌شود،
 * پس حتی فایل‌های بزرگ حافظهٔ کمی می‌گیرند.
 */
object XmltvParser {

    private const val MAX_PER_CHANNEL = 80
    private const val PAST_MS = 3L * 3600_000L
    private const val FUTURE_MS = 36L * 3600_000L

    /** فقط بخش کانال‌ها خوانده می‌شود؛ با رسیدن به اولین برنامه متوقف می‌شود. */
    fun listChannels(input: InputStream): List<Pair<String, String>> {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(input, null)
        val result = ArrayList<Pair<String, String>>()
        var id: String? = null
        var name: String? = null
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG) {
                when (parser.name) {
                    "programme" -> if (result.isNotEmpty()) return result
                    "channel" -> {
                        id = parser.getAttributeValue(null, "id")?.trim()?.lowercase()
                        name = null
                    }
                    "display-name" -> if (name == null) name = parser.nextText().trim()
                }
            } else if (event == XmlPullParser.END_TAG && parser.name == "channel") {
                id?.takeIf { it.isNotEmpty() }?.let { result.add(it to (name?.takeIf { n -> n.isNotEmpty() } ?: it)) }
                id = null
            }
            event = parser.next()
        }
        return result
    }

    suspend fun parse(
        input: InputStream,
        wantedIds: Set<String>,
        wantedNames: Set<String>,
        nowMs: Long
    ): XmltvResult {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(input, null)

        val keep = HashSet<String>()
        val nameToId = HashMap<String, String>()
        val programs = HashMap<String, ArrayList<EpgProgram>>()
        var sawChannels = false

        var curChannelId: String? = null
        val curNames = ArrayList<String>()

        var inProgramme = false
        var pKeep = false
        var pChannel = ""
        var pStart = 0L
        var pStop = 0L
        var pTitle = ""
        var pDesc = ""
        // 0 = هیچ، 1 = display-name، 2 = title، 3 = desc
        var textTarget = 0

        var counter = 0
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "channel" -> {
                        sawChannels = true
                        curChannelId = parser.getAttributeValue(null, "id")?.trim()?.lowercase()
                        curNames.clear()
                    }
                    "display-name" -> if (curChannelId != null) textTarget = 1
                    "programme" -> {
                        inProgramme = true
                        pChannel = parser.getAttributeValue(null, "channel")?.trim()?.lowercase().orEmpty()
                        pTitle = ""
                        pDesc = ""
                        pKeep = pChannel.isNotEmpty() &&
                            (pChannel in keep ||
                                (!sawChannels && (pChannel in wantedIds ||
                                    normalizeChannelName(pChannel) in wantedNames ||
                                    wantedNames.any { w -> namesLooselyMatch(w, normalizeChannelName(pChannel)) })))
                        if (pKeep) {
                            pStart = parseXmltvTime(parser.getAttributeValue(null, "start"))
                            pStop = parseXmltvTime(parser.getAttributeValue(null, "stop"))
                            if (pStart <= 0L || pStop <= pStart ||
                                pStop < nowMs - PAST_MS || pStart > nowMs + FUTURE_MS
                            ) {
                                pKeep = false
                            }
                        }
                    }
                    "title" -> if (inProgramme && pKeep && pTitle.isEmpty()) textTarget = 2
                    "desc" -> if (inProgramme && pKeep && pDesc.isEmpty()) textTarget = 3
                }
                XmlPullParser.TEXT -> {
                    when (textTarget) {
                        1 -> parser.text?.trim()?.takeIf { it.isNotEmpty() }?.let { curNames.add(it) }
                        2 -> pTitle = parser.text.orEmpty().trim()
                        3 -> pDesc = parser.text.orEmpty().trim().take(240)
                    }
                }
                XmlPullParser.END_TAG -> {
                    textTarget = 0
                    when (parser.name) {
                        "channel" -> {
                            val id = curChannelId
                            if (!id.isNullOrEmpty()) {
                                val norms = curNames.map { normalizeChannelName(it) }.filter { it.isNotEmpty() }
                                val byId = id in wantedIds || normalizeChannelName(id) in wantedNames
                                val byName = norms.any { it in wantedNames }
                                val byFuzzy = !byId && !byName && norms.any { n ->
                                    n.length >= 4 && wantedNames.any { w -> namesLooselyMatch(w, n) }
                                }
                                if (byId || byName || byFuzzy) {
                                    keep.add(id)
                                    for (n in norms) {
                                        nameToId.putIfAbsent(n, id)
                                    }
                                    // map normalized id too
                                    val idNorm = normalizeChannelName(id)
                                    if (idNorm.isNotEmpty()) nameToId.putIfAbsent(idNorm, id)
                                    // map wanted names that loosely matched
                                    for (w in wantedNames) {
                                        if (norms.any { namesLooselyMatch(w, it) } || namesLooselyMatch(w, idNorm)) {
                                            nameToId.putIfAbsent(w, id)
                                        }
                                    }
                                }
                            }
                            curChannelId = null
                        }
                        "programme" -> {
                            if (pKeep && pTitle.isNotEmpty()) {
                                val list = programs.getOrPut(pChannel) { ArrayList() }
                                if (list.size < MAX_PER_CHANNEL) {
                                    list.add(EpgProgram(pStart, pStop, pTitle, pDesc))
                                }
                            }
                            inProgramme = false
                            pKeep = false
                        }
                    }
                }
            }
            counter++
            if (counter % 4000 == 0) currentCoroutineContext().ensureActive()
            event = parser.next()
        }

        val sorted = HashMap<String, List<EpgProgram>>(programs.size)
        for ((id, list) in programs) sorted[id] = list.sortedBy { it.start }
        return XmltvResult(sorted, nameToId)
    }

    /** "20261220080000 +0330" → میلی‌ثانیه (UTC). بدون منطقهٔ زمانی یعنی UTC. */
    fun parseXmltvTime(raw: String?): Long {
        val t = raw?.trim() ?: return 0L
        if (t.length < 8) return 0L
        fun num(from: Int, len: Int): Int =
            if (from + len <= t.length) t.substring(from, from + len).toIntOrNull() ?: 0 else 0

        val y = num(0, 4)
        val mo = num(4, 2)
        val d = num(6, 2)
        if (y < 1970 || mo !in 1..12 || d !in 1..31) return 0L
        val h = num(8, 2)
        val mi = num(10, 2)
        val se = num(12, 2)

        var offsetMin = 0
        val rest = if (t.length > 14) t.substring(14).trim() else ""
        if (rest.length >= 5 && (rest[0] == '+' || rest[0] == '-')) {
            val hh = rest.substring(1, 3).toIntOrNull() ?: 0
            val mm = rest.substring(3, 5).toIntOrNull() ?: 0
            offsetMin = (hh * 60 + mm) * (if (rest[0] == '-') -1 else 1)
        }

        val days = daysFromCivil(y, mo, d)
        val seconds = days * 86400L + h * 3600L + mi * 60L + se - offsetMin * 60L
        return seconds * 1000L
    }

    private fun daysFromCivil(year: Int, month: Int, day: Int): Long {
        val y = (if (month <= 2) year - 1 else year).toLong()
        val era = (if (y >= 0) y else y - 399) / 400
        val yoe = y - era * 400
        val mp = (month + (if (month > 2) -3 else 9)).toLong()
        val doy = (153 * mp + 2) / 5 + day - 1
        val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
        return era * 146097 + doe - 719468
    }
}
