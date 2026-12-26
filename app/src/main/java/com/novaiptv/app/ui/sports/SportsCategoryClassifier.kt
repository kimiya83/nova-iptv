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
    fun classify(channel: Channel): SportsCategory = classify(channel, null)

    /** تشخیص دسته ورزشی با اولویت انتقال دستی کاربر در SportsManageState. */
    fun classify(channel: Channel, state: SportsManageState?): SportsCategory {
        val overrideId = state?.categoryByUrl?.get(channel.url)
        if (overrideId != null) {
            SportsCategory.entries.firstOrNull { it.id == overrideId && it != SportsCategory.ALL }
                ?.let { return it }
        }
        val text = "${channel.name} ${channel.group}".lowercase(Locale.ROOT)
        return when {
            footballKeywords.any { text.contains(it) } -> SportsCategory.FOOTBALL
            basketballKeywords.any { text.contains(it) } -> SportsCategory.BASKETBALL
            tennisKeywords.any { text.contains(it) } -> SportsCategory.TENNIS
            else -> SportsCategory.OTHER
        }
    }

    /** مرتب‌سازی کانال‌های یک دسته بر اساس ترتیب دستی ذخیره‌شده (موارد دارای ترتیب همیشه بالاترند). */
    fun applyManualOrder(
        channels: List<Channel>,
        orderUrls: List<String>?
    ): List<Channel> {
        if (orderUrls.isNullOrEmpty() || channels.size < 2) return channels
        val rank = HashMap<String, Int>(orderUrls.size)
        orderUrls.forEachIndexed { idx, url -> if (url !in rank) rank[url] = idx }
        val ordered = channels.filter { it.url in rank }.sortedBy { rank[it.url] }
        if (ordered.isEmpty()) return channels
        val unordered = channels.filter { it.url !in rank }
        return ordered + unordered
    }

    /** فهرست کانال‌های یک دسته با اعمال انتقال، حذف از دسته و ترتیب دستی. */
    fun channelsForCategory(
        allSportsChannels: List<Channel>,
        category: SportsCategory,
        state: SportsManageState?
    ): List<Channel> {
        if (category == SportsCategory.ALL) {
            val hiddenCats = state?.hiddenCategories ?: emptySet()
            val visible = if (hiddenCats.isEmpty()) allSportsChannels else {
                allSportsChannels.filter { classify(it, state).id !in hiddenCats }
            }
            return applyManualOrder(visible, state?.channelOrder?.get(SportsCategory.ALL.id))
        }
        val removed = state?.removedFromCategory?.get(category.id) ?: emptySet()
        val matching = allSportsChannels.filter {
            it.url !in removed && classify(it, state) == category
        }
        return applyManualOrder(matching, state?.channelOrder?.get(category.id))
    }

    /** گروه‌بندی کانال‌های ورزشی به دسته‌های اصلی برای نمایش کارت‌ها. */
    fun summarize(channels: List<Channel>): List<SportsCategorySummary> =
        summarize(channels, null, includeHidden = true)

    fun summarize(
        channels: List<Channel>,
        state: SportsManageState?,
        includeHidden: Boolean = false
    ): List<SportsCategorySummary> {
        val defaultCats = listOf(
            SportsCategory.FOOTBALL,
            SportsCategory.BASKETBALL,
            SportsCategory.TENNIS,
            SportsCategory.OTHER
        )
        val hiddenIds = state?.hiddenCategories ?: emptySet()
        val orderRank = HashMap<String, Int>()
        state?.categoryOrder?.forEachIndexed { idx, id -> if (id !in orderRank) orderRank[id] = idx }

        return defaultCats
            .filter { includeHidden || it.id !in hiddenIds }
            .sortedBy { orderRank[it.id] ?: Int.MAX_VALUE }
            .map { cat ->
                SportsCategorySummary(cat, channelsForCategory(channels, cat, state))
            }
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
