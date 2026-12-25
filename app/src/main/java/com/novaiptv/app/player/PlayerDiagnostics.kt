package com.novaiptv.app.player

import com.novaiptv.app.data.NovaHttpClient
import com.novaiptv.app.data.NovaUserAgent
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

/** دلیل شکست پخش. */
sealed class PlayError {
    object NoNetwork : PlayError()
    object Timeout : PlayError()
    object Unplayable : PlayError()
    class Http(val code: Int) : PlayError()
}

object PlayerDiagnostics {

    // اشتراک‌گذاری pool و تردها با بقیه بخش‌ها با timeout کوتاه برای تشخیص خطای پخش
    private val client: OkHttpClient by lazy {
        NovaHttpClient.withTimeouts(
            connectSec = 6,
            readSec = 6,
            callSec = 8,
            followRedirects = true
        )
    }

    fun isOnline(context: Context): Boolean {
        return try {
            val cm = context.applicationContext
                .getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val caps = cm.getNetworkCapabilities(cm.activeNetwork)
            caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (e: Exception) {
            true
        }
    }

    /** بعد از شکست پخش، با یک درخواست سبک (فقط هدر) دلیل را حدس می‌زند. */
    suspend fun classify(context: Context, url: String): PlayError =
        withContext(Dispatchers.IO) {
            if (!isOnline(context)) return@withContext PlayError.NoNetwork
            if (!url.startsWith("http", ignoreCase = true)) {
                return@withContext PlayError.Unplayable
            }
            try {
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", NovaUserAgent.value)
                    .build()
                client.newCall(request).execute().use { response ->
                    val code = response.code
                    if (code in 400..599) PlayError.Http(code) else PlayError.Unplayable
                }
            } catch (e: SocketTimeoutException) {
                PlayError.Timeout
            } catch (e: UnknownHostException) {
                PlayError.NoNetwork
            } catch (e: IOException) {
                if (isOnline(context)) PlayError.Unplayable else PlayError.NoNetwork
            } catch (e: IllegalArgumentException) {
                PlayError.Unplayable
            }
        }
}
