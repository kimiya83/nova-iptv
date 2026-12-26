package com.novaiptv.app.ui.settings

import com.novaiptv.app.ui.components.longOkPress
import com.novaiptv.app.ui.channels.ChannelMoveDialog
import com.novaiptv.app.data.user.UserDataRepository
import android.widget.Toast
import androidx.activity.compose.BackHandler
import com.novaiptv.app.ui.channels.NewCategoryDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import com.novaiptv.app.data.Channel
import com.novaiptv.app.data.ChannelRepository
import com.novaiptv.app.data.ChannelEditsStore
import com.novaiptv.app.data.PlaylistEdits
import com.novaiptv.app.data.SelectionPriority
import com.novaiptv.app.data.playlist.PlaylistRepository
import com.novaiptv.app.player.PlayerBackend
import com.novaiptv.app.ui.components.NovaChoiceDialog
import com.novaiptv.app.ui.components.engineLabel
import com.novaiptv.app.ui.components.engineOptions
import com.novaiptv.app.ui.components.engineShortLabel
import com.novaiptv.app.ui.components.parseBackend
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class ManageView { MENU, CATEGORIES, CHANNELS, TRASH, LONG_PRESS }

private sealed interface RawState {
    data object Loading : RawState
    data class Ready(val channels: List<Channel>) : RawState
    data class Failed(val message: String) : RawState
}

private data class CategoryRow(
    val name: String,
    val total: Int,
    val hiddenCount: Int,
    val isHidden: Boolean,
    val engine: PlayerBackend?,
)

// ───────────────────────── Entry point ─────────────────────────

/**
 * کاشی «مدیریت کانال‌ها» در تنظیمات.
 * ویرایش‌ها فقط روی پلی‌لیست فعال اعمال می‌شوند و جدا از خود پلی‌لیست ذخیره می‌شوند.
 */
