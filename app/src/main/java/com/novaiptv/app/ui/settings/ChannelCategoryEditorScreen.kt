package com.novaiptv.app.ui.settings

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novaiptv.app.R
import com.novaiptv.app.data.Channel
import com.novaiptv.app.data.ChannelEditsStore
import com.novaiptv.app.data.ChannelRepository
import com.novaiptv.app.data.PlaylistEdits
import com.novaiptv.app.data.playlist.PlaylistRepository
import com.novaiptv.app.data.user.UserDataRepository
import com.novaiptv.app.ui.channels.ChannelMoveDialog
import com.novaiptv.app.ui.channels.NewCategoryDialog
import com.novaiptv.app.ui.components.NovaChoiceDialog
import com.novaiptv.app.ui.components.engineLabel
import com.novaiptv.app.ui.components.engineOptions
import com.novaiptv.app.ui.components.engineShortLabel
import com.novaiptv.app.ui.components.novaFocusSurface
import com.novaiptv.app.ui.components.parseBackend
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class BulkEditMode { CHANNELS, CATEGORIES }

private sealed interface BulkLoadState {
    data object Loading : BulkLoadState
    data class Ready(val channels: List<Channel>) : BulkLoadState
    data class Failed(val message: String) : BulkLoadState
}

/**
 * سربرگ جدید تنظیمات برای ویرایش گروهی کانال‌ها و دسته‌ها با چک‌باکس جلوی هر مورد
 * و نوار عملیات بالای لیست: انتخاب همه، عدم انتخاب همه، جابجایی، موارد دلخواه،
 * انتقال به دسته دیگر و انتخاب موتور پخش.
 */
