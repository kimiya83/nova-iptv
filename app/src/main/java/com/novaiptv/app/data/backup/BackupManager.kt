package com.novaiptv.app.data.backup

import android.content.Context
import com.novaiptv.app.BuildConfig
import com.novaiptv.app.data.ChannelVariant
import com.novaiptv.app.data.epg.EpgSourcesPrefs
import com.novaiptv.app.data.playlist.Playlist
import com.novaiptv.app.data.playlist.PlaylistRepository
import com.novaiptv.app.data.playlist.PlaylistType
import com.novaiptv.app.data.user.SavedChannel
import com.novaiptv.app.data.user.UserDataRepository
import com.novaiptv.app.localization.LanguageManager
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.File
import java.io.OutputStream

/**
 * مدیریت پشتیبان‌گیری و بازیابی کامل و گزینشی داده‌های Nova IPTV.
 * قالب رمزدار NOVABK1 با نسخه‌های قبلی کاملاً سازگار است و در کنار آن بسته‌بندی ZIP نیز پشتیبانی می‌شود.
 */
object BackupManager {
    private const val BACKUP_SCHEMA_VERSION = 1
    private const val SAFETY_BACKUP_FILE = "safety_backup_auto.nbk"

    /** ساخت فایل پشتیبان رمزدار NOVABK1 برای سازگاری با جریان قبلی. */
    suspend fun create(context: Context, password: String): ByteArray {
        return createPayload(context, password).first
    }