@Composable
fun ChannelManagementScreen(
    playlistRepository: PlaylistRepository,
    channelRepository: ChannelRepository,
    userDataRepository: UserDataRepository,
    onOpenPlaylists: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val store = remember { ChannelEditsStore.of(context) }
    val scope = rememberCoroutineScope()
    val playlists by playlistRepository.playlists.collectAsState()
    val activeId by playlistRepository.activeId.collectAsState()
    val playlist = playlists.firstOrNull { it.id == activeId } ?: playlists.firstOrNull()
    val playlistId = playlist?.id

    var view by remember { mutableStateOf(ManageView.MENU) }
    var openCategory by remember { mutableStateOf<String?>(null) }
    var reloadTick by remember { mutableIntStateOf(0) }
    var rawState by remember { mutableStateOf<RawState>(RawState.Loading) }
    var undo by remember { mutableStateOf<UndoState?>(null) }
    var categoryMenu by remember { mutableStateOf<CategoryRow?>(null) }
    var movingCategory by remember { mutableStateOf<String?>(null) }
    var movePick by remember { mutableStateOf<List<String>?>(null) }
    var newCategoryFor by remember { mutableStateOf<List<String>?>(null) }
    var enginePickUrls by remember { mutableStateOf<List<String>?>(null) }
    var enginePickGroup by remember { mutableStateOf<String?>(null) }
    var pendingCategoryEngine by remember { mutableStateOf<Pair<String, PlayerBackend?>?>(null) }

    val changes by store.changes.collectAsState()
    val edits = remember(changes, playlistId) {
        if (playlistId != null) store.editsFor(playlistId) else PlaylistEdits()
    }

    BackHandler {
        when (view) {
            ManageView.MENU -> onBack()
            ManageView.CHANNELS -> {
                view = ManageView.CATEGORIES
            }
            else -> {
                view = ManageView.MENU
            }
        }
    }

    // لیست خام (بدون ویرایش‌ها) تا کانال‌های پنهان و حذف‌شده هم دیده شوند
    LaunchedEffect(playlistId, reloadTick) {
        val target = playlist
        if (target == null) {
            rawState = RawState.Failed("")
            return@LaunchedEffect
        }
        rawState = RawState.Loading
        rawState = when (val result = channelRepository.fetchChannels(target, applyEdits = false)) {
            is ChannelRepository.Result.Success -> RawState.Ready(result.channels)
            is ChannelRepository.Result.Error -> RawState.Failed(result.message)
        }
    }

    LaunchedEffect(undo) {
        if (undo != null) {
            delay(8_000)
            undo = null
        }
    }

    val raw = (rawState as? RawState.Ready)?.channels
    val categories = remember(raw, edits) {
        if (raw == null) emptyList() else buildCategories(raw, edits)
    }
    val rawByUrl = remember(raw) { raw?.associateBy { it.url } ?: emptyMap() }

    fun mutate(message: String, transform: (PlaylistEdits) -> PlaylistEdits) {
        val pid = playlistId ?: return
        val previous = store.update(pid, transform)
        undo = UndoState(message, previous, pid)
    }

    fun moveCategory(index: Int, delta: Int) {
        val names = categories.map { it.name }.toMutableList()
        val target = index + delta
        if (index !in names.indices || target !in names.indices) return
        val tmp = names[index]
        names[index] = names[target]
        names[target] = tmp
        mutate("ترتیب دسته‌ها تغییر کرد") { it.copy(groupOrder = names) }
    }

    fun moveChannels(urls: List<String>, target: String) {
        val cleanTarget = target.trim()
        val orderedUnique = urls.distinct()
        if (cleanTarget.isEmpty() || orderedUnique.isEmpty()) return
        val allRaw = raw.orEmpty()
        mutate("${orderedUnique.size} کانال به «$cleanTarget» منتقل شد") { current ->
            val newMoved = current.movedTo.toMutableMap()
            for (url in orderedUnique) {
                if (rawByUrl[url]?.group == cleanTarget) newMoved.remove(url) else newMoved[url] = cleanTarget
            }
            val visibleInTarget = allRaw.filter {
                it.url !in current.deletedUrls && current.effectiveGroup(it) == cleanTarget
            }
            val targetOrder = current.channelOrder[cleanTarget]
            val existingTargetUrls = if (targetOrder.isNullOrEmpty()) {
                visibleInTarget.map { it.url }
            } else {
                val rank = HashMap<String, Int>()
                targetOrder.forEachIndexed { idx, url -> if (url !in rank) rank[url] = idx }
                val ordered = visibleInTarget.filter { it.url in rank }.sortedBy { rank[it.url] }
                val unordered = visibleInTarget.filter { it.url !in rank }
                (ordered + unordered).map { it.url }
            }
            val orderMap = current.channelOrder.toMutableMap()
            orderMap[cleanTarget] = SelectionPriority.mergeIntoDestination(
                existingTargetUrls = existingTargetUrls,
                movedUrlsInSelectionOrder = orderedUnique,
                placeAtTop = true
            )
            current.copy(movedTo = newMoved, channelOrder = orderMap)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(ManageBgTop, ManageBgBottom))),
    ) {
        if (view == ManageView.MENU) {
            ManageMenu(
                playlistName = playlist?.name,
                onProvider = onOpenPlaylists,
                onCategories = { view = ManageView.CATEGORIES },
                onTrash = { view = ManageView.TRASH },
                onLongPressMenu = { view = ManageView.LONG_PRESS },
            )
        } else if (view == ManageView.LONG_PRESS) {
            ChannelMenuSettings()
        } else {
            when (val state = rawState) {
                RawState.Loading -> CenterMessage(text = "در حال دریافت لیست کانال‌ها…")
                is RawState.Failed -> {
                    if (playlist == null) {
                        CenterMessage(
                            text = "هنوز پلی‌لیستی ثبت نشده است.",
                            buttonLabel = "رفتن به پلی‌لیست‌ها",
                            onButton = onOpenPlaylists,
                        )
                    } else {
                        CenterMessage(
                            text = state.message.ifBlank { "دریافت لیست ناموفق بود." },
                            buttonLabel = "تلاش دوباره",
                            onButton = { reloadTick++ },
                        )
                    }
                }
                is RawState.Ready -> when (view) {
                    ManageView.CATEGORIES -> {
                        ListScreen(
                            title = "ویرایش دسته‌ها و کانال‌ها",
                            subtitle = "OK گزینه‌ها  •  نگه‌داشتن OK جابه‌جایی  •  ${categories.size} دسته",
                        ) {
                            PagedColumn(items = categories, modifier = Modifier.weight(1f)) { _, category, rowModifier ->
                                val hiddenInfo = if (category.hiddenCount > 0) "  (${category.hiddenCount} پنهان)" else ""
                                ListRow(
                                    label = category.name,
                                    tag = listOfNotNull(
                                        if (category.isHidden) "پنهان" else null,
                                        category.engine?.let { engineShortLabel(it) },
                                    ).joinToString(" • ").ifEmpty { null },
                                    trailing = "${category.total} کانال$hiddenInfo",
                                    modifier = rowModifier.longOkPress { movingCategory = category.name },
                                    onClick = { categoryMenu = category },
                                )
                            }
                        }
                    }

                    ManageView.CHANNELS -> {
                        val category = openCategory.orEmpty()
                        val channels = remember(state.channels, edits, category) {
                            val visible = state.channels.filter {
                                it.url !in edits.deletedUrls && edits.effectiveGroup(it) == category
                            }
                            val order = edits.channelOrder[category]
                            if (order.isNullOrEmpty()) visible else {
                                val rank = HashMap<String, Int>()
                                order.forEachIndexed { idx, url -> if (url !in rank) rank[url] = idx }
                                val ordered = visible.filter { it.url in rank }.sortedBy { rank[it.url] }
                                val unordered = visible.filter { it.url !in rank }
                                ordered + unordered
                            }
                        }
                        ChannelEditor(
                            title = category,
                            subtitle = "ویرایش کانال‌ها",
                            channels = channels,
                            tagFor = { channel ->
                                listOfNotNull(
                                    if (channel.url in edits.hiddenUrls) "پنهان" else null,
                                    parseBackend(edits.engineByUrl[channel.url])?.let { engineShortLabel(it) },
                                ).joinToString(" • ").ifEmpty { null }
                            },
                            actions = listOf(
                                EditorAction(
                                    label = { sel ->
                                        if (sel.isNotEmpty() && sel.all { it in edits.hiddenUrls }) "نمایش دوباره" else "پنهان کردن"
                                    },
                                    run = { sel ->
                                        val unhide = sel.all { it in edits.hiddenUrls }
                                        mutate(if (unhide) "${sel.size} کانال دوباره نمایش داده می‌شود" else "${sel.size} کانال پنهان شد") { current ->
                                            current.copy(
                                                hiddenUrls = if (unhide) current.hiddenUrls - sel else current.hiddenUrls + sel
                                            )
                                        }
                                    },
                                ),
                                EditorAction(
                                    label = { "حذف" },
                                    run = { sel ->
                                        mutate("${sel.size} کانال حذف شد") { current ->
                                            current.copy(
                                                deletedUrls = current.deletedUrls + sel,
                                                hiddenUrls = current.hiddenUrls - sel,
                                            )
                                        }
                                    },
                                ),
                                EditorAction(
                                    label = { "افزودن به علاقه‌مندی" },
                                    run = { sel ->
                                        val pid = playlistId
                                        if (pid != null) {
                                            val byUrl = channels.associateBy { it.url }
                                            val picked = sel.distinct().mapNotNull { url ->
                                                byUrl[url]?.let {
                                                    it.copy(
                                                        name = edits.renamed[it.url] ?: it.name,
                                                        group = edits.effectiveGroup(it)
                                                    )
                                                }
                                            }
                                            scope.launch {
                                                val count = userDataRepository.addFavorites(pid, picked)
                                                Toast.makeText(
                                                    context,
                                                    "$count کانال به علاقه‌مندی‌ها اضافه شد",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        }
                                    },
                                ),
                                EditorAction(
                                    label = { "انتقال به دسته…" },
                                    run = { sel -> movePick = sel },
                                ),
                                EditorAction(
                                    label = { "موتور پخش…" },
                                    run = { sel -> enginePickUrls = sel },
                                ),
                            ),
                        )
                    }

                    ManageView.TRASH -> {
                        val deleted = remember(state.channels, edits) {
                            state.channels.filter { it.url in edits.deletedUrls }
                        }
                        ChannelEditor(
                            title = "سطل بازیافت",
                            subtitle = "کانال‌های حذف‌شده",
                            channels = deleted,
                            tagFor = { if (it.group.isNotBlank()) "از «${it.group}»" else null },
                            actions = listOf(
                                EditorAction(
                                    label = { "بازیابی" },
                                    run = { sel ->
                                        mutate("${sel.size} کانال بازیابی شد") { current ->
                                            current.copy(deletedUrls = current.deletedUrls - sel)
                                        }
                                    },
                                ),
                            ),
                        )
                    }

                    ManageView.MENU, ManageView.LONG_PRESS -> Unit
                }
            }
        }

        val undoState = undo
        if (undoState != null) {
            UndoBar(
                state = undoState,
                modifier = Modifier.align(Alignment.BottomCenter),
                onUndo = {
                    store.save(undoState.playlistId, undoState.previous)
                    undo = null
                },
            )
        }
    }

    // منوی کوچک دسته
    val menu = categoryMenu
    if (menu != null) {
        val index = categories.indexOfFirst { it.name == menu.name }
        val options = buildList {
            add(
                DialogOption("ویرایش کانال‌های این دسته") {
                    openCategory = menu.name
                    view = ManageView.CHANNELS
                }
            )
            add(
                DialogOption(if (menu.isHidden) "نمایش دادن دسته" else "پنهان کردن دسته") {
                    mutate(if (menu.isHidden) "دسته نمایش داده می‌شود" else "دسته پنهان شد") { current ->
                        current.copy(
                            hiddenGroups = if (menu.isHidden) current.hiddenGroups - menu.name else current.hiddenGroups + menu.name
                        )
                    }
                }
            )
            add(DialogOption("موتور پخش این دسته…") { enginePickGroup = menu.name })
            add(DialogOption("جابه‌جایی دسته…") { movingCategory = menu.name })
            if (index > 0) add(DialogOption("بالا بردن دسته") { moveCategory(index, -1) })
            if (index in 0 until categories.lastIndex) add(DialogOption("پایین بردن دسته") { moveCategory(index, 1) })
        }
        ChoiceDialog(title = menu.name, options = options, onDismiss = { categoryMenu = null })
    }

    // جابه‌جایی دسته: چپ آخر لیست، راست اول لیست
    val moving = movingCategory
    if (moving != null) {
        val items = categories.map { Channel(name = it.name, url = it.name, group = "") }
        val current = items.firstOrNull { it.url == moving }
        if (current != null) {
            ChannelMoveDialog(
                channel = current,
                channels = items,
                onDone = { list ->
                    val names = list.map { it.url }
                    if (names != items.map { it.url }) {
                        mutate("ترتیب دسته‌ها تغییر کرد") { it.copy(groupOrder = names) }
                    }
                    movingCategory = null
                }
            )
        }
    }

    // انتخاب دسته مقصد برای انتقال کانال‌ها
    val pending = movePick
    if (pending != null) {
        val current = openCategory
        val targets = categories.filter { it.name != current }
        ChoiceDialog(
            title = "انتقال ${pending.size} کانال به…",
            options = listOf(DialogOption("➕ دستهٔ جدید…") { newCategoryFor = pending }) +
                targets.map { target ->
                    DialogOption(target.name) { moveChannels(pending, target.name) }
                },
            onDismiss = { movePick = null },
        )
    }

    val creatingFor = newCategoryFor
    if (creatingFor != null) {
        NewCategoryDialog(
            onCreate = { group ->
                moveChannels(creatingFor, group)
                newCategoryFor = null
            },
            onDismiss = { newCategoryFor = null },
        )
    }

    // انتخاب موتور پخش برای کانال‌های انتخاب‌شده
    val engineUrls = enginePickUrls
    if (engineUrls != null) {
        NovaChoiceDialog(
            title = "موتور پخش ${engineUrls.size} کانال",
            options = engineOptions(null) { picked ->
                val text = if (picked == null) "موتور ${engineUrls.size} کانال به پیش‌فرض برگشت" else "موتور ${engineUrls.size} کانال: ${engineLabel(picked)}"
                mutate(text) { current ->
                    val map = current.engineByUrl.toMutableMap()
                    for (url in engineUrls) {
                        if (picked == null) map.remove(url) else map[url] = picked.name
                    }
                    current.copy(engineByUrl = map)
                }
            },
            onDismiss = { enginePickUrls = null },
        )
    }

    // انتخاب موتور پخش برای یک دسته (با تأیید در صورت وجود تنظیم اختصاصی روی کانال‌ها)
    val engineGroup = enginePickGroup
    if (engineGroup != null) {
        NovaChoiceDialog(
            title = "موتور پخش «$engineGroup»",
            options = engineOptions(parseBackend(edits.engineByGroup[engineGroup])) { picked ->
                val text = if (picked == null) "موتور دسته به پیش‌فرض برگشت" else "موتور دسته: ${engineLabel(picked)}"
                val overrideCount = SelectionPriority.countChannelEngineOverrides(listOf(engineGroup), raw.orEmpty(), edits)
                if (overrideCount > 0) {
                    pendingCategoryEngine = engineGroup to picked
                } else {
                    mutate(text) { current ->
                        SelectionPriority.applyCategoryEngine(
                            edits = current,
                            groups = listOf(engineGroup),
                            allChannels = raw.orEmpty(),
                            picked = picked,
                            overwriteChannelOverrides = false
                        )
                    }
                }
            },
            onDismiss = { enginePickGroup = null },
        )
    }

    val pendingCatEngine = pendingCategoryEngine
    if (pendingCatEngine != null) {
        val (groupName, picked) = pendingCatEngine
        val overrideCount = SelectionPriority.countChannelEngineOverrides(listOf(groupName), raw.orEmpty(), edits)
        val engineName = if (picked == null) "پیش‌فرض" else engineLabel(picked)
        val text = if (picked == null) "موتور دسته به پیش‌فرض برگشت" else "موتور دسته: $engineName"
        CategoryEngineOverwriteDialog(
            overrideCount = overrideCount,
            engineName = engineName,
            onKeepChannelOverrides = {
                mutate(text) { current ->
                    SelectionPriority.applyCategoryEngine(
                        edits = current,
                        groups = listOf(groupName),
                        allChannels = raw.orEmpty(),
                        picked = picked,
                        overwriteChannelOverrides = false
                    )
                }
                pendingCategoryEngine = null
            },
            onOverwriteAll = {
                mutate(text) { current ->
                    SelectionPriority.applyCategoryEngine(
                        edits = current,
                        groups = listOf(groupName),
                        allChannels = raw.orEmpty(),
                        picked = picked,
                        overwriteChannelOverrides = true
                    )
                }
                pendingCategoryEngine = null
            },
            onDismiss = { pendingCategoryEngine = null }
        )
    }
}

private fun buildCategories(raw: List<Channel>, edits: PlaylistEdits): List<CategoryRow> {
    val counts = LinkedHashMap<String, IntArray>()
    for (channel in raw) {
        if (channel.url in edits.deletedUrls) continue
        val group = edits.effectiveGroup(channel)
        if (group.isBlank()) continue
        val numbers = counts.getOrPut(group) { IntArray(2) }
        numbers[0]++
        if (channel.url in edits.hiddenUrls) numbers[1]++
    }
    val rank = HashMap<String, Int>()
    edits.groupOrder.forEachIndexed { index, name -> rank[name] = index }
    return counts.entries
        .sortedBy { rank[it.key] ?: Int.MAX_VALUE }
        .map {
            CategoryRow(
                name = it.key,
                total = it.value[0],
                hiddenCount = it.value[1],
                isHidden = it.key in edits.hiddenGroups,
                engine = parseBackend(edits.engineByGroup[it.key]),
            )
        }
}
