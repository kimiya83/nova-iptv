package com.novaiptv.app.player

import android.content.Context

/** پروفایل بافر: سرعت شروع پخش در برابر پایداری روی اینترنت ناپایدار. */
enum class BufferProfile(
    val label: String,
    val exoMinMs: Int,
    val exoMaxMs: Int,
    val exoStartMs: Int,
    val exoRebufferMs: Int,
    val vlcCachingMs: Int,
) {
    FAST("سریع", 10_000, 25_000, 1_500, 3_000, 1_500),
    BALANCED("متعادل", 20_000, 40_000, 2_500, 5_000, 2_000),
    STABLE("پایدار", 30_000, 60_000, 2_500, 6_000, 3_000),
}

/**
 * تنظیمات پخش که موتورها هنگام ساخته‌شدن می‌خوانند.
 * از همان SharedPreferences فایل PlayerBackend.kt استفاده می‌کند.
 */
object PlayerSettings {

    private const val PREFS = "player_prefs"
    private const val KEY_BUFFER = "buffer_profile"
    private const val KEY_RETRIES = "load_retries"
    private const val KEY_PREVIEW_MUTED = "preview_muted"
    private const val KEY_SPEED = "speed_indicator"

    val retryOptions: List<Int> = listOf(2, 4, 8)
    private const val DEFAULT_RETRIES = 4
    private val DEFAULT_BUFFER = BufferProfile.STABLE

    fun bufferProfile(context: Context): BufferProfile {
        return try {
            val name = context.applicationContext
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(KEY_BUFFER, null)
            BufferProfile.values().firstOrNull { it.name == name } ?: DEFAULT_BUFFER
        } catch (e: Exception) {
            DEFAULT_BUFFER
        }
    }

    fun setBufferProfile(context: Context, profile: BufferProfile) {
        try {
            context.applicationContext
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_BUFFER, profile.name)
                .apply()
        } catch (e: Exception) {
            // ignore
        }
    }

    fun retryCount(context: Context): Int {
        return try {
            val n = context.applicationContext
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getInt(KEY_RETRIES, DEFAULT_RETRIES)
            if (n in retryOptions) n else DEFAULT_RETRIES
        } catch (e: Exception) {
            DEFAULT_RETRIES
        }
    }

    fun setRetryCount(context: Context, count: Int) {
        try {
            context.applicationContext
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putInt(KEY_RETRIES, count)
                .apply()
        } catch (e: Exception) {
            // ignore
        }
    }

    /** پیش‌نمایش داخل لیست کانال‌ها بی‌صدا باشد؟ پیش‌فرض بله. */
    fun previewMuted(context: Context): Boolean {
        return try {
            context.applicationContext
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getBoolean(KEY_PREVIEW_MUTED, true)
        } catch (e: Exception) {
            true
        }
    }

    fun setPreviewMuted(context: Context, muted: Boolean) {
        try {
            context.applicationContext
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_PREVIEW_MUTED, muted)
                .apply()
        } catch (e: Exception) {
            // ignore
        }
    }

    /** نمایش سرعت کانال (با رنگ سبز/زرد/قرمز) در لیست و پلیر؛ پیش‌فرض روشن. */
    fun speedIndicator(context: Context): Boolean {
        return try {
            context.applicationContext
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getBoolean(KEY_SPEED, true)
        } catch (e: Exception) {
            true
        }
    }

    fun setSpeedIndicator(context: Context, enabled: Boolean) {
        try {
            context.applicationContext
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_SPEED, enabled)
                .apply()
        } catch (e: Exception) {
            // ignore
        }
    }
}
