package com.novaiptv.app.ui.sports

import android.content.Context
import com.novaiptv.app.data.Channel
import com.novaiptv.app.data.PlaylistEdits
import com.novaiptv.app.data.SelectionPriority
import com.novaiptv.app.player.PlayerBackend
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.Executors

/** محل قرارگیری موارد منتقل‌شده داخل دسته مقصد. */
enum class SportsMovePlacement {
    START,
    END,
    BEFORE,
    AFTER
}

/** جهت مرتب‌سازی دستی با ریموت. */
enum class SportsReorderDirection {
    UP,
    DOWN,
    TOP,
    BOTTOM
}

/**
 * وضعیت مدیریتی اختصاصی Sports برای هر پلی‌لیست (ذخیرهٔ دائمی کنار ChannelEditsStore).
 * شامل انتقال واقعی بین دسته‌های ورزشی، ترتیب دستی، حذف از دسته، موتور دسته و پیش‌فرض Sports است.
 * مخفی‌سازی و حذف کامل از پلی‌لیست و تنظیم اختصاصی موتور کانال مستقیماً روی ChannelEditsStore واقعی ذخیره می‌شوند.
 */
data class SportsManageState(
    /** آدرس کانال ← شناسه دستهٔ ورزشی (football / basketball / tennis / other). */
    val categoryByUrl: Map<String, String> = emptyMap(),
    /** ترتیب دستی دسته‌های ورزشی. */
    val categoryOrder: List<String> = emptyList(),
    /** شناسه دستهٔ ورزشی ← ترتیب دستی آدرس کانال‌ها داخل آن دسته. */
    val channelOrder: Map<String, List<String>> = emptyMap(),
    /** شناسه دستهٔ ورزشی ← آدرس کانال‌هایی که فقط از این دسته حذف شده‌اند (نه از پلی‌لیست!). */
    val removedFromCategory: Map<String, Set<String>> = emptyMap(),
    /** دسته‌های ورزشی مخفی‌شده. */
    val hiddenCategories: Set<String> = emptySet(),
    /** شناسه دستهٔ ورزشی ← نام PlayerBackend اختصاصی دسته. */
    val engineByCategory: Map<String, String> = emptyMap(),
    /** نام PlayerBackend پیش‌فرض اختصاصی بخش Sports (null = پیروی از پیش‌فرض برنامه). */
    val defaultEngine: String? = null
)

/** منطق خالص و قابل تست مدیریت دسته‌ها و کانال‌های ورزشی. */
object SportsManageLogic {

    /**
     * معکوس کردن انتخاب‌های فعلی با حفظ لیست مرتب.
     */
    fun invertSelection(allKeys: List<String>, currentSelected: List<String>): List<String> {
        val currentSet = currentSelected.toHashSet()
        return allKeys.distinct().filterNot { it in currentSet }
    }

