package com.novaiptv.app.data.user

import android.content.Context
import com.novaiptv.app.data.Channel
import com.novaiptv.app.data.ChannelVariant
import com.novaiptv.app.data.SecretStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class SavedChannel(
    val playlistId: String,
    val name: String,
    val url: String,
    val group: String = "",
    val savedAt: Long = 0L,
    val logo: String = "",
    val variants: List<ChannelVariant> = emptyList()
)

class UserDataRepository(context: Context) {

    private val appContext = context.applicationContext
    private val mutex = Mutex()

    private val _favorites = MutableStateFlow<List<SavedChannel>>(emptyList())
    val favorites: StateFlow<List<SavedChannel>> = _favorites.asStateFlow()

    private val _history = MutableStateFlow<List<SavedChannel>>(emptyList())
    val history: StateFlow<List<SavedChannel>> = _history.asStateFlow()

    private val _isLoaded = MutableStateFlow(false)
    val isLoaded: StateFlow<Boolean> = _isLoaded.asStateFlow()

    suspend fun load() = withContext(Dispatchers.IO) {
        mutex.withLock {
            loadLocked()
        }
    }

    suspend fun toggleFavorite(playlistId: String, channel: Channel): Boolean =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                ensureLoadedLocked()
                if (channel.url.isBlank()) return@withContext false

                val current = _favorites.value
                val exists = current.any { it.playlistId == playlistId && it.url == channel.url }
                val nextFavorites = if (exists) {
                    current.filterNot { it.playlistId == playlistId && it.url == channel.url }
                } else {
                    val entry = SavedChannel(
                        playlistId = playlistId,
                        name = channel.name,
                        url = channel.url,
                        group = channel.group,
                        savedAt = System.currentTimeMillis(),
                        logo = channel.logo,
                        variants = channel.variants
                    )
                    listOf(entry) + current
                }

