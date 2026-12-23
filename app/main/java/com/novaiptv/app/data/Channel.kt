package com.novaiptv.app.data

/** یک کیفیت از کانالی که چند کیفیت دارد (مثلاً FHD یا HD HEVC). */
data class ChannelVariant(
    val url: String,
    val label: String,
    /** ۴K=۴، FHD=۳، HD=۲، SD یا نامشخص=۱ */
    val rank: Int,
    /** نام اصلی همین کیفیت در پلی‌لیست؛ برای پیدا کردن برنامه‌های EPG لازم است. */
    val name: String
)

data class Channel(
    val name: String,
    val url: String,
    val logo: String = "",
    val group: String = "",
    val tvgId: String = "",
    /** خالی یعنی کانال تک‌کیفیتی. وگرنه از بهترین به ضعیف‌ترین مرتب است و [url] همان اولی است. */
    val variants: List<ChannelVariant> = emptyList()
)
