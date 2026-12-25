package com.novaiptv.app.data

import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * کلاینت مشترک OkHttp برای کل برنامه تا ConnectionPool و Dispatcher
 * بین همهٔ بخش‌ها به اشتراک گذاشته شود و مصرف رم و ترد روی Android TV کم شود.
 */
object NovaHttpClient {
    val shared: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    /** کلاینت مشتق‌شده با timeout دلخواه که همچنان از pool و تردهای مشترک استفاده می‌کند. */
    fun withTimeouts(
        connectSec: Long = 15,
        readSec: Long = 15,
        writeSec: Long = 15,
        callSec: Long = 0,
        followRedirects: Boolean = true
    ): OkHttpClient = shared.newBuilder()
        .connectTimeout(connectSec, TimeUnit.SECONDS)
        .readTimeout(readSec, TimeUnit.SECONDS)
        .writeTimeout(writeSec, TimeUnit.SECONDS)
        .callTimeout(callSec, TimeUnit.SECONDS)
        .followRedirects(followRedirects)
        .build()
}