@Composable
fun ChannelCategoryEditorScreen(
    playlistRepository: PlaylistRepository,
    channelRepository: ChannelRepository,
    userDataRepository: UserDataRepository,
    onOpenPlaylists: () -> Unit
) {
    val context = LocalContext.current
    val store = remember { ChannelEditsStore.of(context) }
    val scope = rememberCoroutineScope()

    val playlists by playlistRepository.playlists.collectAsState()
    val activeId by playlistRepository.activeId.collectAsState()
    val favorites by userDataRepository.favorites.collectAsState()
    val playlist = playlists.firstOrNull { it.id == activeId } ?: playlists.firstOrNull()
    val playlistId = playlist?.id

    val editsVersion by store.changes.collectAsState()
    val edits = remember(editsVersion, playlistId) {
        if (playlistId != null) store.editsFor(playlistId) else PlaylistEdits()
    }

    var mode by remember { mutableStateOf(BulkEditMode.CHANNELS) }
    var selectedCategoryFilter by remember { mutableStateOf<String?>(null) }
    var selectedUrls by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedGroups by remember { mutableStateOf<Set<String>>(emptySet()) }
    var reloadTick by remember { mutableIntStateOf(0) }
    var loadState by remember { mutableStateOf<BulkLoadState>(BulkLoadState.Loading) }
    var undo by remember { mutableStateOf<UndoState?>(null) }

    var showMoveDialog by remember { mutableStateOf(false) }
    var showPreciseMoveDialog by remember { mutableStateOf(false) }
    var showCategoryTargetDialog by remember { mutableStateOf(false) }
    var showNewCategoryDialog by remember { mutableStateOf(false) }
    var showEngineDialog by remember { mutableStateOf(false) }

    LaunchedEffect(playlistId, reloadTick) {
        val target = playlist
        if (target == null) {
            loadState = BulkLoadState.Failed("")
            return@LaunchedEffect
        }
        loadState = BulkLoadState.Loading
        loadState = when (val result = channelRepository.fetchChannels(target, applyEdits = false)) {
            is ChannelRepository.Result.Success -> BulkLoadState.Ready(result.channels)
            is ChannelRepository.Result.Error -> BulkLoadState.Failed(result.message)
        }
    }

    LaunchedEffect(undo) {
        if (undo != null) {
            delay(8_000L)
            undo = null
        }
    }

    val rawChannels = (loadState as? BulkLoadState.Ready)?.channels ?: emptyList()

    // اعمال ویرایش‌های فعلی بدون حذف کانال‌های پنهان (فقط حذف‌شده‌ها بیرون می‌روند)
    val effectiveChannels = remember(rawChannels, edits) {
        val visible = rawChannels
            .filter { it.url !in edits.deletedUrls }
            .map { ch ->
                ch.copy(
                    group = edits.effectiveGroup(ch),
                    name = edits.renamed[ch.url] ?: ch.name
                )
            }
        val groupRank = HashMap<String, Int>()
        edits.groupOrder.forEachIndexed { i, g -> groupRank[g] = i }
        val sortedByGroup = if (groupRank.isEmpty()) visible else {
            visible.sortedBy { groupRank[it.group] ?: Int.MAX_VALUE }
        }
        if (edits.channelOrder.isEmpty()) {
            sortedByGroup
        } else {
            val reordered = ArrayList(sortedByGroup)
            for ((group, urls) in edits.channelOrder) {
                val rank = HashMap<String, Int>()
                urls.forEachIndexed { i, u -> rank[u] = i }
                val slots = sortedByGroup.indices.filter {
                    sortedByGroup[it].group == group && sortedByGroup[it].url in rank
                }
                val sortedSlots = slots.map { sortedByGroup[it] }.sortedBy { rank[it.url] }
                slots.forEachIndexed { i, slot -> reordered[slot] = sortedSlots[i] }
            }
            reordered
        }
    }

    val categories = remember(effectiveChannels, edits) {
        val counts = LinkedHashMap<String, Int>()
        for (ch in effectiveChannels) {
            if (ch.group.isBlank()) continue
            counts[ch.group] = (counts[ch.group] ?: 0) + 1
        }
        val rank = HashMap<String, Int>()
        edits.groupOrder.forEachIndexed { i, g -> rank[g] = i }
        counts.entries
            .sortedBy { rank[it.key] ?: Int.MAX_VALUE }
            .map { it.key to it.value }
    }

    val categoryNames = remember(categories) { categories.map { it.first } }
    val shownChannels = remember(effectiveChannels, selectedCategoryFilter) {
        val filter = selectedCategoryFilter
        if (filter == null) effectiveChannels else effectiveChannels.filter { it.group == filter }
    }
    val rawByUrl = remember(rawChannels) { rawChannels.associateBy { it.url } }
    val favoriteUrls = remember(favorites, playlistId) {
        if (playlistId == null) emptySet()
        else favorites.filter { it.playlistId == playlistId }.mapTo(HashSet()) { it.url }
    }

    val activeSelectionCount = if (mode == BulkEditMode.CHANNELS) selectedUrls.size else selectedGroups.size
    val totalCount = if (mode == BulkEditMode.CHANNELS) shownChannels.size else categories.size

    fun mutate(message: String, transform: (PlaylistEdits) -> PlaylistEdits) {
        val pid = playlistId ?: return
        val previous = store.update(pid, transform)
        undo = UndoState(message, previous, pid)
    }

    fun moveToCategory(targetGroup: String) {
        val cleanTarget = targetGroup.trim()
        if (cleanTarget.isEmpty()) return
        if (mode == BulkEditMode.CHANNELS) {
            val urls = selectedUrls
            if (urls.isEmpty()) return
            mutate(context.getString(R.string.bulk_edit_moved_channels, urls.size, cleanTarget)) { current ->
                val map = current.movedTo.toMutableMap()
                for (url in urls) {
                    if (rawByUrl[url]?.group == cleanTarget) map.remove(url) else map[url] = cleanTarget
                }
                current.copy(movedTo = map)
            }
            selectedUrls = emptySet()
        } else {
            val groupsToMove = selectedGroups - cleanTarget
            if (groupsToMove.isEmpty()) return
            val urls = effectiveChannels.filter { it.group in groupsToMove }.map { it.url }.toSet()
            mutate(context.getString(R.string.bulk_edit_moved_channels, urls.size, cleanTarget)) { current ->
                val map = current.movedTo.toMutableMap()
                for (url in urls) {
                    if (rawByUrl[url]?.group == cleanTarget) map.remove(url) else map[url] = cleanTarget
                }
                current.copy(movedTo = map)
            }
            selectedGroups = emptySet()
        }
    }

    fun applyReorder(direction: BulkMoveDirection) {
        if (mode == BulkEditMode.CATEGORIES) {
            val updated = reorderSelectedItems(categoryNames, selectedGroups, direction)
            if (updated != categoryNames) {
                mutate(context.getString(R.string.bulk_edit_order_updated)) {
                    it.copy(groupOrder = updated)
                }
            }
        } else {
            val byGroup = shownChannels.filter { it.url in selectedUrls }.groupBy { it.group }
            if (byGroup.isEmpty()) return
            mutate(context.getString(R.string.bulk_edit_order_updated)) { current ->
                val orderMap = current.channelOrder.toMutableMap()
                for ((group, pickedInGroup) in byGroup) {
                    val allGroupUrls = effectiveChannels.filter { it.group == group }.map { it.url }
                    val pickedUrls = pickedInGroup.mapTo(HashSet()) { it.url }
                    orderMap[group] = reorderSelectedItems(allGroupUrls, pickedUrls, direction)
                }
                current.copy(channelOrder = orderMap)
            }
        }
    }

    fun addSelectedToFavorites() {
        val pid = playlistId ?: return
        val targets = if (mode == BulkEditMode.CHANNELS) {
            shownChannels.filter { it.url in selectedUrls }
        } else {
            effectiveChannels.filter { it.group in selectedGroups }
        }
        if (targets.isEmpty()) return
        scope.launch {
            val added = userDataRepository.addFavorites(pid, targets)
            Toast.makeText(
                context,
                context.getString(R.string.bulk_edit_favorites_added, added),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun showNeedSelectionToast() {
        Toast.makeText(
            context,
            context.getString(R.string.bulk_edit_select_first),
            Toast.LENGTH_SHORT
        ).show()
    }

    // ───────────────────────── دیالوگ‌ها ─────────────────────────

    if (showMoveDialog) {
        val canPrecise = (mode == BulkEditMode.CATEGORIES && selectedGroups.size == 1) ||
            (mode == BulkEditMode.CHANNELS && selectedUrls.size == 1)
        BulkMoveOptionsDialog(
            selectedCount = activeSelectionCount,
            onMove = { dir ->
                showMoveDialog = false
                applyReorder(dir)
            },
            onOpenPreciseMove = if (canPrecise) {
                {
                    showMoveDialog = false
                    showPreciseMoveDialog = true
                }
            } else null,
            onDismiss = { showMoveDialog = false }
        )
    }

    if (showPreciseMoveDialog) {
        if (mode == BulkEditMode.CATEGORIES) {
            val targetName = selectedGroups.firstOrNull()
            val items = categoryNames.map { Channel(name = it, url = it, group = "") }
            val currentItem = items.firstOrNull { it.url == targetName }
            if (currentItem != null) {
                ChannelMoveDialog(
                    channel = currentItem,
                    channels = items,
                    onDone = { reordered ->
                        val names = reordered.map { it.url }
                        if (names != categoryNames) {
                            mutate(context.getString(R.string.bulk_edit_order_updated)) {
                                it.copy(groupOrder = names)
                            }
                        }
                        showPreciseMoveDialog = false
                    }
                )
            } else {
                showPreciseMoveDialog = false
            }
        } else {
            val targetUrl = selectedUrls.firstOrNull()
            val currentChannel = shownChannels.firstOrNull { it.url == targetUrl }
            if (currentChannel != null) {
                val sameGroup = effectiveChannels.filter { it.group == currentChannel.group }
                ChannelMoveDialog(
                    channel = currentChannel,
                    channels = sameGroup,
                    onDone = { reordered ->
                        val urls = reordered.map { it.url }
                        mutate(context.getString(R.string.bulk_edit_order_updated)) { current ->
                            val map = current.channelOrder.toMutableMap()
                            map[currentChannel.group] = urls
                            current.copy(channelOrder = map)
                        }
                        showPreciseMoveDialog = false
                    }
                )
            } else {
                showPreciseMoveDialog = false
            }
        }
    }

    if (showCategoryTargetDialog) {
        val excluded = if (mode == BulkEditMode.CATEGORIES) selectedGroups else emptySet()
        BulkCategoryTargetDialog(
            title = stringResource(R.string.bulk_edit_move_to_category_title, activeSelectionCount),
            categories = categoryNames.filterNot { it in excluded },
            onNewCategory = {
                showCategoryTargetDialog = false
                showNewCategoryDialog = true
            },
            onSelectCategory = { target ->
                showCategoryTargetDialog = false
                moveToCategory(target)
            },
            onDismiss = { showCategoryTargetDialog = false }
        )
    }

    if (showNewCategoryDialog) {
        NewCategoryDialog(
            onCreate = { group ->
                showNewCategoryDialog = false
                moveToCategory(group)
            },
            onDismiss = { showNewCategoryDialog = false }
        )
    }

    if (showEngineDialog) {
        val currentEngine = if (mode == BulkEditMode.CHANNELS && selectedUrls.size == 1) {
            parseBackend(edits.engineByUrl[selectedUrls.first()])
        } else if (mode == BulkEditMode.CATEGORIES && selectedGroups.size == 1) {
            parseBackend(edits.engineByGroup[selectedGroups.first()])
        } else null
        NovaChoiceDialog(
            title = stringResource(R.string.bulk_edit_engine_dialog_title, activeSelectionCount),
            options = engineOptions(currentEngine) { picked ->
                val engineName = if (picked == null) {
                    context.getString(R.string.bulk_edit_engine_default)
                } else {
                    engineLabel(picked)
                }
                if (mode == BulkEditMode.CHANNELS) {
                    val urls = selectedUrls
                    mutate(context.getString(R.string.bulk_edit_engine_updated, urls.size, engineName)) { current ->
                        val map = current.engineByUrl.toMutableMap()
                        for (url in urls) {
                            if (picked == null) map.remove(url) else map[url] = picked.name
                        }
                        current.copy(engineByUrl = map)
                    }
                    selectedUrls = emptySet()
                } else {
                    val groups = selectedGroups
                    mutate(context.getString(R.string.bulk_edit_engine_updated, groups.size, engineName)) { current ->
                        val map = current.engineByGroup.toMutableMap()
                        for (group in groups) {
                            if (picked == null) map.remove(group) else map[group] = picked.name
                        }
                        current.copy(engineByGroup = map)
                    }
                    selectedGroups = emptySet()
                }
            },
            onDismiss = { showEngineDialog = false }
        )
    }

    // ───────────────────────── رابط اصلی ─────────────────────────

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(ManageBgTop, ManageBgBottom)))
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 36.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // هدر صفحه
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(ManageCyan.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Tune,
                        contentDescription = stringResource(R.string.bulk_edit_title),
                        tint = ManageCyan,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.bulk_edit_title),
                        color = Color.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(
                            R.string.bulk_edit_subtitle,
                            playlist?.name ?: "—",
                            totalCount,
                            activeSelectionCount
                        ),
                        color = ManageTextSecondary,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // انتخاب حالت: کانال‌ها / دسته‌ها
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = mode == BulkEditMode.CHANNELS,
                    onClick = { mode = BulkEditMode.CHANNELS },
                    label = { Text(stringResource(R.string.bulk_edit_tab_channels)) },
                    leadingIcon = { Icon(Icons.Filled.Tv, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ManageCyan,
                        selectedLabelColor = ManageBgTop,
                        selectedLeadingIconColor = ManageBgTop,
                        labelColor = Color.White
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("bulk_tab_channels")
                )
                FilterChip(
                    selected = mode == BulkEditMode.CATEGORIES,
                    onClick = { mode = BulkEditMode.CATEGORIES },
                    label = { Text(stringResource(R.string.bulk_edit_tab_categories)) },
                    leadingIcon = { Icon(Icons.Filled.Folder, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ManageCyan,
                        selectedLabelColor = ManageBgTop,
                        selectedLeadingIconColor = ManageBgTop,
                        labelColor = Color.White
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("bulk_tab_categories")
                )
            }

            // وضعیت بارگذاری یا خطا
            when (val state = loadState) {
                BulkLoadState.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = ManageCyan)
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = stringResource(R.string.channels_loading),
                                color = ManageTextSecondary,
                                fontSize = 15.sp
                            )
                        }
                    }
                }
                is BulkLoadState.Failed -> {
                    if (playlist == null) {
                        CenterMessage(
                            text = stringResource(R.string.channels_empty_no_playlist),
                            buttonLabel = stringResource(R.string.nav_list),
                            onButton = onOpenPlaylists
                        )
                    } else {
                        CenterMessage(
                            text = state.message.ifBlank { stringResource(R.string.channels_empty_list) },
                            buttonLabel = stringResource(R.string.action_retry),
                            onButton = { reloadTick++ }
                        )
                    }
                }
                is BulkLoadState.Ready -> {
                    // نوار ۶ گزینه درخواستی اول لیست (به ترتیب دقیق درخواست کاربر)
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = ManageBgTop.copy(alpha = 0.6f),
                        border = BorderStroke(1.dp, ManageCardBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BulkToolbarButton(
                                label = stringResource(R.string.bulk_edit_select_all),
                                icon = Icons.Filled.SelectAll,
                                enabled = totalCount > 0,
                                testTag = "bulk_action_select_all",
                                onClick = {
                                    if (mode == BulkEditMode.CHANNELS) {
                                        selectedUrls = shownChannels.mapTo(HashSet()) { it.url }
                                    } else {
                                        selectedGroups = categoryNames.toSet()
                                    }
                                }
                            )
                            BulkToolbarButton(
                                label = stringResource(R.string.bulk_edit_deselect_all),
                                icon = Icons.Filled.CheckBoxOutlineBlank,
                                enabled = activeSelectionCount > 0,
                                testTag = "bulk_action_deselect_all",
                                onClick = {
                                    if (mode == BulkEditMode.CHANNELS) {
                                        selectedUrls = emptySet()
                                    } else {
                                        selectedGroups = emptySet()
                                    }
                                }
                            )
                            BulkToolbarButton(
                                label = stringResource(R.string.bulk_edit_move),
                                icon = Icons.Filled.SwapVert,
                                enabled = true,
                                highlighted = activeSelectionCount > 0,
                                testTag = "bulk_action_move",
                                onClick = {
                                    if (activeSelectionCount == 0) showNeedSelectionToast()
                                    else showMoveDialog = true
                                }
                            )
                            BulkToolbarButton(
                                label = stringResource(R.string.bulk_edit_favorites),
                                icon = Icons.Filled.Favorite,
                                enabled = true,
                                highlighted = activeSelectionCount > 0,
                                testTag = "bulk_action_favorites",
                                onClick = {
                                    if (activeSelectionCount == 0) showNeedSelectionToast()
                                    else addSelectedToFavorites()
                                }
                            )
                            BulkToolbarButton(
                                label = stringResource(R.string.bulk_edit_move_to_category),
                                icon = Icons.Filled.DriveFileMove,
                                enabled = true,
                                highlighted = activeSelectionCount > 0,
                                testTag = "bulk_action_move_category",
                                onClick = {
                                    if (activeSelectionCount == 0) showNeedSelectionToast()
                                    else showCategoryTargetDialog = true
                                }
                            )
                            BulkToolbarButton(
                                label = stringResource(R.string.bulk_edit_choose_engine),
                                icon = Icons.Filled.PlayCircle,
                                enabled = true,
                                highlighted = activeSelectionCount > 0,
                                testTag = "bulk_action_engine",
                                onClick = {
                                    if (activeSelectionCount == 0) showNeedSelectionToast()
                                    else showEngineDialog = true
                                }
                            )
                        }
                    }

                    // فیلتر سریع دسته هنگام ویرایش کانال‌ها
                    if (mode == BulkEditMode.CHANNELS && categoryNames.isNotEmpty()) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = selectedCategoryFilter == null,
                                onClick = { selectedCategoryFilter = null },
                                label = { Text(stringResource(R.string.bulk_edit_filter_all)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ManageCyan.copy(alpha = 0.25f),
                                    selectedLabelColor = ManageCyan,
                                    labelColor = ManageTextSecondary
                                ),
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                            categoryNames.forEach { cat ->
                                FilterChip(
                                    selected = selectedCategoryFilter == cat,
                                    onClick = { selectedCategoryFilter = cat },
                                    label = { Text(cat, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ManageCyan.copy(alpha = 0.25f),
                                        selectedLabelColor = ManageCyan,
                                        labelColor = ManageTextSecondary
                                    ),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                    }

                    // لیست اصلی با آیکون تیک جلوی اسم هر کانال/دسته
                    if (mode == BulkEditMode.CHANNELS) {
                        if (shownChannels.isEmpty()) {
                            CenterMessage(text = stringResource(R.string.channels_empty_list))
                        } else {
                            LazyColumn(
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(bottom = 72.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                itemsIndexed(
                                    items = shownChannels,
                                    key = { index, it -> "${it.group}_${it.url}_$index" }
                                ) { _, channel ->
                                    val checked = channel.url in selectedUrls
                                    val engine = parseBackend(edits.engineByUrl[channel.url])
                                    val badges = buildList {
                                        if (channel.url in favoriteUrls) add("★")
                                        if (channel.url in edits.hiddenUrls) add(stringResource(R.string.bulk_edit_tag_hidden))
                                        engine?.let { add(engineShortLabel(it)) }
                                    }
                                    BulkSelectableRow(
                                        title = channel.name,
                                        subtitle = channel.group,
                                        badge = badges.joinToString(" • ").ifEmpty { null },
                                        checked = checked,
                                        testTag = "bulk_channel_row_${channel.name}",
                                        onToggle = {
                                            selectedUrls = if (checked) {
                                                selectedUrls - channel.url
                                            } else {
                                                selectedUrls + channel.url
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    } else {
                        if (categories.isEmpty()) {
                            CenterMessage(text = stringResource(R.string.channels_empty_list))
                        } else {
                            LazyColumn(
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(bottom = 72.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(
                                    items = categories,
                                    key = { it.first }
                                ) { (catName, count) ->
                                    val checked = catName in selectedGroups
                                    val engine = parseBackend(edits.engineByGroup[catName])
                                    val badges = buildList {
                                        if (catName in edits.hiddenGroups) add(stringResource(R.string.bulk_edit_tag_hidden))
                                        engine?.let { add(engineShortLabel(it)) }
                                    }
                                    BulkSelectableRow(
                                        title = catName,
                                        subtitle = stringResource(R.string.channels_count, count.toString()),
                                        badge = badges.joinToString(" • ").ifEmpty { null },
                                        checked = checked,
                                        testTag = "bulk_category_row_$catName",
                                        onToggle = {
                                            selectedGroups = if (checked) {
                                                selectedGroups - catName
                                            } else {
                                                selectedGroups + catName
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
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
                }
            )
        }
    }
}

@Composable
private fun BulkToolbarButton(
    label: String,
    icon: ImageVector,
    enabled: Boolean,
    testTag: String,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(10.dp)
    Surface(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .novaFocusSurface(
                interactionSource = interaction,
                shape = shape,
                enabled = enabled,
                unfocusedContainerColor = if (highlighted) ManageCyan.copy(alpha = 0.22f) else ManageCardNormal,
                unfocusedBorderColor = if (highlighted) ManageCyan.copy(alpha = 0.65f) else ManageCardBorder,
                onClick = onClick
            )
            .testTag(testTag),
        shape = shape,
        color = Color.Transparent
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (highlighted) ManageCyan else Color.White,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun BulkSelectableRow(
    title: String,
    subtitle: String,
    badge: String?,
    checked: Boolean,
    testTag: String,
    onToggle: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(12.dp)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .novaFocusSurface(
                interactionSource = interaction,
                shape = shape,
                unfocusedContainerColor = if (checked) ManageCyan.copy(alpha = 0.14f) else ManageCardNormal,
                unfocusedBorderColor = if (checked) ManageCyan.copy(alpha = 0.7f) else ManageCardBorder,
                onClick = onToggle
            )
            .testTag(testTag),
        shape = shape,
        color = Color.Transparent
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // آیکون تیک جلوی نام کانال / دسته
            Icon(
                imageVector = if (checked) Icons.Filled.CheckBox else Icons.Filled.CheckBoxOutlineBlank,
                contentDescription = stringResource(
                    if (checked) R.string.bulk_edit_checked else R.string.bulk_edit_unchecked
                ),
                tint = if (checked) ManageCyan else ManageTextSecondary,
                modifier = Modifier.size(26.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        color = ManageTextSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (badge != null) {
                Spacer(Modifier.width(10.dp))
                Text(
                    text = badge,
                    color = ManageCyan,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .background(ManageTagBackground, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}