    /** ساخت بسته رمزدار NOVABK1 همراه با خلاصه غیرحساس جهت نمایش یا درج در manifest.json. */
    suspend fun createPayload(
        context: Context,
        password: String,
        sections: Set<BackupSection> = BackupSection.entries.toSet()
    ): Pair<ByteArray, BackupSummary> {
        if (password.length < 6) {
            throw BackupException(BackupErrorCode.INVALID_PASSWORD_LENGTH)
        }
        if (sections.isEmpty()) {
            throw BackupException(BackupErrorCode.NO_SECTION_SELECTED)
        }

        val app = context.applicationContext
        val now = System.currentTimeMillis()
        val root = JSONObject()
        root.put("version", BACKUP_SCHEMA_VERSION)
        root.put("createdAt", now)
        root.put("appVersion", BuildConfig.VERSION_NAME)
        root.put("sections", JSONArray().also { arr ->
            sections.forEach { arr.put(it.name) }
        })

        var playlistCount = 0
        var favoriteCount = 0
        var historyCount = 0
        var editsCount = 0
        var language = ""

        if (BackupSection.PLAYLISTS in sections) {
            val playlists = PlaylistRepository(app).also { it.load() }
            val list = playlists.playlists.value
            playlistCount = list.size
            root.put("activeId", playlists.activeId.value ?: "")
            root.put("playlists", JSONArray().also { array ->
                list.forEach { p ->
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
        } else {
            root.put("activeId", "")
            root.put("playlists", JSONArray())
        }

        val user = if (BackupSection.FAVORITES in sections || BackupSection.HISTORY in sections) {
            UserDataRepository(app).also { it.load() }
        } else null

        if (BackupSection.FAVORITES in sections && user != null) {
            val favs = user.favorites.value
            favoriteCount = favs.size
            root.put("favorites", channelsToJson(favs))
        } else {
            root.put("favorites", JSONArray())
        }

        if (BackupSection.HISTORY in sections && user != null) {
            val hist = user.history.value
            historyCount = hist.size
            root.put("history", channelsToJson(hist))
        } else {
            root.put("history", JSONArray())
        }

        val edits = JSONObject()
        if (BackupSection.CHANNEL_EDITS in sections) {
            app.noBackupFilesDir.listFiles()?.filter(::isEditsFile)?.forEach {
                edits.put(it.name, it.readText())
                editsCount++
            }
        }
        root.put("edits", edits)

        val prefs = JSONObject()
        val selectedPrefs = sections.flatMap { it.prefsNames }
        selectedPrefs.forEach { name ->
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

        if (BackupSection.LANGUAGE in sections) {
            language = LanguageManager(app).getSavedLanguage()
            root.put("language", language)
        }

        val plainBytes = root.toString().toByteArray(Charsets.UTF_8)
        val encrypted = BackupCrypto.encrypt(plainBytes, password)
        val summary = BackupSummary(
            format = BackupCrypto.FORMAT_NBK,
            version = BACKUP_SCHEMA_VERSION,
            appVersion = BuildConfig.VERSION_NAME,
            createdAt = now,
            playlistCount = playlistCount,
            favoriteCount = favoriteCount,
            historyCount = historyCount,
            editsCount = editsCount,
            language = language,
            sections = sections,
            sizeBytes = encrypted.size.toLong(),
            encrypted = true,
            isUnlocked = true
        )
        return encrypted to summary
    }

    /** ساخت فایل ZIP حاوی manifest.json غیرحساس و payload.nbk رمزدار. */
    suspend fun createZipToStream(
        context: Context,
        password: String,
        outputStream: OutputStream,
        sections: Set<BackupSection> = BackupSection.entries.toSet()
    ): BackupSummary {
        val (encrypted, summary) = createPayload(context, password, sections)
        val manifest = BackupCrypto.buildManifestJson(summary).toString()
        BackupCrypto.writeZip(outputStream, encrypted, manifest)
        return summary.copy(format = BackupCrypto.FORMAT_ZIP)
    }

    suspend fun createZipBytes(
        context: Context,
        password: String,
        sections: Set<BackupSection> = BackupSection.entries.toSet()
    ): Pair<ByteArray, BackupSummary> {
        val (encrypted, summary) = createPayload(context, password, sections)
        val manifest = BackupCrypto.buildManifestJson(summary).toString()
        val zipBytes = BackupCrypto.wrapZip(encrypted, manifest)
        return zipBytes to summary.copy(format = BackupCrypto.FORMAT_ZIP, sizeBytes = zipBytes.size.toLong())
    }

    /** بررسی سریع اطلاعات فایل بدون نیاز به رمز (فقط برای ZIP دارای manifest.json). */
    fun inspectFileMeta(bytes: ByteArray): BackupSummary? {
        if (bytes.size > BackupCrypto.MAX_APP_BACKUP_BYTES) {
            throw BackupException(BackupErrorCode.BACKUP_TOO_LARGE)
        }
        return when {
            BackupCrypto.isZip(bytes) -> {
                val (manifestText, payload) = BackupCrypto.readZipManifestAndPayload(
                    ByteArrayInputStream(bytes)
                )
                if (payload == null) throw BackupException(BackupErrorCode.NOT_NOVA_BACKUP)
                if (manifestText != null) {
                    runCatching {
                        BackupCrypto.parseManifestJson(
                            JSONObject(manifestText),
                            sizeBytes = bytes.size.toLong(),
                            isUnlocked = false
                        )
                    }.getOrNull()
                } else {
                    BackupSummary(
                        format = BackupCrypto.FORMAT_ZIP,
                        version = BACKUP_SCHEMA_VERSION,
                        appVersion = "",
                        createdAt = 0L,
                        playlistCount = 0,
                        favoriteCount = 0,
                        historyCount = 0,
                        editsCount = 0,
                        language = "",
                        sections = BackupSection.entries.toSet(),
                        sizeBytes = bytes.size.toLong(),
                        encrypted = true,
                        isUnlocked = false
                    )
                }
            }
            BackupCrypto.isNbk(bytes) -> {
                BackupSummary(
                    format = BackupCrypto.FORMAT_NBK,
                    version = BACKUP_SCHEMA_VERSION,
                    appVersion = "",
                    createdAt = 0L,
                    playlistCount = 0,
                    favoriteCount = 0,
                    historyCount = 0,
                    editsCount = 0,
                    language = "",
                    sections = BackupSection.entries.toSet(),
                    sizeBytes = bytes.size.toLong(),
                    encrypted = true,
                    isUnlocked = false
                )
            }
            else -> throw BackupException(BackupErrorCode.NOT_NOVA_BACKUP)
        }
    }

    /** رمزگشایی و اعتبارسنجی کامل فایل پشتیبان بدون تغییر دادن هیچ داده‌ای. */
    fun inspectWithPassword(bytes: ByteArray, password: String): BackupSummary {
        val root = decryptAndValidate(bytes, password)
        val sections = detectAvailableSections(root)
        return BackupSummary(
            format = if (BackupCrypto.isZip(bytes)) BackupCrypto.FORMAT_ZIP else BackupCrypto.FORMAT_NBK,
            version = root.getInt("version"),
            appVersion = root.optString("appVersion", ""),
            createdAt = root.optLong("createdAt", 0L),
            playlistCount = root.optJSONArray("playlists")?.length() ?: 0,
            favoriteCount = root.optJSONArray("favorites")?.length() ?: 0,
            historyCount = root.optJSONArray("history")?.length() ?: 0,
            editsCount = root.optJSONObject("edits")?.length() ?: 0,
            language = root.optString("language", ""),
            sections = sections,
            sizeBytes = bytes.size.toLong(),
            encrypted = true,
            isUnlocked = true
        )
    }

    /** بازیابی کامل (سازگار با کد قبلی)؛ قبل از بازنویسی از داده‌های فعلی پشتیبان ایمنی می‌گیرد. */
    suspend fun restore(context: Context, data: ByteArray, password: String) {
        restoreSelective(
            context = context,
            data = data,
            password = password,
            selectedSections = BackupSection.entries.toSet(),
            createSafetyBackup = true
        )
    }

    /**
     * بازیابی گزینشی: ابتدا کل فایل رمزگشایی و اعتبارسنجی می‌شود، سپس پشتیبان ایمنی رمزدار ساخته
     * می‌شود و فقط بخش‌های انتخاب‌شده بازنویسی می‌گردند.
     */
    suspend fun restoreSelective(
        context: Context,
        data: ByteArray,
        password: String,
        selectedSections: Set<BackupSection>,
        createSafetyBackup: Boolean = true
    ): File? {
        if (selectedSections.isEmpty()) {
            throw BackupException(BackupErrorCode.NO_SECTION_SELECTED)
        }
        val app = context.applicationContext
        val root = decryptAndValidate(data, password)
        val available = detectAvailableSections(root)
        val toRestore = selectedSections.intersect(available)
        if (toRestore.isEmpty()) {
            throw BackupException(BackupErrorCode.NO_SECTION_SELECTED)
        }

        // استخراج و اعتبارسنجی ساختار قبل از دست زدن به فایل‌های فعلی
        val playlists = if (BackupSection.PLAYLISTS in toRestore) {
            parsePlaylists(root.getJSONArray("playlists"))
        } else null
        val activeId = root.optString("activeId").ifEmpty { null }
        val favorites = if (BackupSection.FAVORITES in toRestore) {
            channelsFromJson(root.getJSONArray("favorites"))
        } else null
        val history = if (BackupSection.HISTORY in toRestore) {
            channelsFromJson(root.getJSONArray("history"))
        } else null
        val edits = if (BackupSection.CHANNEL_EDITS in toRestore) {
            root.optJSONObject("edits") ?: JSONObject()
        } else null
        val prefs = root.optJSONObject("prefs") ?: JSONObject()
        val language = if (BackupSection.LANGUAGE in toRestore) {
            root.optString("language", "").takeIf { it.isNotBlank() }
        } else null

        // پشتیبان ایمنی رمزدار پیش از بازنویسی (هرگز رمز را بدون رمزنگاری ذخیره نمی‌کند)
        val safetyFile = if (createSafetyBackup) {
            try {
                createAutoSafetyBackup(app, password)
            } catch (e: Exception) {
                throw BackupException(BackupErrorCode.SAFETY_BACKUP_FAILED, e)
            }
        } else null

        if (playlists != null) {
            PlaylistRepository(app).replaceAll(playlists, activeId)
        }

        if (favorites != null || history != null) {
            val userRepo = UserDataRepository(app).also { it.load() }
            userRepo.replaceAll(
                favorites = favorites ?: userRepo.favorites.value,
                history = history ?: userRepo.history.value
            )
        }

        if (edits != null) {
            val dir = app.noBackupFilesDir
            dir.listFiles()?.filter(::isEditsFile)?.forEach { it.delete() }
            edits.keys().forEach { name ->
                val file = File(dir, name)
                // فقط نام‌های مجاز؛ مسیر دلخواه از فایل پذیرفته نمی‌شود
                if (isEditsFile(file) && file.name == name) {
                    file.writeText(edits.getString(name))
                }
            }
        }

        val prefsToRestore = toRestore.flatMap { it.prefsNames }
        prefsToRestore.forEach { name ->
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
                        editor.putStringSet(
                            key,
                            (0 until set.length()).map { set.getString(it) }.toSet()
                        )
                    }
                }
            }
            editor.commit()
        }

        if (language != null) {
            runCatching { LanguageManager(app).setLanguage(language) }
        }

        EpgSourcesPrefs.invalidateCache()
        return safetyFile
    }

    fun getSafetyBackupFile(context: Context): File =
        File(context.applicationContext.noBackupFilesDir, SAFETY_BACKUP_FILE)

    fun hasSafetyBackup(context: Context): Boolean =
        getSafetyBackupFile(context).let { it.exists() && it.length() > 0L }

    fun readSafetyBackup(context: Context): ByteArray? {
        val file = getSafetyBackupFile(context)
        if (!file.exists()) return null
        return file.inputStream().use { BackupCrypto.readBounded(it, BackupCrypto.MAX_APP_BACKUP_BYTES) }
    }

    private suspend fun createAutoSafetyBackup(app: Context, password: String): File {
        val (encrypted, _) = createPayload(app, password, BackupSection.entries.toSet())
        val target = getSafetyBackupFile(app)
        val tmp = File(app.noBackupFilesDir, "$SAFETY_BACKUP_FILE.tmp")
        tmp.writeBytes(encrypted)
        if (target.exists()) target.delete()
        if (!tmp.renameTo(target)) {
            target.writeBytes(encrypted)
            tmp.delete()
        }
        return target
    }

    private fun decryptAndValidate(bytes: ByteArray, password: String): JSONObject {
        val payload = BackupCrypto.extractEncryptedPayload(bytes)
        val plain = BackupCrypto.decrypt(payload, password)
        val root = try {
            JSONObject(String(plain, Charsets.UTF_8))
        } catch (e: JSONException) {
            throw BackupException(BackupErrorCode.INVALID_FORMAT, e)
        }
        val version = root.optInt("version", -1)
        if (version != 1) {
            throw BackupException(BackupErrorCode.UNSUPPORTED_VERSION)
        }
        return root
    }

    private fun detectAvailableSections(root: JSONObject): Set<BackupSection> {
        val explicit = root.optJSONArray("sections")
        if (explicit != null && explicit.length() > 0) {
            val names = (0 until explicit.length()).map { explicit.optString(it) }
            val parsed = BackupSection.fromNames(names)
            if (parsed.isNotEmpty()) return parsed
        }
        // برای فایل‌های NOVABK1 قدیمی که فیلد sections ندارند
        val inferred = mutableSetOf<BackupSection>()
        if (root.has("playlists")) inferred += BackupSection.PLAYLISTS
        if (root.has("favorites")) inferred += BackupSection.FAVORITES
        if (root.has("history")) inferred += BackupSection.HISTORY
        if (root.has("edits")) inferred += BackupSection.CHANNEL_EDITS
        if (root.optString("language", "").isNotBlank()) inferred += BackupSection.LANGUAGE
        val prefs = root.optJSONObject("prefs")
        if (prefs != null) {
            BackupSection.entries.forEach { section ->
                if (section.prefsNames.any { prefs.has(it) }) inferred += section
            }
        }
        return inferred
    }

    private fun isEditsFile(file: File): Boolean =
        file.name.startsWith("channel_edits_") && file.name.endsWith(".json")

    private fun parsePlaylists(array: JSONArray): List<Playlist> =
        (0 until array.length()).map { i ->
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
}
