package com.novaiptv.app.data.epg

import android.util.Xml
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import org.xmlpull.v1.XmlPullParser
import java.io.InputStream

class XmltvResult(
    val programs: Map<String, List<EpgProgram>>,
    val nameToId: Map<String, String>,
    val icons: Map<String, String> = emptyMap()
)

/**
 * پارس جریانی XMLTV: فقط کانال‌های لازم و برنامه‌های بازهٔ نزدیک نگه داشته می‌شود،
 * پس حتی فایل‌های بزرگ حافظهٔ کمی می‌گیرند.
 */
object XmltvParser {

    // بازهٔ متعادل و سقف معقول برای سبک نگه‌داشتن حافظه و کش روی Android TV
    private const val MAX_PER_CHANNEL = 50
    private const val PAST_MS = 6L * 3600_000L
    private const val FUTURE_MS = 24L * 3600_000L

    /**
     * فقط بخش کانال‌ها خوانده می‌شود؛ به محض رسیدن به اولین `<programme>` (پایان بخش `<channel>`)
     * یا رسیدن به سقف اختیاری `maxChannels` متوقف می‌شود تا کل فایل خوانده نشود.
     */
    fun listChannels(input: InputStream, maxChannels: Int = Int.MAX_VALUE): List<Pair<String, String>> {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(input, null)
        val result = ArrayList<Pair<String, String>>()
        val nameBuf = StringBuilder()
        var id: String? = null
        var name: String? = null
        var readingName = false
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    // در XMLTV تگ‌های channel قبل از programme می‌آیند؛ اینجا بلافاصله متوقف می‌شویم
                    "programme" -> return result
                    "channel" -> {
                        if (result.size >= maxChannels) return result
                        id = parser.getAttributeValue(null, "id")?.trim()?.lowercase()
                        name = null
                    }
                    "display-name" -> if (id != null && name == null) {
                        nameBuf.setLength(0)
                        readingName = true
                    }
                }
                XmlPullParser.TEXT -> if (readingName) {
                    val chunk = parser.text
                    if (!chunk.isNullOrEmpty()) nameBuf.append(chunk)
                }
                XmlPullParser.END_TAG -> when (parser.name) {
                    "display-name" -> if (readingName) {
                        val trimmed = nameBuf.toString().trim()
                        if (trimmed.isNotEmpty()) name = trimmed
                        readingName = false
                    }
                    "channel" -> {
                        readingName = false
                        id?.takeIf { it.isNotEmpty() }?.let {
                            result.add(it to (name ?: it))
                            if (result.size >= maxChannels) return result
                        }
                        id = null
                    }
                }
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
        val icons = HashMap<String, String>()
        var curIcon = ""

        var curChannelId: String? = null
        // لیست قابل‌استفاده مجدد برای نام‌های نرمال‌شدهٔ کانال تا لیست موقت اضافه ساخته نشود
        val curNorms = ArrayList<String>(4)
        val minStop = nowMs - PAST_MS
        val maxStart = nowMs + FUTURE_MS

        var inProgramme = false
        var pKeep = false
        var pChannel = ""
        var pStart = 0L
        var pStop = 0L
        var pTitle = ""
        var pDesc = ""
        // بافرهای رشته‌ای تا متن تگ‌هایی که چند رویداد TEXT دارند (مثل entityهای &amp;) بریده نشود
        val nameBuf = StringBuilder()
        val titleBuf = StringBuilder()
        val descBuf = StringBuilder()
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
                        curNorms.clear()
                        curIcon = ""
                    }
                    "icon" -> if (curChannelId != null && curIcon.isEmpty()) {
                        val src = parser.getAttributeValue(null, "src")?.trim().orEmpty()
                        curIcon = if (src.startsWith("//")) "https:$src" else src
                    }
                    "display-name" -> if (curChannelId != null) {
                        nameBuf.setLength(0)
                        textTarget = 1
                    }
                    "programme" -> {
                        inProgramme = true
                        pChannel = parser.getAttributeValue(null, "channel")?.trim()?.lowercase().orEmpty()
                        pTitle = ""
                        pDesc = ""
                        val existing = if (pChannel.isNotEmpty()) programs[pChannel] else null
                        pKeep = pChannel.isNotEmpty() &&
                            (existing == null || existing.size < MAX_PER_CHANNEL) &&
                            (pChannel in keep || (!sawChannels && pChannel in wantedIds))
                        if (pKeep) {
                            pStart = parseXmltvTime(parser.getAttributeValue(null, "start"))
                            pStop = parseXmltvTime(parser.getAttributeValue(null, "stop"))
                            if (pStart <= 0L || pStop <= pStart || pStop < minStop || pStart > maxStart) {
                                pKeep = false
                            }
                        }
                    }
                    "title" -> if (inProgramme && pKeep && pTitle.isEmpty()) {
                        titleBuf.setLength(0)
                        textTarget = 2
                    }
                    "desc" -> if (inProgramme && pKeep && pDesc.isEmpty()) {
                        descBuf.setLength(0)
                        textTarget = 3
                    }
                }
                XmlPullParser.TEXT -> {
                    val chunk = parser.text
                    if (!chunk.isNullOrEmpty()) {
                        when (textTarget) {
                            1 -> nameBuf.append(chunk)
                            2 -> titleBuf.append(chunk)
                            3 -> descBuf.append(chunk)
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "display-name" -> if (textTarget == 1) {
                            val dn = nameBuf.toString().trim()
                            if (dn.isNotEmpty()) {
                                val norm = normalizeChannelName(dn)
                                if (norm.isNotEmpty()) curNorms.add(norm)
                            }
                            textTarget = 0
                        }
                        "title" -> if (textTarget == 2) {
                            pTitle = titleBuf.toString().trim()
                            textTarget = 0
                        }
                        "desc" -> if (textTarget == 3) {
                            pDesc = descBuf.toString().trim()
                            textTarget = 0
                        }
                        "channel" -> {
                            textTarget = 0
                            val id = curChannelId
                            if (!id.isNullOrEmpty()) {
                                val idNorm = normalizeChannelName(id)
                                if (idNorm.isNotEmpty()) curNorms.add(idNorm)
                                var matched = id in wantedIds
                                if (!matched) {
                                    for (i in 0 until curNorms.size) {
                                        if (curNorms[i] in wantedNames) {
                                            matched = true
                                            break
                                        }
                                    }
                                }
                                if (matched) {
                                    keep.add(id)
                                    if (curIcon.startsWith("http", ignoreCase = true)) icons[id] = curIcon
                                    for (i in 0 until curNorms.size) {
                                        val n = curNorms[i]
                                        if (n in wantedNames) nameToId.putIfAbsent(n, id)
                                    }
                                }
                            }
                            curChannelId = null
                        }
                        "programme" -> {
                            textTarget = 0
                            if (pKeep && pTitle.isNotEmpty()) {
                                val list = programs.getOrPut(pChannel) { ArrayList(16) }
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
        return XmltvResult(sorted, nameToId, icons)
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
