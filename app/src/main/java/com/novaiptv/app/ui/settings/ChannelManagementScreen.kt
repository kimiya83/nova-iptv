package com.novaiptv.app.ui.settings

import com.novaiptv.app.ui.components.longOkPress
import com.novaiptv.app.ui.channels.ChannelMoveDialog
import com.novaiptv.app.data.user.UserDataRepository
import androidx.compose.foundation.horizontalScroll
import android.widget.Toast
import com.novaiptv.app.ui.theme.nova
import androidx.activity.compose.BackHandler
import com.novaiptv.app.ui.channels.NewCategoryDialog
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.novaiptv.app.data.Channel
import com.novaiptv.app.data.ChannelRepository
import com.novaiptv.app.data.ChannelEditsStore
import com.novaiptv.app.data.PlaylistEdits
import com.novaiptv.app.data.playlist.PlaylistRepository
import com.novaiptv.app.player.PlayerBackend
import com.novaiptv.app.player.QualityPrefs
import com.novaiptv.app.ui.components.NovaChoiceDialog
import com.novaiptv.app.ui.components.engineLabel
import com.novaiptv.app.ui.components.engineOptions
import com.novaiptv.app.ui.components.engineShortLabel
import com.novaiptv.app.ui.components.novaFocusSurface
import com.novaiptv.app.ui.components.parseBackend
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val Cyan get() = nova(0xFF00D4F0)
private val BgTop get() = nova(0xFF050B14)
private val BgBottom get() = nova(0xFF0D1B2A)
private val CardNormal get() = nova(0xFF0E2236)
private val CardBorder get() = nova(0xFF1E3A55)
private val TextSecondary get() = nova(0xFFB0C4D8)
private val TagBackground get() = nova(0xFF2A4A66)

/** هر بار فشردن دکمه چپ/راست در لیست‌های ویرایش، این‌قدر ردیف می‌پرد. */
private const val PAGE_JUMP = 8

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

private data class UndoState(
    val message: String,
    val previous: PlaylistEdits,
    val playlistId: String,
)

private class EditorAction(
    val label: (Set<String>) -> String,
    val run: (Set<String>) -> Unit,
)

