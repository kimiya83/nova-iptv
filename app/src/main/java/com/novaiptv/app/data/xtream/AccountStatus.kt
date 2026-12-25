package com.novaiptv.app.data.xtream

import android.content.Context
import com.novaiptv.app.data.NovaHttpClient
import com.novaiptv.app.data.NovaUserAgent
import com.novaiptv.app.data.playlist.Playlist
import com.novaiptv.app.data.playlist.PlaylistRepository
import com.novaiptv.app.data.playlist.PlaylistType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** تاریخ پایان اشتراک لیست فعال، برای صفحه‌ی اصلی. */
object AccountStatus {

    sealed interface Expiry {
        data class At(val millis: Long) : Expiry
        data object Unlimited : Expiry
        data object Unavailable : Expiry
    }

    // اشتراک‌گذاری ConnectionPool و Dispatcher با بقیه بخش‌ها
    private val client by lazy {
        NovaHttpClient.withTimeouts(callSec = 20)
    }

    // با هر بار برگشتن به صفحه‌ی اصلی دوباره از سرور پرسیده نشود
    private const val CACHE_MS = 10 * 60_000L
    private var cachedKey = ""
    private var cachedAt = 0L
    private var cached: Expiry = Expiry.Unavailable

    suspend fun load(context: Context): Expiry {
        val repo = PlaylistRepository(context.applicationContext)
        repo.load()
        val list = repo.playlists.value
        val active = list.firstOrNull { it.id == repo.activeId.value } ?: list.firstOrNull()
        val url = active?.let { apiUrl(it) } ?: return Expiry.Unavailable
        val key = url.toString()
        val now = System.currentTimeMillis()
        if (key == cachedKey && now - cachedAt < CACHE_MS) return cached

        val result = withContext(Dispatchers.IO) { fetch(url) }
        if (result != Expiry.Unavailable) {
            cachedKey = key
            cachedAt = now
            cached = result
        }
        return result
    }

    /** لیست Xtream، یا لینک M3U از نوع get.php?username=…&password=… */
    private fun apiUrl(playlist: Playlist): HttpUrl? {
        if (playlist.type == PlaylistType.XTREAM) {
            return (playlist.serverUrl.trim().trimEnd('/') + "/player_api.php").toHttpUrlOrNull()
                ?.newBuilder()
                ?.addQueryParameter("username", playlist.username.trim())
                ?.addQueryParameter("password", playlist.password)
                ?.build()
        }
        val m3u = playlist.m3uUrl.trim().toHttpUrlOrNull() ?: return null
        if (m3u.pathSegments.lastOrNull() != "get.php") return null
        val user = m3u.queryParameter("username") ?: return null
        val pass = m3u.queryParameter("password") ?: return null
        return m3u.newBuilder()
            .setPathSegment(m3u.pathSize - 1, "player_api.php")
            .query(null)
            .addQueryParameter("username", user)
            .addQueryParameter("password", pass)
            .build()
    }

    private fun fetch(url: HttpUrl): Expiry = runCatching {
        val request = Request.Builder().url(url).header("User-Agent", NovaUserAgent.value).build()
        client.newCall(request).execute().use { response ->
            val user = response.body?.string()
                ?.takeIf { response.isSuccessful }
                ?.let { JSONObject(it).optJSONObject("user_info") }
            if (user == null || user.optString("auth") == "0") {
                Expiry.Unavailable
            } else {
                user.optString("exp_date").toLongOrNull()
                    ?.let { Expiry.At(it * 1000) }
                    ?: Expiry.Unlimited
            }
        }
    }.getOrDefault(Expiry.Unavailable)
}
