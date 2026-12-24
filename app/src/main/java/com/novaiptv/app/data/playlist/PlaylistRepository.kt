package com.novaiptv.app.data.playlist

import com.novaiptv.app.data.NovaUserAgent
import android.content.Context
import android.net.Uri
import com.novaiptv.app.data.ChannelDiskCache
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
import java.util.UUID

class PlaylistRepository(context: Context) {

    private val appContext = context.applicationContext
    private val mutex = Mutex()

    private val _playlists = MutableStateFlow<List<Playlist>>(emptyList())
    val playlists: StateFlow<List<Playlist>> = _playlists.asStateFlow()

    private val _activeId = MutableStateFlow<String?>(null)
    val activeId: StateFlow<String?> = _activeId.asStateFlow()

    private val _isLoaded = MutableStateFlow(false)
    val isLoaded: StateFlow<Boolean> = _isLoaded.asStateFlow()

    suspend fun load() = withContext(Dispatchers.IO) {
        mutex.withLock {
            loadLocked()
        }
    }

    suspend fun add(playlist: Playlist): Playlist = withContext(Dispatchers.IO) {
        mutex.withLock {
            ensureLoadedLocked()
            val now = System.currentTimeMillis()
            val current = _playlists.value
            val candidateId = playlist.id.ifBlank { UUID.randomUUID().toString() }
            val uniqueId = if (current.any { it.id == candidateId }) {
                UUID.randomUUID().toString()
            } else {
                candidateId
            }

            val normalized = playlist.copy(
                id = uniqueId,
                name = playlist.name.trim(),
                m3uUrl = playlist.m3uUrl.trim(),
                serverUrl = playlist.serverUrl.trim().trimEnd('/'),
                username = playlist.username.trim(),
                createdAt = if (playlist.createdAt > 0L) playlist.createdAt else now,
                lastUsedAt = if (playlist.lastUsedAt > 0L) playlist.lastUsedAt else now
            )

            val nextList = current + normalized
            val currentActive = _activeId.value
            val nextActiveId = if (currentActive != null && nextList.any { it.id == currentActive }) {
                currentActive
            } else {
                normalized.id
            }

            writeStateToDisk(nextList, nextActiveId)
            _playlists.value = nextList
            _activeId.value = nextActiveId
            syncUserAgent()
            normalized
        }
    }

    suspend fun update(playlist: Playlist) = withContext(Dispatchers.IO) {
        mutex.withLock {
            ensureLoadedLocked()
            val current = _playlists.value
            val index = current.indexOfFirst { it.id == playlist.id }
            if (index < 0) return@withLock

            val existing = current[index]
            val normalized = playlist.copy(
                name = playlist.name.trim(),
                m3uUrl = playlist.m3uUrl.trim(),
                serverUrl = playlist.serverUrl.trim().trimEnd('/'),
                username = playlist.username.trim(),
                createdAt = if (playlist.createdAt > 0L) playlist.createdAt else existing.createdAt,
                lastUsedAt = if (playlist.lastUsedAt > 0L) playlist.lastUsedAt else existing.lastUsedAt
            )

            val nextList = current.toMutableList().apply {
                this[index] = normalized
            }
            val nextActiveId = _activeId.value

            writeStateToDisk(nextList, nextActiveId)
            _playlists.value = nextList
            syncUserAgent()
        }
    }