private class DialogOption(
    val label: String,
    val onSelect: () -> Unit,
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
    var movePick by remember { mutableStateOf<Set<String>?>(null) }
    var newCategoryFor by remember { mutableStateOf<Set<String>?>(null) }
    var enginePickUrls by remember { mutableStateOf<Set<String>?>(null) }
    var enginePickGroup by remember { mutableStateOf<String?>(null) }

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

    fun moveChannels(urls: Set<String>, target: String) {
        mutate("${urls.size} کانال به «$target» منتقل شد") { current ->
            val newMoved = current.movedTo.toMutableMap()
            for (url in urls) {
                if (rawByUrl[url]?.group == target) newMoved.remove(url) else newMoved[url] = target
            }
            current.copy(movedTo = newMoved)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(BgTop, BgBottom))),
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
                            state.channels.filter {
                                it.url !in edits.deletedUrls && edits.effectiveGroup(it) == category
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
                                            val picked = channels.filter { it.url in sel }.map {
                                                it.copy(
                                                    name = edits.renamed[it.url] ?: it.name,
                                                    group = edits.effectiveGroup(it)
                                                )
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

    // انتخاب موتور پخش برای یک دسته
    val engineGroup = enginePickGroup
    if (engineGroup != null) {
        NovaChoiceDialog(
            title = "موتور پخش «$engineGroup»",
            options = engineOptions(parseBackend(edits.engineByGroup[engineGroup])) { picked ->
                val text = if (picked == null) "موتور دسته به پیش‌فرض برگشت" else "موتور دسته: ${engineLabel(picked)}"
                mutate(text) { current ->
                    val map = current.engineByGroup.toMutableMap()
                    if (picked == null) map.remove(engineGroup) else map[engineGroup] = picked.name
                    current.copy(engineByGroup = map)
                }
            },
            onDismiss = { enginePickGroup = null },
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

// ───────────────────────── Menu ─────────────────────────

@Composable
private fun ManageMenu(
    playlistName: String?,
    onProvider: () -> Unit,
    onCategories: () -> Unit,
    onTrash: () -> Unit,
    onLongPressMenu: () -> Unit,
) {
    val first = remember { FocusRequester() }
    val context = LocalContext.current
    var multiMode by remember { mutableStateOf(QualityPrefs.multiMode(context)) }
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 64.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Tv, contentDescription = null, tint = Cyan, modifier = Modifier.size(44.dp))
            Spacer(Modifier.width(14.dp))
            Column {
                Text("مدیریت کانال‌ها", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = if (playlistName.isNullOrBlank()) "Channel Management" else "پلی‌لیست فعال: $playlistName",
                    color = TextSecondary,
                    fontSize = 16.sp,
                )
            }
        }
        Spacer(Modifier.height(8.dp))

        MenuCard(
            icon = Icons.AutoMirrored.Filled.PlaylistAdd,
            title = "ارائه‌دهنده سرویس و پلی‌لیست‌ها",
            subtitle = "افزودن، ویرایش و حذف پلی‌لیست",
            modifier = Modifier.focusRequester(first),
            onClick = onProvider,
        )
        MenuCard(
            icon = Icons.Filled.Edit,
            title = "ویرایش دسته‌ها و کانال‌ها",
            subtitle = "پنهان کردن، حذف، انتقال و ترتیب دسته‌ها",
            onClick = onCategories,
        )
        MenuCard(
            icon = Icons.Filled.Tv,
            title = "کانال‌های چندکیفیتی",
            subtitle = QualityPrefs.title(multiMode),
            onClick = {
                multiMode = QualityPrefs.next(multiMode)
                QualityPrefs.setMultiMode(context, multiMode)
            },
        )
        MenuCard(
            icon = Icons.Filled.Delete,
            title = "سطل بازیافت",
            subtitle = "بازیابی کانال‌های حذف‌شده",
            onClick = onTrash,
        )
        MenuCard(
            icon = Icons.Filled.Edit,
            title = "منوی فشار طولانی",
            subtitle = "ترتیب و نمایش گزینه‌های منوی کانال",
            onClick = onLongPressMenu,
        )
    }
}

@Composable
private fun MenuCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .novaFocusSurface(
                interactionSource = interactionSource,
                shape = RoundedCornerShape(16.dp),
                unfocusedContainerColor = CardNormal,
                unfocusedBorderColor = CardBorder,
                onClick = onClick,
            )
            .padding(horizontal = 24.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = Cyan, modifier = Modifier.size(40.dp))
        Spacer(Modifier.width(18.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Spacer(Modifier.height(4.dp))
            Text(subtitle, color = TextSecondary, fontSize = 14.sp, maxLines = 1)
        }
    }
}

// ───────────────────────── Lists ─────────────────────────

@Composable
private fun ListScreen(
    title: String,
    subtitle: String,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 48.dp, vertical = 24.dp),
    ) {
        Text(title, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(subtitle, color = TextSecondary, fontSize = 15.sp, maxLines = 1)
        Spacer(Modifier.height(12.dp))
        content()
        Spacer(Modifier.height(6.dp))
        Text(
            text = "◀ ${PAGE_JUMP} ردیف پایین   •   ▶ ${PAGE_JUMP} ردیف بالا   •   OK انتخاب   •   Back بازگشت",
            color = TextSecondary,
            fontSize = 13.sp,
        )
    }
}

@Composable
private fun ChannelEditor(
    title: String,
    subtitle: String,
    channels: List<Channel>,
    tagFor: (Channel) -> String?,
    actions: List<EditorAction>,
) {
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }

    ListScreen(
        title = title,
        subtitle = "$subtitle  •  ${channels.size} کانال  •  ${selected.size} انتخاب‌شده",
    ) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ActionButton(label = "انتخاب همه", enabled = channels.isNotEmpty()) {
                selected = channels.mapTo(HashSet()) { it.url }
            }
            ActionButton(label = "پاک کردن انتخاب", enabled = selected.isNotEmpty()) {
                selected = emptySet()
            }
            for (action in actions) {
                ActionButton(label = action.label(selected), enabled = selected.isNotEmpty()) {
                    action.run(selected)
                    selected = emptySet()
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        if (channels.isEmpty()) {
            Text("موردی برای نمایش نیست.", color = TextSecondary, fontSize = 18.sp, modifier = Modifier.weight(1f))
        } else {
            PagedColumn(items = channels, modifier = Modifier.weight(1f)) { _, channel, rowModifier ->
                val checked = channel.url in selected
                ListRow(
                    label = channel.name,
                    tag = tagFor(channel),
                    checked = checked,
                    modifier = rowModifier,
                    onClick = {
                        selected = if (checked) selected - channel.url else selected + channel.url
                    },
                )
            }
        }
    }
}

/**
 * لیست با پرش سریع: دکمه چپ ریموت چند ردیف به پایین و دکمه راست چند ردیف به بالا می‌رود.
 * سطر باید [rowModifier] را در ابتدای زنجیره‌ی modifier خودش بگذارد (قبل از novaFocusSurface).
 */
