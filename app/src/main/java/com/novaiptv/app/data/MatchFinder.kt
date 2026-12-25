package com.novaiptv.app.data

import com.novaiptv.app.data.epg.EpgData
import com.novaiptv.app.data.epg.EpgProgram
import java.util.Calendar

/** یک بازی و همهٔ کانال‌هایی که طبق EPG آن را پخش می‌کنند. */
class Match(
    val title: String,
    val program: EpgProgram,
    val channels: List<Channel>
)

/** بازی‌های امروز را از روی عنوان برنامه‌ها («A vs B»، «A - B»، «A برابر B») پیدا می‌کند. */
object MatchFinder {

    private val strong = Regex("\\s+(?:vs\\.?|v|برابر|مقابل)\\s+", RegexOption.IGNORE_CASE)
    private val dash = Regex("\\s+[-–—]\\s+")

    private val excluded = listOf(
        "highlight", "highlights", "replay", "review", "preview", "classic", "magazine", "news",
        "خلاصه", "تکرار", "بازپخش", "مرور", "اخبار"
    )

    // الگوی کلمهٔ کامل برای جلوگیری از حذف اشتباه نام تیم‌ها یا لیگ‌ها (مثل Newcastle در برابر news)
    private val excludedRegex = Regex(
        "(?<![\\p{L}\\p{N}])(?:" + excluded.joinToString("|") { Regex.escape(it) } + ")(?![\\p{L}\\p{N}])",
        RegexOption.IGNORE_CASE
    )

    /** کلید بازی (دو تیم، بدون توجه به ترتیب) یا null اگر عنوان شبیه بازی نیست. */
    fun matchKey(title: String): String? {
        val lower = title.lowercase()
        if (excludedRegex.containsMatchIn(lower)) return null
        // «لیگ: تیم اول - تیم دوم (زنده)» ← بخشی که دو تیم در آن است
        val segment = lower.split(':', '|', '(', '[', '،', ',')
            .firstOrNull { strong.containsMatchIn(it) || dash.containsMatchIn(it) }
            ?: return null
        val separator = if (strong.containsMatchIn(segment)) strong else dash
        val teams = segment.split(separator).map { it.trim() }
        if (teams.size != 2) return null
        if (separator == dash && teams.any { it.split(' ').size > 4 }) return null
        val names = teams.map { team -> team.filter { it.isLetterOrDigit() } }
        if (names.any { it.length < 2 }) return null
        return names.sorted().joinToString("|")
    }

    fun today(data: EpgData, channels: List<Channel>, now: Long): List<Match> {
        val endOfDay = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
        }.timeInMillis

        val found = HashMap<String, MutableList<Pair<EpgProgram, Channel>>>()
        for (channel in channels) {
            for (program in data.forChannel(channel).orEmpty()) {
                if (program.stop <= now || program.start > endOfDay) continue
                val key = matchKey(program.title) ?: continue
                found.getOrPut(key) { ArrayList() }.add(program to channel)
            }
        }

        val result = ArrayList<Match>()
        for (entries in found.values) {
            entries.sortBy { it.first.start }
            // همان دو تیم با فاصلهٔ زیاد = پخش دیگری است
            var group = ArrayList<Pair<EpgProgram, Channel>>()
            fun flush() {
                val first = group.firstOrNull()?.first ?: return
                result.add(Match(first.title, first, group.map { it.second }.distinctBy { it.url }))
                group = ArrayList()
            }
            for (entry in entries) {
                val first = group.firstOrNull()?.first
                if (first != null && entry.first.start - first.start > 90 * 60_000L) flush()
                group.add(entry)
            }
            flush()
        }
        return result.sortedBy { it.program.start }
    }
}
