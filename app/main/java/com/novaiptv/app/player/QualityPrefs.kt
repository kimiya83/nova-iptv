package com.novaiptv.app.player

import android.content.Context

/**
 * رفتار کانال‌هایی که چند کیفیت دارند:
 * ASK  = در یک ردیف ادغام می‌شوند و با کلیک، کادر انتخاب کیفیت باز می‌شود.
 * AUTO = در یک ردیف ادغام می‌شوند و پخش با بهترین کیفیت شروع می‌شود؛ اگر نشد یا لگ داشت، کیفیت پایین‌تر.
 * OFF  = ادغام نمی‌شوند؛ هر کیفیت یک ردیف جدا، مثل قبل.
 */
enum class MultiQualityMode { ASK, AUTO, OFF }

/** وضعیت داخل پلیر: خودکار (پله‌پله پایین می‌آید) یا ثابت روی کیفیتی که کاربر انتخاب کرده. */
enum class QualityMode { AUTO, MANUAL }

object QualityPrefs {
    private const val PREFS = "nova_quality_prefs"
    private const val KEY_MULTI = "multi_quality_mode"
    private const val REMEMBER_PREFIX = "q|"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun multiMode(context: Context): MultiQualityMode = try {
        when (prefs(context).getString(KEY_MULTI, null)) {
            MultiQualityMode.ASK.name -> MultiQualityMode.ASK
            MultiQualityMode.OFF.name -> MultiQualityMode.OFF
            else -> MultiQualityMode.AUTO
        }
    } catch (e: Exception) {
        MultiQualityMode.AUTO
    }

    fun setMultiMode(context: Context, mode: MultiQualityMode) {
        try {
            prefs(context).edit().putString(KEY_MULTI, mode.name).apply()
        } catch (e: Exception) {
            // ignore
        }
    }

    fun next(mode: MultiQualityMode): MultiQualityMode = when (mode) {
        MultiQualityMode.ASK -> MultiQualityMode.AUTO
        MultiQualityMode.AUTO -> MultiQualityMode.OFF
        MultiQualityMode.OFF -> MultiQualityMode.ASK
    }

    fun title(mode: MultiQualityMode): String = when (mode) {
        MultiQualityMode.ASK -> "ادغام + انتخاب کیفیت"
        MultiQualityMode.AUTO -> "ادغام + خودکار"
        MultiQualityMode.OFF -> "بدون ادغام"
    }

    fun description(mode: MultiQualityMode): String = when (mode) {
        MultiQualityMode.ASK ->
            "کانال‌های هم‌نام در یک ردیف با «2 Quality» می‌آیند و با کلیک، کادر انتخاب کیفیت باز می‌شود"
        MultiQualityMode.AUTO ->
            "در یک ردیف می‌آیند و پخش با بهترین کیفیت شروع می‌شود؛ اگر نشد یا لگ داشت، کیفیت پایین‌تر"
        MultiQualityMode.OFF ->
            "هر کیفیت یک ردیف جدا است، مثل قبل"
    }

    /** وضعیت اولیهٔ پلیر: در حالت «انتخاب کیفیت» ثابت، وگرنه خودکار. */
    fun mode(context: Context): QualityMode =
        if (multiMode(context) == MultiQualityMode.ASK) QualityMode.MANUAL else QualityMode.AUTO

    fun mergeEnabled(context: Context): Boolean = multiMode(context) != MultiQualityMode.OFF

    /** آخرین کیفیتی که کاربر برای این کانال انتخاب کرده. */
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
