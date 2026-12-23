package com.novaiptv.app.player

import android.content.Context

/** تنظیمات ریموت (کاشی «کنترل تلویزیون»). */
object RemotePrefs {
    val longPressOptions = listOf(600L, 1000L, 1500L)

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences("remote_prefs", Context.MODE_PRIVATE)

    fun longPressMs(context: Context): Long = prefs(context).getLong("long_press_ms", 600L)
    fun setLongPressMs(context: Context, value: Long) = prefs(context).edit().putLong("long_press_ms", value).apply()

    fun sideKeyBack(context: Context): Boolean = prefs(context).getBoolean("side_key_back", true)
    fun setSideKeyBack(context: Context, value: Boolean) = prefs(context).edit().putBoolean("side_key_back", value).apply()

    fun reverseZap(context: Context): Boolean = prefs(context).getBoolean("reverse_zap", false)
    fun setReverseZap(context: Context, value: Boolean) = prefs(context).edit().putBoolean("reverse_zap", value).apply()
}
