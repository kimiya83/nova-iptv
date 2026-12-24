package com.novaiptv.app.data

import java.util.Locale

/**
 * کانال‌هایی را که فقط در برچسب کیفیت (FHD، HD، SD، 4K، HEVC و ...) تفاوت دارند و در یک دسته‌اند
 * در یک ردیف ادغام می‌کند. عمداً محتاطانه است: بعد از حذف برچسب کیفیت، بقیهٔ نام
 * (از جمله +1، کشور و شهر) باید دقیقاً یکی باشد.
 */
object ChannelMerger {

    private fun bound(p: String) = "(?<![\\p{L}\\p{N}])(?:$p)(?![\\p{L}\\p{N}])"

    private const val Q4K = "4K|UHD|2160P?"
    private const val QFHD = "FULL\\s?HD|FHD|1080[PI]?"
    private const val QHD = "HD|720P?"
    private const val QSD = "SD|576P?|480P?"
    private const val CODEC = "HEVC|H\\.?265|X265|H\\.?264|RAW"
    private const val FPS = "[56]0\\s?FPS"

    private val ANY = Regex(bound("$Q4K|$QFHD|$QHD|$QSD|$CODEC|$FPS"), RegexOption.IGNORE_CASE)
    private val R4K = Regex(bound(Q4K), RegexOption.IGNORE_CASE)
    private val RFHD = Regex(bound(QFHD), RegexOption.IGNORE_CASE)
    private val RHD = Regex(bound(QHD), RegexOption.IGNORE_CASE)
    private val RSD = Regex(bound(QSD), RegexOption.IGNORE_CASE)
    private val RHEVC = Regex(bound("HEVC|H\\.?265|X265"), RegexOption.IGNORE_CASE)
    private val RRAW = Regex(bound("RAW"), RegexOption.IGNORE_CASE)
    private val RFPS = Regex(bound("([56]0)\\s?FPS"), RegexOption.IGNORE_CASE)

    private val EMPTY_BRACKETS = Regex("[(\\[{]\\s*[)\\]}]")
    private val SPACES = Regex("\\s+")
    private val EDGE_SEPARATORS = Regex("^[\\s\\-|:·•/]+|[\\s\\-|:·•/]+$")

    /** نام کانال بدون برچسب‌های کیفیت و کدک. */
    fun baseName(name: String): String {
        var s = ANY.replace(name, " ")
        s = EMPTY_BRACKETS.replace(s, " ")
        s = SPACES.replace(s, " ")
        s = EDGE_SEPARATORS.replace(s, "")
        return s.trim()
    }

    private fun rankOf(name: String): Int = when {
        R4K.containsMatchIn(name) -> 4
        RFHD.containsMatchIn(name) -> 3
        RHD.containsMatchIn(name) -> 2
        else -> 1
    }

    private fun labelOf(name: String, rank: Int): String {
        val sb = StringBuilder(
            when (rank) {
                4 -> "4K"
                3 -> "FHD"
                2 -> "HD"
                else -> if (RSD.containsMatchIn(name)) "SD" else "STD"
            }
        )
        if (RHEVC.containsMatchIn(name)) sb.append(" HEVC")
        if (RRAW.containsMatchIn(name)) sb.append(" RAW")
        RFPS.find(name)?.groupValues?.getOrNull(1)?.let { sb.append(" ").append(it).append("fps") }
        return sb.toString()
    }

    private class Parsed(val channel: Channel, val rank: Int)

    @Volatile
    private var lastMerge: Pair<List<Channel>, List<Channel>>? = null

    /** Reuses the last result when the same list instance is passed again (e.g. reopening the screen). */
    fun mergeCached(channels: List<Channel>): List<Channel> {
        lastMerge?.let { (input, output) -> if (input === channels) return output }
        return merge(channels).also { lastMerge = channels to it }
    }

    fun merge(channels: List<Channel>): List<Channel> {
        if (channels.size < 2) return channels

        val order = ArrayList<String>()
        val buckets = HashMap<String, MutableList<Parsed>>()

        for (ch in channels) {
            // بیشتر کانال‌ها برچسب کیفیت ندارند؛ برای آن‌ها یک بررسی کافی است
            val tagged = ANY.containsMatchIn(ch.name)
            val base = if (tagged) baseName(ch.name) else ch.name
            val norm = base.lowercase(Locale.ROOT).filter { it.isLetterOrDigit() || it == '+' }
            val key = if (norm.isEmpty()) {
                "\u0000" + ch.url
            } else {
                ch.group.trim().lowercase(Locale.ROOT) + "|" + norm
            }
            val parsed = Parsed(ch, if (tagged) rankOf(ch.name) else 1)
            val list = buckets[key]
            if (list == null) {
                order.add(key)
                buckets[key] = mutableListOf(parsed)
            } else {
                list.add(parsed)
            }
        }

        val out = ArrayList<Channel>(order.size)
        for (key in order) {
            val list = buckets.getValue(key).distinctBy { it.channel.url }
            out.add(if (list.size == 1) list[0].channel else build(list))
        }
        return out
    }

    private fun build(list: List<Parsed>): Channel {
        val sorted = list.sortedByDescending { it.rank }
        val seen = HashMap<String, Int>()
        val variants = sorted.map { p ->
            val label = labelOf(p.channel.name, p.rank)
            val n = (seen[label] ?: 0) + 1
            seen[label] = n
            ChannelVariant(
                url = p.channel.url,
                label = if (n == 1) label else "$label $n",
                rank = p.rank,
                name = p.channel.name
            )
        }
        val first = list.first().channel
        return Channel(
            name = baseName(first.name).ifBlank { first.name },
            url = variants.first().url,
            logo = list.firstOrNull { it.channel.logo.isNotBlank() }?.channel?.logo.orEmpty(),
            group = first.group,
            tvgId = list.firstOrNull { it.channel.tvgId.isNotBlank() }?.channel?.tvgId.orEmpty(),
            variants = variants
        )
    }

    /** برای پیش‌نمایش کوچک لیست، کیفیت متوسط (HD) سریع‌تر شروع می‌شود و کم‌حجم‌تر است. */
    fun previewVariant(channel: Channel): ChannelVariant? {
        val v = channel.variants
        if (v.size < 2) return null
        return v.firstOrNull { it.rank == 2 } ?: v.lastOrNull { it.rank <= 2 } ?: v.last()
    }
}