    /**
     * بسط انتخاب‌های دسته و کانال بدون هیچ مورد تکراری.
     * - اگر کاربر داخل دسته مشخصی باشد و کانال‌هایی را تیک زده باشد، انتخاب سطح دسته کنار گذاشته می‌شود.
     * - اگر دسته و کانال‌های داخل آن هم‌زمان تیک خورده باشند، هر کانال فقط یک بار پردازش می‌شود.
     * - ترتیب تیک‌زدن کاربر کاملاً حفظ می‌شود.
     */
    fun resolveTargetChannels(
        selectedOrderedUrls: List<String>,
        selectedOrderedCategoryIds: List<String>,
        allSportsChannels: List<Channel>,
        state: SportsManageState,
        focusedCategory: SportsCategory? = null
    ): List<Channel> {
        val byUrl = LinkedHashMap<String, Channel>(allSportsChannels.size)
        for (ch in allSportsChannels) {
            byUrl.putIfAbsent(ch.url, ch)
        }

        val ordered = LinkedHashMap<String, Channel>()
        if (focusedCategory != null && focusedCategory != SportsCategory.ALL && selectedOrderedUrls.isNotEmpty()) {
            for (url in selectedOrderedUrls) {
                val ch = byUrl[url] ?: continue
                if (SportsCategoryClassifier.classify(ch, state) == focusedCategory) {
                    ordered.putIfAbsent(url, ch)
                }
            }
            return ordered.values.toList()
        }

        // ابتدا کانال‌های دسته‌های انتخاب‌شده (به ترتیب انتخاب دسته و ترتیب فعلی داخل دسته)
        for (catId in selectedOrderedCategoryIds) {
            val cat = SportsCategory.entries.firstOrNull { it.id == catId } ?: continue
            if (cat == SportsCategory.ALL) continue
            val inCategory = SportsCategoryClassifier.channelsForCategory(allSportsChannels, cat, state)
            for (ch in inCategory) {
                ordered.putIfAbsent(ch.url, ch)
            }
        }
        // سپس کانال‌های انتخاب‌شده به‌صورت فردی (به ترتیب انتخاب کاربر، بدون تکرار)
        for (url in selectedOrderedUrls) {
            val ch = byUrl[url] ?: continue
            ordered.putIfAbsent(url, ch)
        }
        return ordered.values.toList()
    }

    /**
     * انتقال واقعی کانال‌ها به دسته مقصد بدون کپی‌کردن و بدون ایجاد مورد تکراری.
     * ترتیب انتخاب کاربر حفظ می‌شود و اولین مورد انتخاب‌شده بالاتر از بقیه قرار می‌گیرد.
     */
    fun moveChannelsToCategory(
        state: SportsManageState,
        allSportsChannels: List<Channel>,
        movedUrlsInSelectionOrder: List<String>,
        targetCategory: SportsCategory,
        placement: SportsMovePlacement,
        anchorUrl: String? = null
    ): SportsManageState {
        if (targetCategory == SportsCategory.ALL) return state
        val orderedUnique = movedUrlsInSelectionOrder.distinct()
        if (orderedUnique.isEmpty()) return state
        val movedSet = orderedUnique.toHashSet()

        // ۱. ثبت دسته جدید برای هر کانال منتقل‌شده
        val nextCatByUrl = state.categoryByUrl.toMutableMap()
        for (url in orderedUnique) {
            nextCatByUrl[url] = targetCategory.id
        }

        // ۲. حذف از لیست removedFromCategory دسته مقصد (چون کاربر خودش منتقل کرده)
        val nextRemoved = state.removedFromCategory.toMutableMap()
        val targetRemoved = nextRemoved[targetCategory.id]
        if (targetRemoved != null) {
            val cleaned = targetRemoved - movedSet
            if (cleaned.isEmpty()) nextRemoved.remove(targetCategory.id) else nextRemoved[targetCategory.id] = cleaned
        }

        // ۳. حذف واقعی موارد منتقل‌شده از ترتیب سایر دسته‌ها تا کپی یا تکرار رخ ندهد
        val nextOrder = state.channelOrder.toMutableMap()
        for ((catId, urls) in state.channelOrder) {
            if (catId == targetCategory.id) continue
            val remaining = urls.filterNot { it in movedSet }
            if (remaining.isEmpty()) nextOrder.remove(catId) else nextOrder[catId] = remaining
        }

        // ۴. درج دقیق داخل دسته مقصد بر اساس START / END / BEFORE / AFTER
        val currentTargetUrls = SportsCategoryClassifier
            .channelsForCategory(allSportsChannels, targetCategory, state)
            .map { it.url }
            .filterNot { it in movedSet }

        val merged = insertAtPlacement(
            existing = currentTargetUrls,
            movedInOrder = orderedUnique,
            placement = placement,
            anchorUrl = anchorUrl
        )
        nextOrder[targetCategory.id] = merged

        return state.copy(
            categoryByUrl = nextCatByUrl,
            channelOrder = nextOrder,
            removedFromCategory = nextRemoved
        )
    }

