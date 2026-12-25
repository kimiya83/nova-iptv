package com.novaiptv.app.data.backup

import android.content.Context
import com.novaiptv.app.R
import com.novaiptv.app.data.ChannelVariant
import com.novaiptv.app.data.playlist.Playlist
import com.novaiptv.app.data.playlist.PlaylistRepository
import com.novaiptv.app.data.playlist.PlaylistType
import com.novaiptv.app.data.user.SavedChannel
import com.novaiptv.app.data.user.UserDataRepository
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * پشتیبان کامل برنامه در یک فایل رمزدار (AES-GCM با کلید ساخته‌شده از رمز کاربر).
 * کلید Android Keystore قابل انتقال نیست، پس داده‌ها باز و دوباره رمز می‌شوند.
 */
object BackupManager {
    private val MAGIC = "NOVABK1".toByteArray()
    private const val SALT = 16
    private const val IV = 12
    private const val ITERATIONS = 120_000

    private val PREFS = listOf(
        "channel_menu", "appearance", "epg_match", "epg_offset", "epg_sources",
        "vod_progress", "remote_prefs", "nova_quality_prefs", "player_prefs", "playlist_refresh"
    )

    suspend fun create(context: Context, password: String): ByteArray {
        val app = context.applicationContext
        val playlists = PlaylistRepository(app).also { it.load() }
        val user = UserDataRepository(app).also { it.load() }

        val root = JSONObject()
        root.put("version", 1)
        root.put("activeId", playlists.activeId.value ?: "")
        root.put("playlists", JSONArray().also { array ->
            playlists.playlists.value.forEach { p ->
                array.put(
                    JSONObject()
                        .put("id", p.id).put("name", p.name).put("type", p.type.name)
                        .put("m3uUrl", p.m3uUrl).put("serverUrl", p.serverUrl)
                        .put("username", p.username).put("password", p.password)
                        .put("epgUrl", p.epgUrl).put("userAgent", p.userAgent)
                        .put("createdAt", p.createdAt).put("lastUsedAt", p.lastUsedAt)
                )
            }
        })
        root.put("favorites", channelsToJson(user.favorites.value))
        root.put("history", channelsToJson(user.history.value))

        val edits = JSONObject()
        app.noBackupFilesDir.listFiles()?.filter(::isEditsFile)?.forEach {
            edits.put(it.name, it.readText())
        }
        root.put("edits", edits)

        val prefs = JSONObject()
        PREFS.forEach { name ->
            val values = JSONObject()
            app.getSharedPreferences(name, Context.MODE_PRIVATE).all.forEach { (key, value) ->
                val item = JSONObject()
                when (value) {
                    is Boolean -> item.put("t", "b").put("v", value)
                    is Int -> item.put("t", "i").put("v", value)
                    is Long -> item.put("t", "l").put("v", value)
                    is Float -> item.put("t", "f").put("v", value.toDouble())
                    is String -> item.put("t", "s").put("v", value)
                    is Set<*> -> item.put("t", "set").put("v", JSONArray(value.toList()))
                    else -> return@forEach
                }
                values.put(key, item)
            }
            prefs.put(name, values)
        }
        root.put("prefs", prefs)

        return encrypt(root.toString().toByteArray(), password)
    }

