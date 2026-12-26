package com.novaiptv.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.Executors

/**
 * ویرایش‌های کاربر روی یک پلی‌لیست. این‌ها «قانون» هستند و جدا از خود پلی‌لیست ذخیره می‌شوند،
 * پس با هر بار به‌روزرسانی پلی‌لیست هم می‌مانند. کانال‌ها با آدرس (url) و دسته‌ها با نام شناسایی می‌شوند.
 */
data class PlaylistEdits(
    /** کانال‌های پنهان‌شده (در مدیریت دیده می‌شوند و قابل نمایش دوباره‌اند). */
    val hiddenUrls: Set<String> = emptySet(),
    /** کانال‌های حذف‌شده (در سطل بازیافت‌اند و قابل بازیابی). */
    val deletedUrls: Set<String> = emptySet(),
    /** آدرس کانال ← نام دسته‌ی جدید. */
    val movedTo: Map<String, String> = emptyMap(),
    val hiddenGroups: Set<String> = emptySet(),
    /** ترتیب دلخواه دسته‌ها. دسته‌هایی که در این لیست نیستند، بعد از آن‌ها و به ترتیب اصلی می‌آیند. */
    val groupOrder: List<String> = emptyList(),
    /** برای مرحله بعد: موتور پخش هر دسته / هر کانال (نام PlayerBackend). */
    val engineByGroup: Map<String, String> = emptyMap(),
    val engineByUrl: Map<String, String> = emptyMap(),
    /** آدرس کانال ← نام دلخواه. */
    val renamed: Map<String, String> = emptyMap(),
    /** دسته ← ترتیب دلخواه آدرس کانال‌ها. */
    val channelOrder: Map<String, List<String>> = emptyMap(),
) {
    val isEmpty: Boolean
        get() = hiddenUrls.isEmpty() && deletedUrls.isEmpty() && movedTo.isEmpty() &&
            hiddenGroups.isEmpty() && groupOrder.isEmpty() && renamed.isEmpty() && channelOrder.isEmpty()

    /** دسته‌ی مؤثر یک کانال بعد از اعمال انتقال‌ها. */
    fun effectiveGroup(channel: Channel): String = movedTo[channel.url] ?: channel.group

    /** لیست نهایی که بقیه صفحه‌های برنامه (لیست کانال‌ها، جست‌وجو، راهنما) می‌بینند. */
    fun applyTo(channels: List<Channel>): List<Channel> {
        if (isEmpty) return channels

        val visible = ArrayList<Channel>(channels.size)
        for (channel in channels) {
            if (channel.url in deletedUrls || channel.url in hiddenUrls) continue
            val moved = movedTo[channel.url]
            val grouped = if (moved != null) channel.copy(group = moved) else channel
            val newName = renamed[channel.url]
            val result = if (newName != null) grouped.copy(name = newName) else grouped
            if (result.group in hiddenGroups) continue
            visible.add(result)
        }
        if (groupOrder.isEmpty()) return reorder(visible)

        val rank = HashMap<String, Int>()
        groupOrder.forEachIndexed { index, group -> rank[group] = index }
        // مرتب‌سازی پایدار است؛ ترتیب کانال‌های هر دسته تغییر نمی‌کند.
        return reorder(visible.sortedBy { rank[it.group] ?: Int.MAX_VALUE })
    }

    /**
     * کانال‌های دارای ترتیب شخصی همیشه بالاتر از کانال‌های بدون ترتیب (مثلاً موارد جدید پس از Refresh)
     * و دقیقاً بر اساس ترتیب ذخیره‌شده قرار می‌گیرند. هیچ کانالی حذف یا تکراری نمی‌شود.
     */
    private fun reorder(list: List<Channel>): List<Channel> {
        if (channelOrder.isEmpty()) return list
        val result = ArrayList(list)
        for ((group, urls) in channelOrder) {
            val rank = HashMap<String, Int>()
            urls.forEachIndexed { index, url ->
                if (url !in rank) rank[url] = index
            }
            val groupSlots = list.indices.filter { result[it].group == group }
            if (groupSlots.size < 2) continue
            val groupChannels = groupSlots.map { result[it] }
            val ordered = groupChannels
                .filter { it.url in rank }
                .sortedBy { rank[it.url] }
            if (ordered.isEmpty()) continue
            val unordered = groupChannels.filter { it.url !in rank }
            val merged = ordered + unordered
            groupSlots.forEachIndexed { i, slot -> result[slot] = merged[i] }
        }
        return result
    }
}

/**
 * ذخیره‌ی ویرایش‌ها روی دیسک (یک فایل JSON برای هر پلی‌لیست) با کش حافظه.
 * نوشتن روی ریسه‌ی پس‌زمینه انجام می‌شود تا رابط کاربری روی تلویزیون کند نشود.
 */
class ChannelEditsStore private constructor(context: Context) {

    private val dir: File = context.applicationContext.noBackupFilesDir
    private val cache = HashMap<String, PlaylistEdits>()
    private val io = Executors.newSingleThreadExecutor()

    private val _changes = MutableStateFlow(0)
    /** با هر تغییر یکی زیاد می‌شود تا صفحه‌ها دوباره محاسبه شوند. */
    val changes: StateFlow<Int> = _changes.asStateFlow()