    /** درج لیست مرتب موارد داخل لیست مقصد بدون هیچ تکرار یا حذف. */
    fun insertAtPlacement(
        existing: List<String>,
        movedInOrder: List<String>,
        placement: SportsMovePlacement,
        anchorUrl: String?
    ): List<String> {
        val uniqueMoved = movedInOrder.distinct()
        val movedSet = uniqueMoved.toHashSet()
        val base = existing.filterNot { it in movedSet }

        return when (placement) {
            SportsMovePlacement.START -> uniqueMoved + base
            SportsMovePlacement.END -> base + uniqueMoved
            SportsMovePlacement.BEFORE -> {
                val idx = anchorUrl?.let { base.indexOf(it) } ?: -1
                if (idx < 0) uniqueMoved + base
                else base.subList(0, idx) + uniqueMoved + base.subList(idx, base.size)
            }
            SportsMovePlacement.AFTER -> {
                val idx = anchorUrl?.let { base.indexOf(it) } ?: -1
                if (idx < 0) base + uniqueMoved
                else base.subList(0, idx + 1) + uniqueMoved + base.subList(idx + 1, base.size)
            }
        }
    }

    /** مرتب‌سازی دستی کانال‌ها داخل یک دسته با حفظ ترتیب انتخاب و بدون حذف/تکرار. */
    fun reorderChannelsInCategory(
        state: SportsManageState,
        allSportsChannels: List<Channel>,
        category: SportsCategory,
        selectedOrderedUrls: List<String>,
        direction: SportsReorderDirection
    ): SportsManageState {
        val currentUrls = SportsCategoryClassifier
            .channelsForCategory(allSportsChannels, category, state)
            .map { it.url }
        val updated = SelectionPriority.reorderBySelectionOrder(
            allKeys = currentUrls,
            selectedOrderedKeys = selectedOrderedUrls,
            direction = when (direction) {
                SportsReorderDirection.UP -> com.novaiptv.app.data.PriorityMoveDirection.UP
                SportsReorderDirection.DOWN -> com.novaiptv.app.data.PriorityMoveDirection.DOWN
                SportsReorderDirection.TOP -> com.novaiptv.app.data.PriorityMoveDirection.TOP
                SportsReorderDirection.BOTTOM -> com.novaiptv.app.data.PriorityMoveDirection.BOTTOM
            }
        )
        if (updated == currentUrls) return state
        val nextOrder = state.channelOrder.toMutableMap()
        nextOrder[category.id] = updated
        return state.copy(channelOrder = nextOrder)
    }

    /** مرتب‌سازی دستی دسته‌های ورزشی. */
    fun reorderCategories(
        state: SportsManageState,
        currentCategoryIds: List<String>,
        selectedOrderedCategoryIds: List<String>,
        direction: SportsReorderDirection
    ): SportsManageState {
        val updated = SelectionPriority.reorderBySelectionOrder(
            allKeys = currentCategoryIds,
            selectedOrderedKeys = selectedOrderedCategoryIds,
            direction = when (direction) {
                SportsReorderDirection.UP -> com.novaiptv.app.data.PriorityMoveDirection.UP
                SportsReorderDirection.DOWN -> com.novaiptv.app.data.PriorityMoveDirection.DOWN
                SportsReorderDirection.TOP -> com.novaiptv.app.data.PriorityMoveDirection.TOP
                SportsReorderDirection.BOTTOM -> com.novaiptv.app.data.PriorityMoveDirection.BOTTOM
            }
        )
        return if (updated == currentCategoryIds) state else state.copy(categoryOrder = updated)
    }

