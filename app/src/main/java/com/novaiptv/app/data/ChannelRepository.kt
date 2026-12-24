package com.novaiptv.app.data

import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.Mutex
import android.content.Context
import com.novaiptv.app.R
import com.novaiptv.app.data.playlist.Playlist
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

enum class ChannelErrorType {
    NO_INTERNET_OR_DNS,
    TIMEOUT,
    HTTP_ERROR,
    INVALID_FORMAT
}

class ChannelRepository(context: Context) {

    private val appContext = context.applicationContext

    sealed class Result {
        data class Success(val channels: List<Channel>) : Result()
        data class Error(
            val type: ChannelErrorType,
            val message: String,
            val httpCode: Int? = null
        ) : Result()
    }

    private companion object {


        val httpClient: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .writeTimeout(15, TimeUnit.SECONDS)
                .build()
        }

        // کش موقت حافظه تا با برگشت از پلیر یا تغییر زبان، لیست بزرگ دوباره دانلود نشود.
        val channelCache = ConcurrentHashMap<String, List<Channel>>()

        /** جلوی خواندن هم‌زمان کش دیسک (پیش‌بارگذاری و صفحهٔ لایو) را می‌گیرد. */
        val diskLock = Mutex()

        /** زمان دانلود هر لیست، برای تشخیص قدیمی شدن آن. */
        val fetchedAt = ConcurrentHashMap<String, Long>()

        class Edited(val source: List<Channel>, val edits: Any, val result: List<Channel>)

        @Volatile
        var lastEdited: Edited? = null

        val refreshing: MutableSet<String> = ConcurrentHashMap.newKeySet()
        val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }

    /** لیست را با ویرایش‌های کاربر (پنهان، حذف، انتقال، ترتیب دسته‌ها) برمی‌گرداند. */
    private fun edited(playlistId: String, channels: List<Channel>, applyEdits: Boolean): List<Channel> =
        if (!applyEdits) channels else {
            // تا وقتی لیست و ویرایش‌ها عوض نشده‌اند همان نتیجه برمی‌گردد (ادغام هم دوباره انجام نمی‌شود)
            val edits = ChannelEditsStore.of(appContext).editsFor(playlistId)
            val last = lastEdited
            if (last != null && last.source === channels && last.edits === edits) {
                last.result
            } else {
                edits.applyTo(channels).also { lastEdited = Edited(channels, edits, it) }
            }
        }

    /**
     * [applyEdits] = false فقط برای صفحه‌ی «مدیریت کانال‌ها» است که باید کانال‌های پنهان و حذف‌شده را هم ببیند.
     * کش حافظه همیشه لیست خام را نگه می‌دارد.
     */
    suspend fun fetchChannels(
        playlist: Playlist,
        forceRefresh: Boolean = false,
        applyEdits: Boolean = true
    ): Result = withContext(Dispatchers.IO) {
        val url = playlist.resolvedUrl()
        val cacheKey = "${playlist.id}|$url"

        if (!forceRefresh) {
            channelCache[cacheKey]?.let { cached ->
                // برنامهٔ تلویزیون ممکن است روزها باز بماند؛ سن لیست اینجا هم بررسی می‌شود
                val at = fetchedAt[cacheKey]
                if (at != null && isStale(at)) refreshInBackground(url, playlist.id, cacheKey)
                return@withContext Result.Success(edited(playlist.id, cached, applyEdits))
            }
        }

        if (url.isBlank()) {
            return@withContext Result.Error(
                type = ChannelErrorType.INVALID_FORMAT,
                message = appContext.getString(R.string.error_invalid_playlist_format)
            )
        }

        // کش دیسک فوراً نمایش داده می‌شود؛ اگر قدیمی باشد در پس‌زمینه به‌روز می‌شود.
        val disk = if (forceRefresh) {
            null
        } else {
            diskLock.withLock {
                channelCache[cacheKey]?.let {
                    return@withContext Result.Success(edited(playlist.id, it, applyEdits))
                }
                ChannelDiskCache.read(appContext, playlist.id, url)
                    ?.also {
                        channelCache[cacheKey] = it.channels
                        fetchedAt[cacheKey] = it.savedAt
                    }
            }
        }
        if (disk != null) {
            if (isStale(disk.savedAt)) {
                refreshInBackground(url, playlist.id, cacheKey)
            }
            return@withContext Result.Success(edited(playlist.id, disk.channels, applyEdits))
        }

        download(url, playlist.id, cacheKey, applyEdits)
    }

    private fun isStale(savedAt: Long): Boolean =
        System.currentTimeMillis() - savedAt !in 0 until RefreshPrefs.millis(appContext)

    private fun refreshInBackground(url: String, playlistId: String, cacheKey: String) {
        if (!refreshing.add(cacheKey)) return
        backgroundScope.launch {
            try {
                // A failed refresh keeps the cached list.
                runCatching { download(url, playlistId, cacheKey, applyEdits = false) }
            } finally {
                refreshing.remove(cacheKey)
            }
        }
    }

    private fun download(url: String, playlistId: String, cacheKey: String, applyEdits: Boolean): Result {
        return try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", NovaUserAgent.value)
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (response.code != 200) {
                    return Result.Error(
                        type = ChannelErrorType.HTTP_ERROR,
                        message = appContext.getString(R.string.error_http_code, response.code),
                        httpCode = response.code
                    )
                }

                val body = response.body ?: return Result.Error(
                    type = ChannelErrorType.INVALID_FORMAT,
                    message = appContext.getString(R.string.error_invalid_playlist_format)
                )

                val channels = body.byteStream()
                    .bufferedReader(Charsets.UTF_8)
                    .use { reader -> M3uParser.parse(reader) }

                if (channels.isEmpty()) {
                    return Result.Error(
                        type = ChannelErrorType.INVALID_FORMAT,
                        message = appContext.getString(R.string.error_invalid_playlist_format)
                    )
                }

                channelCache[cacheKey] = channels
                fetchedAt[cacheKey] = System.currentTimeMillis()
                ChannelDiskCache.write(appContext, playlistId, url, channels)
                Result.Success(edited(playlistId, channels, applyEdits))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: SocketTimeoutException) {
            Result.Error(
                type = ChannelErrorType.TIMEOUT,
                message = appContext.getString(R.string.error_timeout)
            )
        } catch (e: UnknownHostException) {
            Result.Error(
                type = ChannelErrorType.NO_INTERNET_OR_DNS,
                message = appContext.getString(R.string.error_no_internet_dns)
            )
        } catch (e: ConnectException) {
            Result.Error(
                type = ChannelErrorType.NO_INTERNET_OR_DNS,
                message = appContext.getString(R.string.error_no_internet_dns)
            )
        } catch (e: NoRouteToHostException) {
            Result.Error(
                type = ChannelErrorType.NO_INTERNET_OR_DNS,
                message = appContext.getString(R.string.error_no_internet_dns)
            )
        } catch (e: IllegalArgumentException) {
            Result.Error(
                type = ChannelErrorType.INVALID_FORMAT,
                message = appContext.getString(R.string.error_invalid_playlist_format)
            )
        } catch (e: IOException) {
            Result.Error(
                type = ChannelErrorType.NO_INTERNET_OR_DNS,
                message = appContext.getString(R.string.error_no_internet_dns)
            )
        }
    }
}