@Composable
private fun <T> PagedColumn(
    items: List<T>,
    modifier: Modifier = Modifier,
    row: @Composable (index: Int, item: T, rowModifier: Modifier) -> Unit,
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var focusedIndex by remember { mutableIntStateOf(0) }
    var pendingFocus by remember { mutableStateOf<Int?>(0) }

    val jump: (Int) -> Unit = { delta ->
        if (items.isNotEmpty()) {
            val target = (focusedIndex + delta).coerceIn(0, items.lastIndex)
            if (target != focusedIndex) {
                pendingFocus = target
                scope.launch { listState.scrollToItem(target) }
            }
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier,
        contentPadding = PaddingValues(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(items) { index, item ->
            val requester = remember { FocusRequester() }
            LaunchedEffect(pendingFocus) {
                if (pendingFocus == index) {
                    runCatching { requester.requestFocus() }
                    pendingFocus = null
                }
            }
            row(
                index,
                item,
                Modifier
                    .focusRequester(requester)
                    .onFocusChanged { if (it.isFocused) focusedIndex = index }
                    .onKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) {
                            false
                        } else when (event.key) {
                            Key.DirectionLeft -> {
                                jump(PAGE_JUMP)
                                true
                            }
                            Key.DirectionRight -> {
                                jump(-PAGE_JUMP)
                                true
                            }
                            else -> false
                        }
                    },
            )
        }
    }
}

@Composable
private fun ListRow(
    label: String,
    modifier: Modifier = Modifier,
    tag: String? = null,
    trailing: String? = null,
    checked: Boolean? = null,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .novaFocusSurface(
                interactionSource = interactionSource,
                shape = RoundedCornerShape(12.dp),
                unfocusedContainerColor = CardNormal,
                unfocusedBorderColor = CardBorder,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (checked != null) {
            Icon(
                imageVector = if (checked) Icons.Filled.CheckBox else Icons.Filled.CheckBoxOutlineBlank,
                contentDescription = null,
                tint = if (checked) Cyan else TextSecondary,
                modifier = Modifier.size(28.dp),
            )
            Spacer(Modifier.width(14.dp))
        }
        Text(
            text = label,
            color = Color.White,
            fontSize = 18.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (tag != null) {
            Spacer(Modifier.width(12.dp))
            Text(
                text = tag,
                color = Color.White,
                fontSize = 12.sp,
                maxLines = 1,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(TagBackground)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
        if (trailing != null) {
            Spacer(Modifier.width(12.dp))
            Text(text = trailing, color = TextSecondary, fontSize = 15.sp, maxLines = 1)
        }
    }
}

@Composable
private fun ActionButton(
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .novaFocusSurface(
                interactionSource = interactionSource,
                shape = RoundedCornerShape(12.dp),
                enabled = enabled,
                unfocusedContainerColor = CardNormal,
                unfocusedBorderColor = CardBorder,
                onClick = { if (enabled) onClick() },
            )
            .padding(horizontal = 18.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun CenterMessage(
    text: String,
    buttonLabel: String? = null,
    onButton: () -> Unit = {},
) {
    val requester = remember { FocusRequester() }
    LaunchedEffect(buttonLabel) {
        if (buttonLabel != null) runCatching { requester.requestFocus() }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(text, color = Color.White, fontSize = 20.sp, textAlign = TextAlign.Center)
        if (buttonLabel != null) {
            Spacer(Modifier.height(20.dp))
            Box(modifier = Modifier.focusRequester(requester)) {
                ActionButton(label = buttonLabel, onClick = onButton)
            }
        }
    }
}

@Composable
private fun UndoBar(
    state: UndoState,
    modifier: Modifier = Modifier,
    onUndo: () -> Unit,
) {
    Row(
        modifier = modifier
            .padding(bottom = 20.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(nova(0xFF123550))
            .border(1.dp, CardBorder, RoundedCornerShape(16.dp))
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(state.message, color = Color.White, fontSize = 16.sp, maxLines = 1)
        Spacer(Modifier.width(16.dp))
        ActionButton(label = "بازگردانی", onClick = onUndo)
    }
}

@Composable
private fun ChoiceDialog(
    title: String,
    options: List<DialogOption>,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .width(560.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(nova(0xFF0A1625))
                .border(1.dp, CardBorder, RoundedCornerShape(20.dp))
                .padding(20.dp),
        ) {
            Text(title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Spacer(Modifier.height(12.dp))
            if (options.isEmpty()) {
                Text("گزینه‌ای وجود ندارد.", color = TextSecondary, fontSize = 16.sp)
            } else {
                PagedColumn(items = options, modifier = Modifier.heightIn(max = 380.dp)) { _, option, rowModifier ->
                    ListRow(
                        label = option.label,
                        modifier = rowModifier,
                        onClick = {
                            option.onSelect()
                            onDismiss()
                        },
                    )
                }
            }
        }
    }
}