    /** اول کل فایل خوانده و بررسی می‌شود؛ اگر خراب یا رمز اشتباه باشد چیزی تغییر نمی‌کند. */
    suspend fun restore(context: Context, data: ByteArray, password: String) {
        val app = context.applicationContext
        val root = JSONObject(String(decrypt(data, password)))
        if (root.getInt("version") != 1) throw BackupException(R.string.backup_error_version)

        val array = root.getJSONArray("playlists")
        val playlists = (0 until array.length()).map { i ->
            val o = array.getJSONObject(i)
            Playlist(
                id = o.getString("id"),
                name = o.getString("name"),
                type = PlaylistType.valueOf(o.getString("type")),
                m3uUrl = o.optString("m3uUrl"),
                serverUrl = o.optString("serverUrl"),
                username = o.optString("username"),
                password = o.optString("password"),
                epgUrl = o.optString("epgUrl"),
                userAgent = o.optString("userAgent"),
                createdAt = o.optLong("createdAt"),
                lastUsedAt = o.optLong("lastUsedAt")
            )
        }
        val favorites = channelsFromJson(root.getJSONArray("favorites"))
        val history = channelsFromJson(root.getJSONArray("history"))
        val edits = root.getJSONObject("edits")
        val prefs = root.getJSONObject("prefs")

        PlaylistRepository(app).replaceAll(playlists, root.optString("activeId").ifEmpty { null })
        UserDataRepository(app).replaceAll(favorites, history)

        val dir = app.noBackupFilesDir
        dir.listFiles()?.filter(::isEditsFile)?.forEach { it.delete() }
        edits.keys().forEach { name ->
            val file = File(dir, name)
            // فقط نام‌های مجاز؛ مسیر دلخواه از فایل پذیرفته نمی‌شود
            if (isEditsFile(file) && file.name == name) file.writeText(edits.getString(name))
        }

        PREFS.forEach { name ->
            val values = prefs.optJSONObject(name) ?: return@forEach
            val editor = app.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear()
            values.keys().forEach { key ->
                val item = values.getJSONObject(key)
                when (item.getString("t")) {
                    "b" -> editor.putBoolean(key, item.getBoolean("v"))
                    "i" -> editor.putInt(key, item.getInt("v"))
                    "l" -> editor.putLong(key, item.getLong("v"))
                    "f" -> editor.putFloat(key, item.getDouble("v").toFloat())
                    "s" -> editor.putString(key, item.getString("v"))
                    "set" -> {
                        val set = item.getJSONArray("v")
                        editor.putStringSet(key, (0 until set.length()).map { set.getString(it) }.toSet())
                    }
                }
            }
            editor.commit()
        }
        com.novaiptv.app.data.epg.EpgSourcesPrefs.invalidateCache()
    }

    private fun isEditsFile(file: File): Boolean =
        file.name.startsWith("channel_edits_") && file.name.endsWith(".json")

    private fun channelsToJson(list: List<SavedChannel>): JSONArray = JSONArray().also { array ->
        list.forEach { c ->
            val variants = JSONArray()
            c.variants.forEach { v ->
                variants.put(
                    JSONObject().put("url", v.url).put("label", v.label)
                        .put("rank", v.rank).put("name", v.name)
                )
            }
            array.put(
                JSONObject()
                    .put("playlistId", c.playlistId).put("name", c.name).put("url", c.url)
                    .put("group", c.group).put("savedAt", c.savedAt).put("logo", c.logo)
                    .put("variants", variants)
            )
        }
    }

    private fun channelsFromJson(array: JSONArray): List<SavedChannel> =
        (0 until array.length()).map { i ->
            val o = array.getJSONObject(i)
            val v = o.optJSONArray("variants") ?: JSONArray()
            SavedChannel(
                playlistId = o.getString("playlistId"),
                name = o.getString("name"),
                url = o.getString("url"),
                group = o.optString("group"),
                savedAt = o.optLong("savedAt"),
                logo = o.optString("logo"),
                variants = (0 until v.length()).map { j ->
                    val item = v.getJSONObject(j)
                    ChannelVariant(
                        item.getString("url"), item.optString("label"),
                        item.optInt("rank", 1), item.optString("name")
                    )
                }
            )
        }

    private fun cipher(mode: Int, password: String, salt: ByteArray, iv: ByteArray): Cipher {
        val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, 256)
        val key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        return Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
        }
    }

    private fun encrypt(plain: ByteArray, password: String): ByteArray {
        val random = SecureRandom()
        val salt = ByteArray(SALT).also(random::nextBytes)
        val iv = ByteArray(IV).also(random::nextBytes)
        return MAGIC + salt + iv + cipher(Cipher.ENCRYPT_MODE, password, salt, iv).doFinal(plain)
    }

    private fun decrypt(data: ByteArray, password: String): ByteArray {
        val header = MAGIC.size + SALT + IV
        if (data.size <= header || !data.copyOfRange(0, MAGIC.size).contentEquals(MAGIC)) {
            throw BackupException(R.string.backup_error_not_backup)
        }
        val salt = data.copyOfRange(MAGIC.size, MAGIC.size + SALT)
        val iv = data.copyOfRange(MAGIC.size + SALT, header)
        return try {
            cipher(Cipher.DECRYPT_MODE, password, salt, iv)
                .doFinal(data.copyOfRange(header, data.size))
        } catch (e: javax.crypto.AEADBadTagException) {
            throw BackupException(R.string.backup_error_password)
        }
    }
}