    @Synchronized
    fun editsFor(playlistId: String): PlaylistEdits =
        cache.getOrPut(playlistId) { read(playlistId) }

    @Synchronized
    fun save(playlistId: String, edits: PlaylistEdits) {
        cache[playlistId] = edits
        _changes.value = _changes.value + 1
        io.execute { write(playlistId, edits) }
    }

    /** تغییر را اعمال می‌کند و نسخه‌ی قبلی را برای «بازگردانی» برمی‌گرداند. */
    @Synchronized
    fun update(playlistId: String, transform: (PlaylistEdits) -> PlaylistEdits): PlaylistEdits {
        val previous = editsFor(playlistId)
        save(playlistId, transform(previous))
        return previous
    }

    @Synchronized
    fun delete(playlistId: String) {
        cache.remove(playlistId)
        io.execute { fileFor(playlistId).delete() }
    }

    private fun fileFor(playlistId: String): File {
        val safe = playlistId.filter { it.isLetterOrDigit() || it == '-' || it == '_' }
        return File(dir, "channel_edits_$safe.json")
    }

    private fun read(playlistId: String): PlaylistEdits {
        return try {
            val file = fileFor(playlistId)
            if (!file.exists()) return PlaylistEdits()
            val root = JSONObject(file.readText(Charsets.UTF_8))
            PlaylistEdits(
                hiddenUrls = root.optJSONArray(K_HIDDEN).toStringSet(),
                deletedUrls = root.optJSONArray(K_DELETED).toStringSet(),
                movedTo = root.optJSONObject(K_MOVED).toStringMap(),
                hiddenGroups = root.optJSONArray(K_HIDDEN_GROUPS).toStringSet(),
                groupOrder = root.optJSONArray(K_ORDER).toStringList(),
                engineByGroup = root.optJSONObject(K_ENGINE_GROUP).toStringMap(),
                engineByUrl = root.optJSONObject(K_ENGINE_URL).toStringMap(),
                renamed = root.optJSONObject(K_RENAMED).toStringMap(),
                channelOrder = root.optJSONObject(K_CHANNEL_ORDER).toListMap(),
            )
        } catch (e: Exception) {
            PlaylistEdits()
        }
    }

    private fun write(playlistId: String, edits: PlaylistEdits) {
        try {
            if (!dir.exists()) dir.mkdirs()
            val target = fileFor(playlistId)
            val root = JSONObject().apply {
                put(K_HIDDEN, JSONArray(edits.hiddenUrls.toList()))
                put(K_DELETED, JSONArray(edits.deletedUrls.toList()))
                put(K_MOVED, JSONObject(edits.movedTo))
                put(K_HIDDEN_GROUPS, JSONArray(edits.hiddenGroups.toList()))
                put(K_ORDER, JSONArray(edits.groupOrder))
                put(K_ENGINE_GROUP, JSONObject(edits.engineByGroup))
                put(K_ENGINE_URL, JSONObject(edits.engineByUrl))
                put(K_RENAMED, JSONObject(edits.renamed))
                put(
                    K_CHANNEL_ORDER,
                    JSONObject().also { map ->
                        edits.channelOrder.forEach { (group, urls) -> map.put(group, JSONArray(urls)) }
                    }
                )
            }
            val temp = File(dir, target.name + ".tmp")
            temp.writeText(root.toString(), Charsets.UTF_8)
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
        } catch (e: Exception) {
            // ذخیره ناموفق بود؛ ویرایش‌ها تا بستن برنامه در حافظه می‌مانند.
        }
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        val out = ArrayList<String>(length())
        for (i in 0 until length()) out.add(optString(i))
        return out
    }

    private fun JSONObject?.toListMap(): Map<String, List<String>> {
        if (this == null) return emptyMap()
        val out = HashMap<String, List<String>>()
        val names = keys()
        while (names.hasNext()) {
            val name = names.next()
            out[name] = optJSONArray(name).toStringList()
        }
        return out
    }

    private fun JSONArray?.toStringSet(): Set<String> = toStringList().toHashSet()

    private fun JSONObject?.toStringMap(): Map<String, String> {
        if (this == null) return emptyMap()
        val out = HashMap<String, String>()
        val keys = keys()
        while (keys.hasNext()) {
            val key = keys.next()
            out[key] = optString(key)
        }
        return out
    }

    companion object {
        private const val K_HIDDEN = "hiddenUrls"
        private const val K_DELETED = "deletedUrls"
        private const val K_MOVED = "movedTo"
        private const val K_HIDDEN_GROUPS = "hiddenGroups"
        private const val K_ORDER = "groupOrder"
        private const val K_ENGINE_GROUP = "engineByGroup"
        private const val K_ENGINE_URL = "engineByUrl"
        private const val K_RENAMED = "renamed"
        private const val K_CHANNEL_ORDER = "channelOrder"

        @Volatile
        private var instance: ChannelEditsStore? = null

        fun of(context: Context): ChannelEditsStore =
            instance ?: synchronized(this) {
                instance ?: ChannelEditsStore(context).also { instance = it }
            }
    }
}
