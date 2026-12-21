package com.novaiptv.app.player

import java.util.Locale

/** وضعیت سرعت دریافت کانال: خوب، متوسط، ضعیف. */
enum class SpeedLevel { GOOD, MEDIUM, WEAK }

/**
 * آستانه‌ها بر اساس کیفیتی است که از نام کانال حدس زده می‌شود، چون یک کانال SD
 * با ۲ مگابیت سالم است ولی یک کانال FHD با همین سرعت می‌لرزد.
 * عدد، سرعت واقعی استریم است و ظرفیت کل اینترنت را نشان نمی‌دهد.
 */
object SpeedRating {

    fun level(mbps: Float, channelName: String): SpeedLevel {
        val n = channelName.uppercase(Locale.US)
        val (good, medium) = when {
            "4K" in n || "UHD" in n || "2160" in n -> 12f to 6f
            "FHD" in n || "1080" in n -> 5f to 2.5f
            "HD" in n || "720" in n -> 3f to 1.5f
            else -> 1.5f to 0.8f
        }
        return when {
            mbps >= good -> SpeedLevel.GOOD
            mbps >= medium -> SpeedLevel.MEDIUM
            else -> SpeedLevel.WEAK
        }
    }
}
