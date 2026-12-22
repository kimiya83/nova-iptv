package com.novaiptv.app.player

import android.content.Context

/** خودکار: با بهترین کیفیت شروع و در صورت لگ پله‌پله پایین می‌آید. دستی: همان کیفیتی که کاربر انتخاب کرده. */
enum class QualityMode { AUTO, MANUAL }

object QualityPrefs {
    private const val PREFS = "nova_quality_prefs"
    private const val KEY_MODE = "mode"
    private const val KEY_MERGE = "merge_channels"
    private const val REMEMBER_PREFIX = "q|"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun mode(context: Context): QualityMode = try {
        if (prefs(context).getString(KEY_MODE, null) == QualityMode.MANUAL.name) {
            QualityMode.MANUAL
        } else {
            QualityMode.AUTO
        }
    } catch (e: Exception) {
        QualityMode.AUTO
    }

    fun setMode(context: Context, mode: QualityMode) {
        try {
            prefs(context).edit().putString(KEY_MODE, mode.name).apply()
        } catch (e: Exception) {
            // ignore
        }
    }

    /** ادغام کانال‌های چندکیفیتی در لیست؛ پیش‌فرض روشن. */
    fun mergeEnabled(context: Context): Boolean = try {
        prefs(context).getBoolean(KEY_MERGE, true)
    } catch (e: Exception) {
        true
    }

    fun setMergeEnabled(context: Context, enabled: Boolean) {
        try {
            prefs(context).edit().putBoolean(KEY_MERGE, enabled).apply()
        } catch (e: Exception) {
            // ignore
        }
    }

    /** آخرین کیفیتی که کاربر برای این کانال انتخاب کرده (در حالت دستی). */
    fun rememberedLabel(context: Context, channelKey: String): String? = try {
        prefs(context).getString(REMEMBER_PREFIX + channelKey, null)
    } catch (e: Exception) {
        null
    }

    fun remember(context: Context, channelKey: String, label: String) {
        try {
            prefs(context).edit().putString(REMEMBER_PREFIX + channelKey, label).apply()
        } catch (e: Exception) {
            // ignore
        }
    }
}
