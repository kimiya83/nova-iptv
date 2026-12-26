package com.novaiptv.app.ui.sports

import com.novaiptv.app.data.Channel
import com.novaiptv.app.data.epg.EpgData
import com.novaiptv.app.data.epg.EpgProgram
import com.novaiptv.app.data.user.SavedChannel
import java.util.Locale

/** دسته‌های اختصاصی صفحهٔ Sports بدون دست‌کاری فیلتر اصلی برنامه. */
enum class SportsCategory(val id: String) {
    ALL("all"),
    FOOTBALL("football"),
    BASKETBALL("basketball"),
    TENNIS("tennis"),
    OTHER("other")
}

data class SportsCategorySummary(
    val category: SportsCategory,
    val channels: List<Channel>
)

object SportsCategoryClassifier {

    private val footballKeywords = listOf(
        "football", "soccer", "فوتبال", "كرة القدم", "futbol",
        "premier league", "premierleague", "la liga", "laliga",
        "bundesliga", "serie a", "seriea", "ligue 1", "champions",
        "europa league", "europaleague", "uefa", "fifa", "varzesh",
        "calcio", "epl", "ucl"
    )

    private val basketballKeywords = listOf(
        "basketball", "بسکتبال", "nba", "euroleague", "fiba", "ncaa", "wnba", "basket"
    )

    private val tennisKeywords = listOf(
        "tennis", "تنیس", "atp", "wta", "wimbledon", "roland garros",
        "us open", "australian open", "grand slam"
    )

    /** تشخیص رشته ورزشی هر کانال از روی نام و گروه (فارسی و انگلیسی). */
    fun classify(channel: Channel): SportsCategory {
        val text = "${channel.name} ${channel.group}".lowercase(Locale.ROOT)
        return when {
            footballKeywords.any { text.contains(it) } -> SportsCategory.FOOTBALL
            basketballKeywords.any { text.contains(it) } -> SportsCategory.BASKETBALL
            tennisKeywords.any { text.contains(it) } -> SportsCategory.TENNIS
            else -> SportsCategory.OTHER
        }
    }

    /** گروه‌بندی کانال‌های ورزشی به دسته‌های اصلی برای نمایش کارت‌ها. */
    fun summarize(channels: List<Channel>): List<SportsCategorySummary> {
        val buckets = LinkedHashMap<SportsCategory, MutableList<Channel>>()
        buckets[SportsCategory.FOOTBALL] = ArrayList()
        buckets[SportsCategory.BASKETBALL] = ArrayList()
        buckets[SportsCategory.TENNIS] = ArrayList()
        buckets[SportsCategory.OTHER] = ArrayList()
        for (channel in channels) {
            buckets.getValue(classify(channel)).add(channel)
        }
        return buckets.entries.map { SportsCategorySummary(it.key, it.value) }
    }

    /** استخراج نشان کیفیت کوچک (4K، FHD، HD، SD) از variants یا نام کانال. */
    fun qualityBadgeFor(channel: Channel): String? {
        val maxRank = channel.variants.maxOfOrNull { it.rank }
        if (maxRank != null) {
            return when {
                maxRank >= 4 -> "4K"
                maxRank == 3 -> "FHD"
                maxRank == 2 -> "HD"
                maxRank == 1 -> "SD"
                else -> null
            }
        }
        val upper = channel.name.uppercase(Locale.US)
        return when {
            upper.contains("4K") || upper.contains("UHD") || upper.contains("2160") -> "4K"
            upper.contains("FULL HD") || upper.contains("FHD") || upper.contains("1080") -> "FHD"
            upper.contains("HD") || upper.contains("720") -> "HD"
            upper.contains("SD") || upper.contains("576") || upper.contains("480") -> "SD"
            else -> null
        }
    }

    /** یافتن برنامهٔ در حال پخش واقعی کانال از EPG برای نمایش دقیق نشان LIVE. */
    fun findLiveProgram(epgData: EpgData?, channel: Channel, now: Long): EpgProgram? {
        val programs = epgData?.forChannel(channel) ?: return null
        return programs.firstOrNull { it.start <= now && it.stop > now }
    }

    /** تطبیق کانال‌های محبوب یا اخیراً تماشا‌شده با لیست کانال‌های ورزشی فعلی. */
    fun filterMatchingSaved(
        saved: List<SavedChannel>,
        sportsChannels: List<Channel>,
        playlistId: String
    ): List<Channel> {
        if (saved.isEmpty() || sportsChannels.isEmpty()) return emptyList()
        val byUrl = HashMap<String, Channel>(sportsChannels.size * 2)
        for (channel in sportsChannels) {
            byUrl.putIfAbsent(channel.url, channel)
            for (variant in channel.variants) {
                byUrl.putIfAbsent(variant.url, channel)
            }
        }
        val result = ArrayList<Channel>()
        val seen = HashSet<String>()
        for (item in saved) {
            if (item.playlistId != playlistId) continue
            val matched = byUrl[item.url]
                ?: item.variants.firstNotNullOfOrNull { byUrl[it.url] }
                ?: continue
            if (seen.add(matched.url)) {
                result.add(matched)
            }
        }
        return result
    }
}
