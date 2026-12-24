package com.novaiptv.app.data.epg

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

/** تطبیق دستی EPG و اختلاف ساعت هر کانال (کلید: آدرس کانال). */
object ChannelEpgPrefs {
    private var matches: SharedPreferences? = null
    private var offsets: SharedPreferences? = null

    /** با هر تغییر زیاد می‌شود تا صفحه‌ها دوباره محاسبه کنند. */
    var version by mutableIntStateOf(0)
        private set

    fun load(context: Context) {
        matches = context.getSharedPreferences("epg_match", Context.MODE_PRIVATE)
        offsets = context.getSharedPreferences("epg_offset", Context.MODE_PRIVATE)
    }

    // آدرس کانال ممکن است رمز داشته باشد؛ فقط اثر انگشت آن ذخیره می‌شود
    private fun key(url: String): String =
        java.security.MessageDigest.getInstance("SHA-256")
            .digest(url.toByteArray())
            .joinToString("") { "%02x".format(it) }

    fun match(url: String): String? = matches?.let { it.getString(key(url), null) }

    fun offsetMinutes(url: String): Int = offsets?.let { it.getInt(key(url), 0) } ?: 0

    fun allMatches(): Set<String> =
        matches?.all?.values?.filterIsInstance<String>()?.toSet().orEmpty()

    fun setMatch(urls: Collection<String>, id: String?) {
        val editor = matches?.edit() ?: return
        urls.forEach { if (id == null) editor.remove(key(it)) else editor.putString(key(it), id) }
        editor.apply()
        version++
    }

    fun setOffset(urls: Collection<String>, minutes: Int) {
        val editor = offsets?.edit() ?: return
        urls.forEach { if (minutes == 0) editor.remove(key(it)) else editor.putInt(key(it), minutes) }
        editor.apply()
        version++
    }
}
