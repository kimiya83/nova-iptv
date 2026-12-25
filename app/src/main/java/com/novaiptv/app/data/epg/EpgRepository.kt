package com.novaiptv.app.data.epg

import com.novaiptv.app.data.NovaUserAgent
import android.content.Context
import android.net.Uri
import com.novaiptv.app.R
import com.novaiptv.app.data.Channel
import com.novaiptv.app.data.playlist.Playlist
import com.novaiptv.app.data.playlist.PlaylistType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream

/**
 * راهنمای برنامه‌ها (XMLTV). منبع‌ها به ترتیب:
 * ۱) آدرس دلخواه کاربر ۲) xmltv.php ارائه‌دهندهٔ Xtream ۳) آدرس url-tvg داخل هدر M3U.
 *
 * state و current بین همهٔ نمونه‌های کلاس مشترک است تا preload در Application
 * و صفحهٔ لایو/Guide یک داده را ببینند.
 */
class EpgRepository(context: Context) {

    private val appContext = context.applicationContext

    val state: StateFlow<EpgState> = Shared.state.asStateFlow()

    /** برای نمایش سریع در پلیر؛ اگر هنوز بارگذاری نشده باشد null است. */
    fun nowNext(channel: Channel, nowMs: Long = System.currentTimeMillis()): NowNext =
        Shared.current?.nowNext(channel, nowMs) ?: NowNext(null, null)

    /** فهرست برنامهٔ فعلی و برنامه‌های آیندهٔ یک کانال برای نمایش در دیالوگ EPG پلیر. */
    fun upcoming(channel: Channel, nowMs: Long = System.currentTimeMillis(), limit: Int = 20): List<EpgProgram> =
        Shared.current?.forChannel(channel)
            ?.filter { it.stop > nowMs }
            ?.take(limit)
            .orEmpty()

    internal companion object {
        const val TTL_MS = 6L * 3600_000L

        val client: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(90, TimeUnit.SECONDS)
                .build()
        }

        // بررسی Content-Type برای رد پاسخ‌های JSON/HTML
        internal fun isNonXmlContentType(contentType: String?): Boolean {
            val ct = contentType?.lowercase().orEmpty()
            return ct.contains("json") || ct.contains("html") || ct.contains("javascript")
        }

        // تشخیص شروع JSON با '{' یا '['
        internal fun isJsonFirstByte(b: Int): Boolean =
            b == '{'.code || b == '['.code