    /**
     * حذف کانال‌ها فقط از دسته فعلی (بدون حذف از Playlist!).
     */
    fun removeFromCategory(
        state: SportsManageState,
        category: SportsCategory,
        urls: Collection<String>
    ): SportsManageState {
        if (category == SportsCategory.ALL || urls.isEmpty()) return state
        val urlSet = urls.toHashSet()
        val nextRemoved = state.removedFromCategory.toMutableMap()
        val existingRemoved = nextRemoved[category.id] ?: emptySet()
        nextRemoved[category.id] = existingRemoved + urlSet

        val nextOrder = state.channelOrder.toMutableMap()
        nextOrder[category.id]?.let { existingOrder ->
            val cleaned = existingOrder.filterNot { it in urlSet }
            if (cleaned.isEmpty()) nextOrder.remove(category.id) else nextOrder[category.id] = cleaned
        }

        return state.copy(removedFromCategory = nextRemoved, channelOrder = nextOrder)
    }

    /** شمارش کانال‌هایی داخل دسته‌های انتخاب‌شده که موتور اختصاصی (engineByUrl) دارند. */
    fun countChannelEngineOverrides(
        categories: Collection<SportsCategory>,
        allSportsChannels: List<Channel>,
        state: SportsManageState,
        edits: PlaylistEdits
    ): Int {
        if (categories.isEmpty() || edits.engineByUrl.isEmpty()) return 0
        val catSet = categories.toHashSet()
        return allSportsChannels
            .asSequence()
            .filter { SportsCategoryClassifier.classify(it, state) in catSet }
            .map { it.url }
            .distinct()
            .count { it in edits.engineByUrl }
    }

    /**
     * اولویت واقعی موتور پخش برای کانال‌های Sports:
     * ۱. موتور اختصاصی کانال (edits.engineByUrl)
     * ۲. موتور اختصاصی دسته ورزشی (sportsState.engineByCategory)
     * ۳. موتور اختصاصی گروه پلی‌لیست (edits.engineByGroup)
     * ۴. موتور پیش‌فرض Sports (sportsState.defaultEngine)
     * ۵. موتور پیش‌فرض برنامه (appDefault)
     */
    fun resolveEffectiveEngine(
        channel: Channel,
        edits: PlaylistEdits,
        sportsState: SportsManageState,
        appDefault: PlayerBackend
    ): PlayerBackend {
        val catId = SportsCategoryClassifier.classify(channel, sportsState).id
        val name = edits.engineByUrl[channel.url]
            ?: sportsState.engineByCategory[catId]
            ?: edits.engineByGroup[channel.group]
            ?: sportsState.defaultEngine
        return PlayerBackend.entries.firstOrNull { it.name == name } ?: appDefault
    }
}

/**
 * ذخیره‌سازی دائمی و مستقل برای هر پلی‌لیست (در noBackupFilesDir، اتمی و بدون بلاک UI).
 * ساختار دقیقاً هم‌الگو با ChannelEditsStore موجود پروژه است.
 */
class SportsManageStore private constructor(context: Context) {

    private val dir: File = context.applicationContext.noBackupFilesDir
    private val cache = HashMap<String, SportsManageState>()
    private val io = Executors.newSingleThreadExecutor()

    private val _changes = MutableStateFlow(0)
    val changes: StateFlow<Int> = _changes.asStateFlow()

    @Synchronized
    fun stateFor(playlistId: String): SportsManageState =
        cache.getOrPut(playlistId) { read(playlistId) }

    @Synchronized
    fun save(playlistId: String, state: SportsManageState) {
        cache[playlistId] = state
        _changes.value = _changes.value + 1
        io.execute { write(playlistId, state) }
    }

    /** تغییر تراکنشی با بازگرداندن وضعیت قبلی برای Undo. */
    @Synchronized
    fun update(playlistId: String, transform: (SportsManageState) -> SportsManageState): SportsManageState {
        val previous = stateFor(playlistId)
        val next = transform(previous)
        if (next != previous) save(playlistId, next)
        return previous
    }

    private fun fileFor(playlistId: String): File {
        val safe = playlistId.filter { it.isLetterOrDigit() || it == '-' || it == '_' }
        return File(dir, "sports_manage_$safe.json")
    }

