package com.novaiptv.app.data.epg

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.novaiptv.app.data.SecretStore
import org.json.JSONArray

/**
 * ذخیرهٔ فهرست مرتب‌شدهٔ منابع دلخواه EPG (پشتیبانی از چند آدرس XMLTV).
 * آدرس‌ها با [SecretStore] رمزنگاری می‌شوند تا اگر حاوی نام کاربری/رمز باشند محافظت شوند.
 */
object EpgSourcesPrefs {
    private const val PREFS_NAME = "epg_sources"
    private const val KEY_URLS = "urls"
    private const val KEY_PRESETS = "presets"

    /** منابع آمادهٔ iptv-epg.org (کد کشور). */
    val presets = listOf("ir", "tr", "uk", "de", "fr", "it", "es", "az", "am", "ae", "sa", "qa", "iq")

    fun presetUrl(code: String): String = "https://iptv-epg.org/files/epg-$code.xml.gz"

    fun enabledPresets(context: Context): Set<String> =
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getStringSet(KEY_PRESETS, null).orEmpty().toSet()

    fun togglePreset(context: Context, code: String) {
        val current = enabledPresets(context)
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_PRESETS, if (code in current) current - code else current + code)
            .apply()
        version++
    }

    /** آدرس منابع آمادهٔ روشن، به ترتیب ثابت. */
    fun presetUrls(context: Context): List<String> {
        val enabled = enabledPresets(context)
        return presets.filter { it in enabled }.map(::presetUrl)
    }

    @Volatile
    private var cached: List<String>? = null

    /** با هر تغییر فهرست افزایش می‌یابد تا صفحه تنظیمات فوراً به‌روز شود. */
    var version by mutableIntStateOf(0)
        private set

    /** تجزیهٔ متن ورودی کاربر به فهرست یکتای آدرس‌های معتبر http/https (جداشده با خط جدید، کاما یا فاصله). */
    fun parseInput(raw: String): List<String> =
        raw.split('\n', '\r', ',', ';', ' ', '\t')
            .asSequence()
            .map { it.trim() }
            .filter { it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true) }
            .distinct()
            .toList()

    fun getUrls(context: Context): List<String> {
        cached?.let { return it }
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_URLS, null) ?: return emptyList<String>().also { cached = it }
        val list = try {
            val arr = JSONArray(raw)
            val result = ArrayList<String>(arr.length())
            for (i in 0 until arr.length()) {
                val url = SecretStore.decrypt(arr.optString(i)).trim()
                if (url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)) {
                    if (url !in result) result.add(url)
                }
            }
            result
        } catch (e: Exception) {
            emptyList()
        }
        cached = list
        return list
    }

    fun saveUrls(context: Context, urls: List<String>) {
        val cleaned = urls.asSequence()
            .map { it.trim() }
            .filter { it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true) }
            .distinct()
            .toList()
        val arr = JSONArray()
        for (url in cleaned) arr.put(SecretStore.encrypt(url))
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_URLS, arr.toString())
            .apply()
        cached = cleaned
        version++
    }

    /** افزودن یک یا چند آدرس؛ تعداد آدرس‌های جدید اضافه‌شده را برمی‌گرداند. */
    fun addUrls(context: Context, raw: String): Int {
        val incoming = parseInput(raw)
        if (incoming.isEmpty()) return 0
        val current = getUrls(context).toMutableList()
        var added = 0
        for (url in incoming) {
            if (url !in current) {
                current.add(url)
                added++
            }
        }
        if (added > 0) saveUrls(context, current)
        return added
    }

    fun removeUrl(context: Context, url: String) {
        val current = getUrls(context)
        val next = current.filterNot { it == url }
        if (next.size != current.size) saveUrls(context, next)
    }

    fun moveUp(context: Context, index: Int) {
        val current = getUrls(context).toMutableList()
        if (index <= 0 || index >= current.size) return
        val item = current.removeAt(index)
        current.add(index - 1, item)
        saveUrls(context, current)
    }

    fun clear(context: Context) {
        if (getUrls(context).isNotEmpty()) {
            saveUrls(context, emptyList())
        }
    }

    /** بعد از بازیابی نسخه پشتیبان، کش حافظه پاک می‌شود تا مقادیر جدید خوانده شوند. */
    fun invalidateCache() {
        cached = null
        version++
    }
}