        // هش یکتای لیست کانال‌ها بر اساس شناسه، نام و نشانی
        internal fun computeChannelsHash(channels: List<Channel>): String {
            val digest = java.security.MessageDigest.getInstance("SHA-256")
            for (ch in channels) {
                digest.update(ch.tvgId.trim().lowercase().toByteArray(Charsets.UTF_8))
                digest.update(0.toByte())
                digest.update(ch.name.toByteArray(Charsets.UTF_8))
                digest.update(0.toByte())
                digest.update(ch.url.toByteArray(Charsets.UTF_8))
                digest.update(1.toByte())
            }
            return digest.digest().joinToString("") { "%02x".format(it) }.take(16)
        }
    }

    private object Shared {
        val mutex = Mutex()
        val state = MutableStateFlow<EpgState>(EpgState.Idle)
        @Volatile var current: EpgData? = null
        @Volatile var lastKey: String = ""
        @Volatile var lastListError: String? = null
    }

    /** آخرین خطای دریافت فهرست کانال‌های EPG برای نمایش به کاربر. */
    val lastListError: String? get() = Shared.lastListError

    sealed interface EpgChannelsResult {
        data class Success(val channels: List<Pair<String, String>>) : EpgChannelsResult
        data class Failed(val message: String) : EpgChannelsResult
    }

    /** کلید یکتای منبع EPG بر اساس پلی‌لیست، هش واقعی کانال‌ها و تطبیق‌های دستی. */
    private fun buildSourceKey(playlist: Playlist, channels: List<Channel>): String {
        val channelsHash = computeChannelsHash(channels)
        val matchesHash = ChannelEpgPrefs.allMatches()
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .sorted()
            .hashCode()
        return "${playlist.id}|${playlist.epgUrl}|${playlist.resolvedUrl().hashCode()}|$channelsHash|$matchesHash"
    }

    /**
     * اگر هنوز لود نشده، پلی‌لیست/کلید عوض شده یا منقضی شده، بارگذاری می‌کند.
     */
    suspend fun ensureLoaded(playlist: Playlist, channels: List<Channel>) {
        val sourceKey = buildSourceKey(playlist, channels)
        val s = Shared.state.value
        if (s is EpgState.Loading) return
        if (s is EpgState.Ready && Shared.lastKey == sourceKey) {
            val data = s.data
            if (System.currentTimeMillis() - data.loadedAt < TTL_MS) return
        }
        load(playlist, channels, force = false)
    }

    suspend fun load(playlist: Playlist, channels: List<Channel>, force: Boolean = false) {
        Shared.mutex.withLock {
            withContext(Dispatchers.IO) { loadLocked(playlist, channels, force) }
        }
    }

    /** همهٔ کانال‌های فایل EPG (شناسه و نام) برای تطبیق دستی؛ دلیل خطا در lastListError ذخیره می‌شود. */
    suspend fun listChannels(playlist: Playlist): List<Pair<String, String>> =
        when (val result = listChannelsWithError(playlist)) {
            is EpgChannelsResult.Success -> result.channels
            is EpgChannelsResult.Failed -> emptyList()
        }

    /** همهٔ کانال‌های فایل EPG همراه با پیام خطای دقیق در صورت شکست. */
    suspend fun listChannelsWithError(playlist: Playlist): EpgChannelsResult = withContext(Dispatchers.IO) {
        val custom = playlist.epgUrl.trim()
        val urls = (if (custom.startsWith("http", ignoreCase = true)) listOf(custom) else emptyList()) +
            autoSources(playlist)
        var firstError: String? = null
        for (url in urls) {
            try {
                val request = Request.Builder().url(url).header("User-Agent", NovaUserAgent.value).build()
                val found = client.newCall(request).execute().use { response ->
                    if (response.code != 200) throw HttpStatusException(response.code)
                    val body = response.body ?: throw IOException("empty body")
                    val stream = prepareXmlStream(response.header("Content-Type"), BufferedInputStream(body.byteStream(), 64 * 1024))
                    XmltvParser.listChannels(stream)
                }
                if (found.isNotEmpty()) {
                    Shared.lastListError = null
                    return@withContext EpgChannelsResult.Success(found)
                } else if (firstError == null) {
                    firstError = appContext.getString(R.string.epg_no_data)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: SocketTimeoutException) {
                if (firstError == null) firstError = appContext.getString(R.string.error_timeout)
            } catch (e: UnknownHostException) {
                if (firstError == null) firstError = appContext.getString(R.string.error_no_internet_dns)
            } catch (e: HttpStatusException) {
                if (firstError == null) firstError = appContext.getString(R.string.error_http_code, e.code)
            } catch (e: IOException) {
                if (firstError == null) firstError = appContext.getString(R.string.error_no_internet_dns)
            } catch (e: org.xmlpull.v1.XmlPullParserException) {
                if (firstError == null) firstError = appContext.getString(R.string.epg_invalid_format)
            } catch (e: OutOfMemoryError) {
                if (firstError == null) firstError = appContext.getString(R.string.epg_invalid_format)
            }
        }
        val error = firstError ?: appContext.getString(R.string.epg_no_data)
        Shared.lastListError = error
        EpgChannelsResult.Failed(error)
    }

    private suspend fun loadLocked(playlist: Playlist, channels: List<Channel>, force: Boolean) {
        val sourceKey = buildSourceKey(playlist, channels)
        val cacheFile = File(appContext.cacheDir, "epg_${playlist.id}.json")

        if (!force) {
            val cached = readCache(cacheFile, sourceKey)
            if (cached != null) {
                Shared.current = cached
                Shared.lastKey = sourceKey
                Shared.state.value = EpgState.Ready(cached)
                return
            }
            val inMemory = Shared.current
            if (inMemory != null && System.currentTimeMillis() - inMemory.loadedAt < TTL_MS &&
                Shared.state.value is EpgState.Ready && Shared.lastKey == sourceKey
            ) {
                return
            }
        }

        Shared.state.value = EpgState.Loading
        val wantedIds = channels.asSequence()
            .map { it.tvgId.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .toHashSet()
        // نرمال‌سازی شناسه‌های دستی تا با کلیدهای lowercase شده در XmltvParser تطبیق پیدا کنند
        wantedIds.addAll(
            ChannelEpgPrefs.allMatches()
                .map { it.trim().lowercase() }
                .filter { it.isNotEmpty() }
        )
        val wantedNames = channels.asSequence()
            .flatMap { ch -> sequenceOf(ch.name) + ch.variants.asSequence().map { it.name } }
            .map { normalizeChannelName(it) }
            .filter { it.isNotEmpty() }
            .toHashSet()
        val now = System.currentTimeMillis()

        var lastError: String? = null
        var result: XmltvResult? = null

        suspend fun tryUrls(urls: List<String>) {
            for (url in urls) {
                if (result != null) return
                try {
                    val r = download(url, wantedIds, wantedNames, now)
                    if (r.programs.isNotEmpty()) {
                        result = r
                    } else if (lastError == null) {
                        // دانلود OK بود ولی هیچ کانالی match نشد
                        lastError = appContext.getString(R.string.epg_no_match)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: SocketTimeoutException) {
                    // خطای منبع اول را بی‌شرط با خطای منبع بعدی بازنویسی نکن
                    if (lastError == null) lastError = appContext.getString(R.string.error_timeout)
                } catch (e: UnknownHostException) {
                    if (lastError == null) lastError = appContext.getString(R.string.error_no_internet_dns)
                } catch (e: HttpStatusException) {
                    if (lastError == null) lastError = appContext.getString(R.string.error_http_code, e.code)
                } catch (e: IOException) {
                    if (lastError == null) lastError = appContext.getString(R.string.error_no_internet_dns)
                } catch (e: org.xmlpull.v1.XmlPullParserException) {
                    if (lastError == null) lastError = appContext.getString(R.string.epg_invalid_format)
                } catch (e: OutOfMemoryError) {
                    if (lastError == null) lastError = appContext.getString(R.string.epg_invalid_format)
                }
            }
        }

        val custom = playlist.epgUrl.trim()
        if (custom.startsWith("http", ignoreCase = true)) tryUrls(listOf(custom))
        if (result == null) tryUrls(autoSources(playlist))

        val parsed = result
        if (parsed == null) {
            // پاک‌کردن دادهٔ قبلی تا ناهماهنگی بین state و nowNext ایجاد نشود
            Shared.current = null
            Shared.lastKey = ""
            Shared.state.value = EpgState.Failed(
                lastError ?: appContext.getString(R.string.epg_no_data)
            )
            return
        }

        val data = EpgData(parsed.programs, parsed.nameToId, now)
        Shared.current = data
        Shared.lastKey = sourceKey
        writeCache(cacheFile, sourceKey, data)
        Shared.state.value = EpgState.Ready(data)
    }

    private class HttpStatusException(val code: Int) : IOException("HTTP $code")

    private suspend fun autoSources(playlist: Playlist): List<String> {
        return when (playlist.type) {
            PlaylistType.XTREAM -> {
                val base = playlist.serverUrl.trim().trimEnd('/')
                val user = Uri.encode(playlist.username.trim())
                val pass = Uri.encode(playlist.password)
                // فقط xmltv.php خروجی XMLTV می‌دهد؛ get_simple_data_table خروجی JSON دارد و نیازمند stream_id است
                listOf(
                    "$base/xmltv.php?username=$user&password=$pass"
                )
            }
            PlaylistType.M3U -> headerEpgUrls(playlist.m3uUrl.trim())
        }
    }

    /** از خط اول M3U مقدار url-tvg یا x-tvg-url را می‌خواند (فقط چند کیلوبایت اول). */
    private fun headerEpgUrls(m3uUrl: String): List<String> {
        if (!m3uUrl.startsWith("http", ignoreCase = true)) return emptyList()
        return try {
            val request = Request.Builder().url(m3uUrl).header("User-Agent", NovaUserAgent.value).build()
            client.newCall(request).execute().use { response ->
                if (response.code != 200) return@use emptyList()
                val line = response.body?.charStream()?.buffered()?.use { reader ->
                    val buf = CharArray(8192)
                    val n = reader.read(buf)
                    if (n <= 0) "" else String(buf, 0, n).lineSequence().firstOrNull().orEmpty()
                }.orEmpty()
                val match = Regex(
                    """(?:url-tvg|x-tvg-url|tvg-url)\s*=\s*"([^"]+)"""",
                    RegexOption.IGNORE_CASE
                ).find(line)
                    ?: Regex(
                        """(?:url-tvg|x-tvg-url|tvg-url)\s*=\s*([^\s,]+)""",
                        RegexOption.IGNORE_CASE
                    ).find(line)
                match?.groupValues?.get(1)
                    ?.split(',')
                    ?.map { it.trim().trim('"') }
                    ?.filter { it.startsWith("http", ignoreCase = true) }
                    .orEmpty()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            emptyList()
        }
    }

    private suspend fun download(
        url: String,
        wantedIds: Set<String>,
        wantedNames: Set<String>,
        nowMs: Long
    ): XmltvResult {
        val request = Request.Builder().url(url).header("User-Agent", NovaUserAgent.value).build()
        return client.newCall(request).execute().use { response ->
            if (response.code != 200) throw HttpStatusException(response.code)
            val body = response.body ?: throw IOException("empty body")
            val stream = prepareXmlStream(response.header("Content-Type"), BufferedInputStream(body.byteStream(), 64 * 1024))
            XmltvParser.parse(stream, wantedIds, wantedNames, nowMs)
        }
    }

    /** بررسی Content-Type و بایت‌های ابتدایی تا پاسخ JSON/HTML اشتباهاً به XmltvParser داده نشود. */
    private fun prepareXmlStream(contentType: String?, raw: BufferedInputStream): InputStream {
        if (isNonXmlContentType(contentType)) {
            throw org.xmlpull.v1.XmlPullParserException("قالب پاسخ XML نیست: $contentType")
        }
        val unwrapped = maybeGunzip(raw)
        val buffered = if (unwrapped is BufferedInputStream) unwrapped else BufferedInputStream(unwrapped, 64 * 1024)
        buffered.mark(256)
        var firstNonSpace = -1
        for (i in 0 until 256) {
            val b = buffered.read()
            if (b == -1) break
            if (b != ' '.code && b != '\t'.code && b != '\r'.code && b != '\n'.code && b != 0xEF && b != 0xBB && b != 0xBF) {
                firstNonSpace = b
                break
            }
        }
        buffered.reset()
        if (isJsonFirstByte(firstNonSpace)) {
            throw org.xmlpull.v1.XmlPullParserException("پاسخ JSON به جای XMLTV دریافت شد")
        }
        return buffered
    }

    private fun maybeGunzip(input: BufferedInputStream): InputStream {
        input.mark(2)
        val b0 = input.read()
        val b1 = input.read()
        input.reset()
        return if (b0 == 0x1f && b1 == 0x8b) GZIPInputStream(input, 64 * 1024) else input
    }

    // ---------- کش روی دیسک ----------

    private fun readCache(file: File, sourceKey: String): EpgData? {
        if (!file.exists()) return null
        return try {
            val root = JSONObject(file.readText(Charsets.UTF_8))
            if (root.optString("key") != sourceKey) return null
            val loadedAt = root.optLong("loadedAt", 0L)
            if (System.currentTimeMillis() - loadedAt > TTL_MS) return null

            val programs = HashMap<String, List<EpgProgram>>()
            val pObj = root.getJSONObject("programs")
            val keys = pObj.keys()
            while (keys.hasNext()) {
                val id = keys.next()
                val arr = pObj.getJSONArray(id)
                val list = ArrayList<EpgProgram>(arr.length())
                for (i in 0 until arr.length()) {
                    val a = arr.getJSONArray(i)
                    list.add(EpgProgram(a.getLong(0), a.getLong(1), a.getString(2), a.optString(3)))
                }
                programs[id] = list
            }
            val names = HashMap<String, String>()
            val nObj = root.optJSONObject("names")
            if (nObj != null) {
                val nk = nObj.keys()
                while (nk.hasNext()) {
                    val k = nk.next()
                    names[k] = nObj.getString(k)
                }
            }
            Shared.lastKey = sourceKey
            EpgData(programs, names, loadedAt)
        } catch (e: OutOfMemoryError) {
            // کش بسیار بزرگ یا خراب است؛ نادیده گرفته می‌شود تا از شبکه دریافت شود
            null
        } catch (e: Exception) {
            null
        }
    }

    private fun writeCache(file: File, sourceKey: String, data: EpgData) {
        val temp = File(file.parentFile, file.name + ".tmp")
        try {
            val programs = JSONObject()
            for ((id, list) in data.programs) {
                val arr = JSONArray()
                for (p in list) {
                    arr.put(JSONArray().put(p.start).put(p.stop).put(p.title).put(p.desc))
                }
                programs.put(id, arr)
            }
            val names = JSONObject()
            for ((k, v) in data.nameToId) names.put(k, v)
            val root = JSONObject()
                .put("key", sourceKey)
                .put("loadedAt", data.loadedAt)
                .put("programs", programs)
                .put("names", names)
            temp.writeText(root.toString(), Charsets.UTF_8)
            if (!temp.renameTo(file)) {
                temp.copyTo(file, overwrite = true)
                temp.delete()
            }
        } catch (e: OutOfMemoryError) {
            // هنگام کمبود حافظه، فایل موقت حذف می‌شود تا کش خراب نماند
            temp.delete()
        } catch (e: Exception) {
            // کش اختیاری است
            temp.delete()
        }
    }
}