    suspend fun delete(id: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            ensureLoadedLocked()
            val current = _playlists.value
            val nextList = current.filterNot { it.id == id }
            if (nextList.size == current.size) return@withLock

            val currentActive = _activeId.value
            val nextActiveId = when {
                nextList.isEmpty() -> null
                currentActive == id || nextList.none { it.id == currentActive } -> nextList.first().id
                else -> currentActive
            }

            writeStateToDisk(nextList, nextActiveId)
            ChannelDiskCache.delete(appContext, id)
            _playlists.value = nextList
            _activeId.value = nextActiveId
            syncUserAgent()
        }
    }

    suspend fun setActive(id: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            ensureLoadedLocked()
            val current = _playlists.value
            if (current.none { it.id == id }) return@withLock

            writeStateToDisk(current, id)
            _activeId.value = id
            syncUserAgent()
        }
    }

    fun hostOf(url: String): String = Companion.hostOf(url)

    /** برای بازیابی پشتیبان: همهٔ لیست‌ها جایگزین می‌شوند. */
    suspend fun replaceAll(list: List<Playlist>, activeId: String?) = withContext(Dispatchers.IO) {
        mutex.withLock {
            writeStateToDisk(list, activeId)
            _playlists.value = list
            _activeId.value = activeId
        }
    }

    private fun ensureLoadedLocked() {
        if (!_isLoaded.value) {
            loadLocked()
        }
    }

    private fun syncUserAgent() {
        NovaUserAgent.use(_playlists.value.firstOrNull { it.id == _activeId.value }?.userAgent)
    }

    private fun loadLocked() {
        val (loadedList, loadedActiveId) = readStateFromDisk()
        val resolvedActiveId = when {
            loadedList.isEmpty() -> null
            loadedActiveId != null && loadedList.any { it.id == loadedActiveId } -> loadedActiveId
            else -> loadedList.first().id
        }
        _playlists.value = loadedList
        _activeId.value = resolvedActiveId
        syncUserAgent()
        _isLoaded.value = true
    }

    private fun readStateFromDisk(): Pair<List<Playlist>, String?> {
        val file = File(appContext.noBackupFilesDir, FILE_NAME)
        if (!file.exists()) {
            return emptyList<Playlist>() to null
        }

        return runCatching {
            val raw = file.readText(Charsets.UTF_8)
            if (raw.isBlank()) {
                return@runCatching emptyList<Playlist>() to null
            }
            val root = JSONObject(raw)
            val active = if (root.isNull("activeId")) {
                null
            } else {
                root.optString("activeId").takeIf { it.isNotBlank() }
            }
            val array = root.optJSONArray("playlists") ?: JSONArray()
            val list = buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                    val type = runCatching {
                        PlaylistType.valueOf(obj.optString("type", PlaylistType.M3U.name))
                    }.getOrDefault(PlaylistType.M3U)
                    fun secret(key: String): String {
                        val stored = obj.optString(key)
                        val plain = SecretStore.decrypt(stored)
                        // رمزگشایی ناموفق: پیش از بازنویسی، از فایل نسخهٔ پشتیبان بگیر.
                        if (stored.isNotEmpty() && plain.isEmpty()) backup(file)
                        return plain
                    }
                    add(
                        Playlist(
                            id = id,
                            name = obj.optString("name"),
                            type = type,
                            m3uUrl = secret("m3uUrl"),
                            serverUrl = obj.optString("serverUrl"),
                            username = obj.optString("username"),
                            password = secret("password"),
                            epgUrl = secret("epgUrl"),
                            userAgent = obj.optString("userAgent"),
                            createdAt = obj.optLong("createdAt", 0L),
                            lastUsedAt = obj.optLong("lastUsedAt", 0L)
                        )
                    )
                }
            }
            list to active
        }.getOrElse {
            backup(file)
            emptyList<Playlist>() to null
        }
    }

    private fun backup(file: File) {
        runCatching {
            file.copyTo(File(file.parent, "${file.name}.corrupt-${System.currentTimeMillis()}"))
        }
    }

    private fun writeStateToDisk(list: List<Playlist>, activeId: String?) {
        val dir = appContext.noBackupFilesDir
        if (!dir.exists()) {
            dir.mkdirs()
        }
        val target = File(dir, FILE_NAME)
        val temp = File(dir, "$FILE_NAME.tmp")

        val root = JSONObject().apply {
            if (activeId != null) {
                put("activeId", activeId)
            } else {
                put("activeId", JSONObject.NULL)
            }
            val array = JSONArray()
            for (item in list) {
                array.put(
                    JSONObject().apply {
                        put("id", item.id)
                        put("name", item.name)
                        put("type", item.type.name)
                        put("m3uUrl", SecretStore.encrypt(item.m3uUrl))
                        put("serverUrl", item.serverUrl)
                        put("username", item.username)
                        put("password", SecretStore.encrypt(item.password))
                        put("epgUrl", SecretStore.encrypt(item.epgUrl))
                        put("userAgent", item.userAgent)
                        put("createdAt", item.createdAt)
                        put("lastUsedAt", item.lastUsedAt)
                    }
                )
            }
            put("playlists", array)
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

    companion object {
        private const val FILE_NAME = "playlists.json"

        fun hostOf(url: String): String {
            val trimmed = url.trim()
            if (trimmed.isEmpty()) return ""

            val withScheme = if (trimmed.contains("://")) trimmed else "http://$trimmed"
            val parsedHost = runCatching { Uri.parse(withScheme).host }.getOrNull()
            if (!parsedHost.isNullOrBlank()) {
                return parsedHost
            }

            val withoutScheme = trimmed.substringAfter("://", trimmed)
            val authority = withoutScheme
                .substringBefore('/')
                .substringBefore('?')
                .substringBefore('#')
                .substringAfterLast('@')

            return if (authority.startsWith("[")) {
                val endBracket = authority.indexOf(']')
                if (endBracket >= 0) authority.substring(0, endBracket + 1) else authority
            } else {
                authority.substringBefore(':')
            }
        }
    }
}
