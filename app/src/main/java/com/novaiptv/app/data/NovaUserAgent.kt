package com.novaiptv.app.data

/** User-Agent پلی‌لیست فعال؛ برای دریافت لیست، EPG و پخش. */
object NovaUserAgent {
    private const val DEFAULT = "VLC/3.0.20 LibVLC/3.0.20"

    @Volatile
    var value: String = DEFAULT
        private set

    fun use(custom: String?) {
        // هدر HTTP فقط حروف ASCII قابل چاپ می‌پذیرد
        val clean = custom.orEmpty().filter { it in ' '..'~' }.trim()
        value = clean.ifEmpty { DEFAULT }
    }
}
