package com.novaiptv.app.data

import android.content.Context

/** هر چند وقت یک بار لیست کانال‌ها دوباره دانلود شود. */
object RefreshPrefs {
    private const val HOUR = 60 * 60 * 1000L

    val options: List<Pair<Long, String>> = listOf(
        6L to "۶ ساعت",
        12L to "۱۲ ساعت",
        24L to "۱ روز",
        48L to "۲ روز",
        240L to "۱۰ روز"
    )

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences("playlist_refresh", Context.MODE_PRIVATE)

    fun hours(context: Context): Long = prefs(context).getLong("hours", 6L)

    fun millis(context: Context): Long = hours(context) * HOUR

    fun label(hours: Long): String = options.firstOrNull { it.first == hours }?.second ?: "$hours ساعت"

    fun next(context: Context): Long {
        val index = options.indexOfFirst { it.first == hours(context) }
        val value = options[(index + 1) % options.size].first
        prefs(context).edit().putLong("hours", value).apply()
        return value
    }
}