                writeStateToDisk(nextFavorites, _history.value)
                _favorites.value = nextFavorites
                !exists
            }
        }

    suspend fun addToHistory(playlistId: String, channel: Channel) = withContext(Dispatchers.IO) {
        mutex.withLock {
            ensureLoadedLocked()
            if (channel.url.isBlank()) return@withContext

            val entry = SavedChannel(
                playlistId = playlistId,
                name = channel.name,
                url = channel.url,
                group = channel.group,
                savedAt = System.currentTimeMillis(),
                logo = channel.logo,
                variants = channel.variants
            )
            val filtered = _history.value.filterNot {
                it.playlistId == playlistId && it.url == channel.url
            }
            val nextHistory = (listOf(entry) + filtered).take(MAX_HISTORY)

            writeStateToDisk(_favorites.value, nextHistory)
            _history.value = nextHistory
        }
    }

    suspend fun clearHistory() = withContext(Dispatchers.IO) {
        mutex.withLock {
            ensureLoadedLocked()
            if (_history.value.isEmpty()) return@withLock

            writeStateToDisk(_favorites.value, emptyList())
            _history.value = emptyList()
        }
    }

    /** افزودن گروهی به علاقه‌مندی‌ها؛ موارد موجود تکرار نمی‌شوند. تعداد افزوده‌شده را برمی‌گرداند. */
    suspend fun addFavorites(playlistId: String, channels: List<Channel>): Int = withContext(Dispatchers.IO) {
        mutex.withLock {
            ensureLoadedLocked()
            val existing = _favorites.value.filter { it.playlistId == playlistId }.map { it.url }.toHashSet()
            val now = System.currentTimeMillis()
            val added = channels.filter { it.url !in existing }.map {
                SavedChannel(
                    playlistId = playlistId,
                    name = it.name,
                    url = it.url,
                    group = it.group,
                    savedAt = now,
                    logo = it.logo,
                    variants = it.variants
                )
            }
            if (added.isNotEmpty()) {
                val next = _favorites.value + added
                writeStateToDisk(next, _history.value)
                _favorites.value = next
            }
            added.size
        }
    }

    suspend fun removeFromHistory(playlistId: String, url: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            ensureLoadedLocked()
            val next = _history.value.filterNot { it.playlistId == playlistId && it.url == url }
            writeStateToDisk(_favorites.value, next)
            _history.value = next
        }
    }

    suspend fun removeFavoritesOfPlaylist(playlistId: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            ensureLoadedLocked()
            val current = _favorites.value
            val nextFavorites = current.filterNot { it.playlistId == playlistId }
            if (nextFavorites.size == current.size) return@withLock

            writeStateToDisk(nextFavorites, _history.value)
            _favorites.value = nextFavorites
        }
    }

    suspend fun removePlaylistData(playlistId: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            ensureLoadedLocked()
            val nextFavorites = _favorites.value.filterNot { it.playlistId == playlistId }
            val nextHistory = _history.value.filterNot { it.playlistId == playlistId }
            writeStateToDisk(nextFavorites, nextHistory)
            _favorites.value = nextFavorites
            _history.value = nextHistory
        }
    }

    fun isFavorite(playlistId: String, url: String): Boolean {
        return _favorites.value.any { it.playlistId == playlistId && it.url == url }
    }

    /** برای بازیابی پشتیبان. */
    suspend fun replaceAll(favorites: List<SavedChannel>, history: List<SavedChannel>) =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                writeStateToDisk(favorites, history)
                _favorites.value = favorites
                _history.value = history
            }
        }

    private fun ensureLoadedLocked() {
        if (!_isLoaded.value) {
            loadLocked()
        }
    }

    private fun loadLocked() {
        val (loadedFavorites, loadedHistory) = readStateFromDisk()
        _favorites.value = loadedFavorites
        _history.value = loadedHistory
        _isLoaded.value = true
    }

    private fun readStateFromDisk(): Pair<List<SavedChannel>, List<SavedChannel>> {
        val file = File(appContext.noBackupFilesDir, FILE_NAME)
        if (!file.exists()) {
            return emptyList<SavedChannel>() to emptyList()
        }

        return runCatching {
            val raw = file.readText(Charsets.UTF_8)
            if (raw.isBlank()) {
                return@runCatching emptyList<SavedChannel>() to emptyList()
            }
            val root = JSONObject(raw)
            val favoritesList = parseChannelArray(root.optJSONArray(KEY_FAVORITES))
            val historyList = parseChannelArray(root.optJSONArray(KEY_HISTORY))
                .distinctBy { it.playlistId to it.url }
                .take(MAX_HISTORY)
            favoritesList to historyList
        }.getOrElse {
            backup(file)
            emptyList<SavedChannel>() to emptyList()
        }
    }

    private fun parseChannelArray(array: JSONArray?): List<SavedChannel> {
        if (array == null) return emptyList()
        return buildList(array.length()) {
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val stored = obj.optString("url")
                val url = SecretStore.decrypt(stored)
                if (url.isBlank()) {
                    if (stored.isNotEmpty()) backup(File(appContext.noBackupFilesDir, FILE_NAME))
                    continue
                }
                add(
                    SavedChannel(
                        playlistId = obj.optString("playlistId"),
                        name = obj.optString("name"),
                        url = url,
                        group = obj.optString("group"),
                        savedAt = obj.optLong("savedAt", 0L),
                        logo = obj.optString("logo"),
                        variants = parseVariants(obj.optJSONArray("variants"))
                    )
                )
            }
        }
    }

    private fun parseVariants(array: JSONArray?): List<ChannelVariant> {
        if (array == null) return emptyList()
        return (0 until array.length()).mapNotNull { i ->
            val obj = array.optJSONObject(i) ?: return@mapNotNull null
            val url = SecretStore.decrypt(obj.optString("url"))
            if (url.isBlank()) return@mapNotNull null
            ChannelVariant(url, obj.optString("label"), obj.optInt("rank", 1), obj.optString("name"))
        }
    }

    private fun toVariantArray(list: List<ChannelVariant>): JSONArray {
        return JSONArray().apply {
            for (v in list) {
                put(
                    JSONObject().apply {
                        put("url", SecretStore.encrypt(v.url))
                        put("label", v.label)
                        put("rank", v.rank)
                        put("name", v.name)
                    }
                )
            }
        }
    }

    private fun backup(file: File) {
        runCatching {
            file.copyTo(File(file.parent, "${file.name}.corrupt-${System.currentTimeMillis()}"))
        }
    }

    private fun writeStateToDisk(
        favorites: List<SavedChannel>,
        history: List<SavedChannel>
    ) {
        val dir = appContext.noBackupFilesDir
        if (!dir.exists()) {
            dir.mkdirs()
        }
        val target = File(dir, FILE_NAME)
        val temp = File(dir, "$FILE_NAME.tmp")

        val root = JSONObject().apply {
            put(KEY_FAVORITES, toJsonArray(favorites))
            put(KEY_HISTORY, toJsonArray(history))
        }

        try {
            temp.writeText(root.toString(), Charsets.UTF_8)
            if (!temp.renameTo(target)) {
                if (target.exists()) {
                    target.delete()
                }
                if (!temp.renameTo(target)) {
                    temp.copyTo(target, overwrite = true)
                    temp.delete()
                }
            }
        } catch (e: Exception) {
            runCatching { temp.delete() }
            throw e
        }
    }

    private fun toJsonArray(list: List<SavedChannel>): JSONArray {
        return JSONArray().apply {
            for (item in list) {
                put(
                    JSONObject().apply {
                        put("playlistId", item.playlistId)
                        put("name", item.name)
                        put("url", SecretStore.encrypt(item.url))
                        put("group", item.group)
                        put("savedAt", item.savedAt)
                        put("logo", item.logo)
                        put("variants", toVariantArray(item.variants))
                    }
                )
            }
        }
    }

    private companion object {
        const val FILE_NAME = "userdata.json"
        const val KEY_FAVORITES = "favorites"
        const val KEY_HISTORY = "history"
        const val MAX_HISTORY = 30
    }
}
