package com.novaiptv.app.data

/**
 * تشخیص کانال‌های ورزشی از روی نام کانال و نام دسته (فارسی و انگلیسی).
 * قوانین عمداً محتاط‌اند تا کانال‌هایی مثل «beIN Movies» ورزشی حساب نشوند.
 */
object SportsFilter {

    private val splitter = Regex("[^\\p{L}\\p{N}]+")

    /** اگر بعد از حذف فاصله‌ها در نام باشند. */
    private val compound = listOf(
        "beinsport", "skysport", "supersport", "eurosport", "arenasport",
        "foxsport", "tntsport", "btsport", "sportv", "espn", "dazn",
        "premierleague", "laliga", "bundesliga", "championsleague",
        "europaleague", "motogp", "formula1", "varzesh"
    )

    /** اگر دقیقاً یکی از کلمه‌های نام باشند. */
    private val tokens = setOf(
        "nba", "nfl", "nhl", "mlb", "ufc", "wwe", "f1", "fifa", "uefa",
        "golf", "tennis", "cricket", "rugby", "boxing", "wrestling",
        "football", "soccer"
    )

    private val persian = listOf("ورزش", "فوتبال", "اسپورت", "اسپرت", "رياضة", "رياضية")

    fun isSports(channel: Channel): Boolean =
        matches(channel.group) || matches(channel.name)

    private fun matches(text: String): Boolean {
        if (text.isBlank()) return false
        val lower = text.lowercase()
        for (p in persian) {
            if (lower.contains(p)) return true
        }
        val parts = lower.split(splitter).filter { it.isNotEmpty() }
        if (parts.isEmpty()) return false
        for (part in parts) {
            if (part in tokens || part.startsWith("sport")) return true
        }
        val squashed = parts.joinToString("")
        for (key in compound) {
            if (squashed.contains(key)) return true
        }
        return false
    }
}
