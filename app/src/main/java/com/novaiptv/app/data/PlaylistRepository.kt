package com.novaiptv.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private val Context.playlistDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "nova_playlists"
)

class PlaylistRepository(context: Context) {

    private val appContext = context.applicationContext

    @Volatile
    private var migrationSkippedForBrokenKeystore = false

    private companion object {
        const val ENCRYPTED_PREFIX = "enc1:"
        val KEY_PLAYLISTS_JSON = stringPreferencesKey("playlists_json")
        val KEY_ACTIVE_PLAYLIST_ID = stringPreferencesKey("active_playlist_id")
    }

    suspend fun savePlaylist(playlist: Playlist): Playlist {
        val finalId = playlist.id.ifBlank { UUID.randomUUID().toString() }
        val normalized = playlist.copy(
            id = finalId,
            name = playlist.name.trim(),
            m3uUrl = playlist.m3uUrl.trim(),
            serverUrl = playlist.serverUrl.trim().trimEnd('/'),
            username = playlist.username.trim()
        )

        appContext.playlistDataStore.edit { prefs ->
            val current = decodePlaylists(prefs[KEY_PLAYLISTS_JSON]).toMutableList()
            val existingIndex = current.indexOfFirst { it.id == normalized.id }
            if (existingIndex >= 0) {
                current[existingIndex] = normalized
            } else {
                current.add(normalized)
            }
            prefs[KEY_PLAYLISTS_JSON] = encodePlaylists(current)
            // فعلاً آخرین پلی‌لیست ذخیره‌شده به‌عنوان پلی‌لیست فعال انتخاب می‌شود.
            prefs[KEY_ACTIVE_PLAYLIST_ID] = normalized.id
        }
        return normalized
    }

    suspend fun getPlaylists(): List<Playlist> {
        migrateIfNeeded()
        val prefs = appContext.playlistDataStore.data.first()
        return decodePlaylists(prefs[KEY_PLAYLISTS_JSON])
    }

    suspend fun getActivePlaylist(): Playlist? {
        migrateIfNeeded()
        val prefs = appContext.playlistDataStore.data.first()
        val playlists = decodePlaylists(prefs[KEY_PLAYLISTS_JSON])
        if (playlists.isEmpty()) return null
        val activeId = prefs[KEY_ACTIVE_PLAYLIST_ID]
        return playlists.firstOrNull { it.id == activeId } ?: playlists.lastOrNull()
    }

    suspend fun setActive(playlistId: String) {
        appContext.playlistDataStore.edit { prefs ->
            val playlists = decodePlaylists(prefs[KEY_PLAYLISTS_JSON])
            if (playlists.any { it.id == playlistId }) {
                prefs[KEY_ACTIVE_PLAYLIST_ID] = playlistId
            }
        }
    }

    suspend fun deletePlaylist(playlistId: String) {
        appContext.playlistDataStore.edit { prefs ->
            val remaining = decodePlaylists(prefs[KEY_PLAYLISTS_JSON])
                .filterNot { it.id == playlistId }
            prefs[KEY_PLAYLISTS_JSON] = encodePlaylists(remaining)

            if (prefs[KEY_ACTIVE_PLAYLIST_ID] == playlistId) {
                val fallbackId = remaining.lastOrNull()?.id
                if (fallbackId != null) {
                    prefs[KEY_ACTIVE_PLAYLIST_ID] = fallbackId
                } else {
                    prefs.remove(KEY_ACTIVE_PLAYLIST_ID)
                }
            }
        }
    }

    /** اگر لیست‌های قدیمی با متن ساده ذخیره شده باشند، یک بار به‌صورت رمزنگاری‌شده بازنویسی می‌شوند. */
    suspend fun migrateIfNeeded() {
        if (migrationSkippedForBrokenKeystore) return
        val prefs = appContext.playlistDataStore.data.first()
        val rawJson = prefs[KEY_PLAYLISTS_JSON]
        if (!hasLegacyPlainSecrets(rawJson)) return

        appContext.playlistDataStore.edit { mutablePrefs ->
            val currentJson = mutablePrefs[KEY_PLAYLISTS_JSON]
            if (!hasLegacyPlainSecrets(currentJson)) return@edit

            val decoded = decodePlaylists(currentJson)
            val reEncoded = encodePlaylists(decoded)
            if (reEncoded != currentJson) {
                mutablePrefs[KEY_PLAYLISTS_JSON] = reEncoded
            } else {
                // اگر دستگاه نتوانست رمزنگاری کند و به متن ساده برگشت، از تکرار بیهوده جلوگیری کن.
                migrationSkippedForBrokenKeystore = true
            }
        }
    }

    private fun hasLegacyPlainSecrets(rawJson: String?): Boolean {
        if (rawJson.isNullOrBlank()) return false
        return runCatching {
            val array = JSONArray(rawJson)
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val m3uUrl = obj.optString("m3uUrl")
                val password = obj.optString("password")
                if (m3uUrl.isNotEmpty() && !m3uUrl.startsWith(ENCRYPTED_PREFIX)) {
                    return@runCatching true
                }
                if (password.isNotEmpty() && !password.startsWith(ENCRYPTED_PREFIX)) {
                    return@runCatching true
                }
            }
            false
        }.getOrDefault(false)
    }

    private fun encodePlaylists(playlists: List<Playlist>): String {
        val array = JSONArray()
        for (item in playlists) {
            val obj = JSONObject().apply {
                put("id", item.id)
                put("name", item.name)
                put("type", item.type.name)
                // مقادیر حساس با AES-256-GCM در AndroidKeyStore رمزنگاری می‌شوند.
                put("m3uUrl", SecretStore.encrypt(item.m3uUrl))
                put("serverUrl", item.serverUrl)
                put("username", item.username)
                put("password", SecretStore.encrypt(item.password))
            }
            array.put(obj)
        }
        return array.toString()
    }

    private fun decodePlaylists(rawJson: String?): List<Playlist> {
        if (rawJson.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(rawJson)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                    val name = obj.optString("name")
                    val type = runCatching {
                        PlaylistType.valueOf(obj.optString("type", PlaylistType.M3U.name))
                    }.getOrDefault(PlaylistType.M3U)
                    add(
                        Playlist(
                            id = id,
                            name = name,
                            type = type,
                            m3uUrl = SecretStore.decrypt(obj.optString("m3uUrl")),
                            serverUrl = obj.optString("serverUrl"),
                            username = obj.optString("username"),
                            password = SecretStore.decrypt(obj.optString("password"))
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
