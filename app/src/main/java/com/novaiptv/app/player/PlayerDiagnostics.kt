package com.novaiptv.app.player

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

/** دلیل شکست پخش؛ UI از روی این نوع، پیام فارسی/انگلیسی را انتخاب می‌کند. */
sealed interface PlayError {
    data object NoNetwork : PlayError
    data object Timeout : PlayError
    data class Http(val code: Int) : PlayError
    data object Unplayable : PlayError
}

object PlayerDiagnostics {

    private const val USER_AGENT = "VLC/3.0.18 LibVLC/3.0.18"

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .callTimeout(8, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    fun isOnline(context: Context): Boolean {
        val cm = context.applicationContext
            .getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    /**
     * LibVLC کد خطای دقیق نمی‌دهد، پس بعد از شکست پخش یک درخواست سبک
     * (فقط هدر پاسخ) به همان آدرس می‌زنیم تا دلیل واقعی معلوم شود.
     */
    suspend fun classify(context: Context, url: String): PlayError =
        withContext(Dispatchers.IO) {
            if (!isOnline(context)) return@withContext PlayError.NoNetwork
            if (!url.startsWith("http", ignoreCase = true)) {
                return@withContext PlayError.Unplayable
            }
            try {
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", USER_AGENT)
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