    private fun read(playlistId: String): SportsManageState {
        return try {
            val file = fileFor(playlistId)
            if (!file.exists()) return SportsManageState()
            val root = JSONObject(file.readText(Charsets.UTF_8))
            SportsManageState(
                categoryByUrl = root.optJSONObject(K_CAT_BY_URL).toStringMap(),
                categoryOrder = root.optJSONArray(K_CAT_ORDER).toStringList(),
                channelOrder = root.optJSONObject(K_CH_ORDER).toListMap(),
                removedFromCategory = root.optJSONObject(K_REMOVED).toSetMap(),
                hiddenCategories = root.optJSONArray(K_HIDDEN_CATS).toStringSet(),
                engineByCategory = root.optJSONObject(K_ENGINE_CAT).toStringMap(),
                defaultEngine = root.optString(K_DEFAULT_ENGINE).takeIf { it.isNotBlank() }
            )
        } catch (_: Exception) {
            SportsManageState()
        }
    }

    private fun write(playlistId: String, state: SportsManageState) {
        try {
            if (!dir.exists()) dir.mkdirs()
            val target = fileFor(playlistId)
            val root = JSONObject().apply {
                put(K_CAT_BY_URL, JSONObject(state.categoryByUrl))
                put(K_CAT_ORDER, JSONArray(state.categoryOrder))
                put(
                    K_CH_ORDER,
                    JSONObject().also { obj ->
                        state.channelOrder.forEach { (k, v) -> obj.put(k, JSONArray(v)) }
                    }
                )
                put(
                    K_REMOVED,
                    JSONObject().also { obj ->
                        state.removedFromCategory.forEach { (k, v) -> obj.put(k, JSONArray(v.toList())) }
                    }
                )
                put(K_HIDDEN_CATS, JSONArray(state.hiddenCategories.toList()))
                put(K_ENGINE_CAT, JSONObject(state.engineByCategory))
                if (state.defaultEngine != null) put(K_DEFAULT_ENGINE, state.defaultEngine)
            }
            val temp = File(dir, target.name + ".tmp")
            temp.writeText(root.toString(), Charsets.UTF_8)
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
        } catch (_: Exception) {
            // حالت حافظه حفظ می‌شود تا برنامه کرش نکند.
        }
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return List(length()) { optString(it) }
    }

    private fun JSONArray?.toStringSet(): Set<String> = toStringList().toHashSet()

    private fun JSONObject?.toStringMap(): Map<String, String> {
        if (this == null) return emptyMap()
        val out = HashMap<String, String>()
        val it = keys()
        while (it.hasNext()) {
            val k = it.next()
            out[k] = optString(k)
        }
        return out
    }

    private fun JSONObject?.toListMap(): Map<String, List<String>> {
        if (this == null) return emptyMap()
        val out = HashMap<String, List<String>>()
        val it = keys()
        while (it.hasNext()) {
            val k = it.next()
            out[k] = optJSONArray(k).toStringList()
        }
        return out
    }

    private fun JSONObject?.toSetMap(): Map<String, Set<String>> {
        if (this == null) return emptyMap()
        val out = HashMap<String, Set<String>>()
        val it = keys()
        while (it.hasNext()) {
            val k = it.next()
            out[k] = optJSONArray(k).toStringSet()
        }
        return out
    }

    companion object {
        private const val K_CAT_BY_URL = "categoryByUrl"
        private const val K_CAT_ORDER = "categoryOrder"
        private const val K_CH_ORDER = "channelOrder"
        private const val K_REMOVED = "removedFromCategory"
        private const val K_HIDDEN_CATS = "hiddenCategories"
        private const val K_ENGINE_CAT = "engineByCategory"
        private const val K_DEFAULT_ENGINE = "defaultEngine"

        @Volatile
        private var instance: SportsManageStore? = null

        fun of(context: Context): SportsManageStore =
            instance ?: synchronized(this) {
                instance ?: SportsManageStore(context).also { instance = it }
            }
    }
}
