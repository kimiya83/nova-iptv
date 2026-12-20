package com.novaiptv.app.data.xtream

import android.content.Context
import android.net.Uri
import com.novaiptv.app.R
import com.novaiptv.app.data.playlist.Playlist
import com.novaiptv.app.data.playlist.PlaylistType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

sealed class VodResult<out T> {
    data class Success<T>(val data: T) : VodResult<T>()
    data class Error(val message: String) : VodResult<Nothing>()
}

/**
 * فیلم‌ها و سریال‌های لیست Xtream Codes از player_api.php.
 * برای صرفه‌جویی در حافظه (تلویزیون ۱٫۵ گیگ)، فهرست هر دسته جداگانه دریافت می‌شود.
 */
class VodRepository(context: Context) {

    private val appContext = context.applicationContext

    private companion object {
        const val USER_AGENT = "VLC/3.0.20 LibVLC/3.0.20"

        val client: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(40, TimeUnit.SECONDS)
                .build()
        }

        // کش حافظه: کلید شامل شناسهٔ لیست، عملیات و دسته است.
        val cache = ConcurrentHashMap<String, Any>()
    }

    // ---------- آدرس پخش ----------

    fun movieUrl(playlist: Playlist, movie: Movie): String =
        streamUrl(playlist, "movie", movie.id, movie.ext)

    fun episodeUrl(playlist: Playlist, episode: Episode): String =
        streamUrl(playlist, "series", episode.id, episode.ext)

    private fun streamUrl(playlist: Playlist, kind: String, id: String, ext: String): String {
        val base = playlist.serverUrl.trim().trimEnd('/')
        val user = Uri.encode(playlist.username.trim())
        val pass = Uri.encode(playlist.password)
        val e = ext.trim().ifBlank { "mp4" }
        return "$base/$kind/$user/$pass/$id.$e"
    }

    // ---------- فهرست‌ها ----------

    suspend fun movieCategories(playlist: Playlist, force: Boolean = false) =
        categories(playlist, "get_vod_categories", force)

    suspend fun seriesCategories(playlist: Playlist, force: Boolean = false) =
        categories(playlist, "get_series_categories", force)

    suspend fun movies(
        playlist: Playlist,
        categoryId: String,
        force: Boolean = false
    ): VodResult<List<Movie>> {
        val key = "${playlist.id}|vod|$categoryId"
        cachedList<Movie>(key, force)?.let { return VodResult.Success(it) }
        return when (val r = fetchArray(playlist, "get_vod_streams", mapOf("category_id" to categoryId))) {
            is VodResult.Error -> r
            is VodResult.Success -> {
                val list = r.data.objects().mapNotNull { o ->
                    val id = o.str("stream_id")
                    if (id.isBlank()) null else Movie(
                        id = id,
                        name = o.str("name").ifBlank { id },
                        poster = o.str("stream_icon"),
                        rating = o.str("rating"),
                        ext = o.str("container_extension").ifBlank { "mp4" },
                        categoryId = o.str("category_id")
                    )
                }
                cache[key] = list
                VodResult.Success(list)
            }
        }
    }

    suspend fun series(
        playlist: Playlist,
        categoryId: String,
        force: Boolean = false
    ): VodResult<List<Series>> {
        val key = "${playlist.id}|series|$categoryId"
        cachedList<Series>(key, force)?.let { return VodResult.Success(it) }
        return when (val r = fetchArray(playlist, "get_series", mapOf("category_id" to categoryId))) {
            is VodResult.Error -> r
            is VodResult.Success -> {
                val list = r.data.objects().mapNotNull { o ->
                    val id = o.str("series_id")
                    if (id.isBlank()) null else Series(
                        id = id,
                        name = o.str("name").ifBlank { id },
                        cover = o.str("cover"),
                        plot = o.str("plot"),
                        genre = o.str("genre"),
                        rating = o.str("rating"),
                        year = yearOf(o.str("releaseDate").ifBlank { o.str("release_date") }),
                        categoryId = o.str("category_id")
                    )
                }
                cache[key] = list
                VodResult.Success(list)
            }
        }
    }

    // ---------- جزئیات ----------

    suspend fun movieInfo(playlist: Playlist, movie: Movie): VodResult<MovieInfo> {
        val key = "${playlist.id}|vodinfo|${movie.id}"
        (cache[key] as? MovieInfo)?.let { return VodResult.Success(it) }
        return when (val r = fetchObject(playlist, "get_vod_info", mapOf("vod_id" to movie.id))) {
            is VodResult.Error -> r
            is VodResult.Success -> {
                val info = r.data.optJSONObject("info") ?: JSONObject()
                val result = MovieInfo(
                    plot = info.str("plot").ifBlank { info.str("description") },
                    genre = info.str("genre"),
                    year = yearOf(info.str("releasedate").ifBlank { info.str("release_date") }),
                    duration = info.str("duration"),
                    cast = info.str("cast").ifBlank { info.str("actors") },
                    director = info.str("director"),
                    poster = info.str("movie_image").ifBlank { info.str("cover_big") }
                )
                cache[key] = result
                VodResult.Success(result)
            }
        }
    }

    suspend fun seriesDetail(playlist: Playlist, series: Series): VodResult<SeriesDetail> {
        val key = "${playlist.id}|seriesinfo|${series.id}"
        (cache[key] as? SeriesDetail)?.let { return VodResult.Success(it) }
        return when (val r = fetchObject(playlist, "get_series_info", mapOf("series_id" to series.id))) {
            is VodResult.Error -> r
            is VodResult.Success -> {
                val root = r.data
                val info = root.optJSONObject("info")
                val fullSeries = if (info != null) {
                    series.copy(
                        plot = info.str("plot").ifBlank { series.plot },
                        genre = info.str("genre").ifBlank { series.genre },
                        rating = info.str("rating").ifBlank { series.rating },
                        year = yearOf(info.str("releaseDate")).ifBlank { series.year },
                        cover = info.str("cover").ifBlank { series.cover }
                    )
                } else {
                    series
                }

                val episodes = ArrayList<Episode>()
                when (val raw = root.opt("episodes")) {
                    is JSONObject -> {
                        val keys = raw.keys()
                        while (keys.hasNext()) {
                            val seasonKey = keys.next()
                            val arr = raw.optJSONArray(seasonKey) ?: continue
                            parseEpisodes(arr, seasonKey.toIntOrNull() ?: 1, episodes)
                        }
                    }
                    is JSONArray -> {
                        for (i in 0 until raw.length()) {
                            val arr = raw.optJSONArray(i) ?: continue
                            parseEpisodes(arr, i + 1, episodes)
                        }
                    }
                    else -> Unit
                }
                val sorted = episodes.sortedWith(compareBy({ it.season }, { it.number }))
                val seasons = sorted.map { it.season }.distinct()
                val detail = SeriesDetail(fullSeries, seasons, sorted)
                cache[key] = detail
                VodResult.Success(detail)
            }
        }
    }

    private fun parseEpisodes(arr: JSONArray, defaultSeason: Int, out: MutableList<Episode>) {
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.str("id")
            if (id.isBlank()) continue
            val info = o.optJSONObject("info")
            val number = o.str("episode_num").toIntOrNull() ?: (i + 1)
            out.add(
                Episode(
                    id = id,
                    season = o.str("season").toIntOrNull() ?: defaultSeason,
                    number = number,
                    title = o.str("title").ifBlank { "E$number" },
                    ext = o.str("container_extension").ifBlank { "mp4" },
                    plot = info?.str("plot").orEmpty(),
                    duration = info?.str("duration").orEmpty(),
                    image = info?.str("movie_image").orEmpty()
                )
            )
        }
    }

    // ---------- شبکه ----------

    private suspend fun categories(
        playlist: Playlist,
        action: String,
        force: Boolean
    ): VodResult<List<VodCategory>> {
        val key = "${playlist.id}|$action"
        cachedList<VodCategory>(key, force)?.let { return VodResult.Success(it) }
        return when (val r = fetchArray(playlist, action, emptyMap())) {
            is VodResult.Error -> r
            is VodResult.Success -> {
                val list = r.data.objects().mapNotNull { o ->
                    val id = o.str("category_id")
                    if (id.isBlank()) null else VodCategory(id, o.str("category_name").ifBlank { id })
                }
                cache[key] = list
                VodResult.Success(list)
            }
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun <T> cachedList(key: String, force: Boolean): List<T>? {
        if (force) return null
        return cache[key] as? List<T>
    }

    private suspend fun fetchArray(
        playlist: Playlist,
        action: String,
        params: Map<String, String>
    ): VodResult<JSONArray> {
        return when (val r = fetch(playlist, action, params)) {
            is VodResult.Error -> r
            is VodResult.Success -> {
                val v = r.data
                if (v is JSONArray) VodResult.Success(v) else invalid()
            }
        }
    }

    private suspend fun fetchObject(
        playlist: Playlist,
        action: String,
        params: Map<String, String>
    ): VodResult<JSONObject> {
        return when (val r = fetch(playlist, action, params)) {
            is VodResult.Error -> r
            is VodResult.Success -> {
                val v = r.data
                if (v is JSONObject) VodResult.Success(v) else invalid()
            }
        }
    }

    private fun invalid(): VodResult.Error =
        VodResult.Error(appContext.getString(R.string.error_invalid_playlist_format))

    private suspend fun fetch(
        playlist: Playlist,
        action: String,
        params: Map<String, String>
    ): VodResult<Any> = withContext(Dispatchers.IO) {
        if (playlist.type != PlaylistType.XTREAM) return@withContext invalid()

        val base = (playlist.serverUrl.trim().trimEnd('/') + "/player_api.php").toHttpUrlOrNull()
            ?: return@withContext invalid()
        val url = base.newBuilder()
            .addQueryParameter("username", playlist.username.trim())
            .addQueryParameter("password", playlist.password)
            .addQueryParameter("action", action)
            .apply { params.forEach { (k, v) -> addQueryParameter(k, v) } }
            .build()

        try {
            val request = Request.Builder().url(url).header("User-Agent", USER_AGENT).build()
            client.newCall(request).execute().use { response ->
                if (response.code != 200) {
                    return@withContext VodResult.Error(
                        appContext.getString(R.string.error_http_code, response.code)
                    )
                }
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) return@withContext invalid()
                val value = JSONTokener(body).nextValue()
                if (value is JSONArray || value is JSONObject) {
                    VodResult.Success(value)
                } else {
                    invalid()
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: SocketTimeoutException) {
            VodResult.Error(appContext.getString(R.string.error_timeout))
        } catch (e: UnknownHostException) {
            VodResult.Error(appContext.getString(R.string.error_no_internet_dns))
        } catch (e: IOException) {
            VodResult.Error(appContext.getString(R.string.error_no_internet_dns))
        } catch (e: org.json.JSONException) {
            invalid()
        } catch (e: OutOfMemoryError) {
            invalid()
        }
    }

    // ---------- کمکی‌ها ----------

    private fun JSONArray.objects(): List<JSONObject> = buildList(length()) {
        for (i in 0 until length()) optJSONObject(i)?.let { add(it) }
    }

    /** مقدار متنی امن؛ null و "null" را خالی می‌کند. */
    private fun JSONObject.str(name: String): String {
        if (isNull(name)) return ""
        val v = optString(name, "").trim()
        return if (v.equals("null", ignoreCase = true)) "" else v
    }

    private fun yearOf(date: String): String {
        val m = Regex("(19|20)\\d{2}").find(date)
        return m?.value.orEmpty()
    }
}
