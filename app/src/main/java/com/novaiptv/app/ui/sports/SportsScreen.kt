package com.novaiptv.app.ui.sports

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.novaiptv.app.R
import com.novaiptv.app.data.Channel
import com.novaiptv.app.data.ChannelEditsStore
import com.novaiptv.app.data.ChannelMerger
import com.novaiptv.app.data.ChannelRepository
import com.novaiptv.app.data.PlaylistEdits
import com.novaiptv.app.data.SelectionPriority
import com.novaiptv.app.data.SportsFilter
import com.novaiptv.app.data.SportsProvidersPrefs
import com.novaiptv.app.data.epg.EpgRepository
import com.novaiptv.app.data.epg.EpgState
import com.novaiptv.app.data.playlist.Playlist
import com.novaiptv.app.data.sports.SportsDataRepository
import com.novaiptv.app.data.sports.SportsMatch
import com.novaiptv.app.data.user.UserDataRepository
import com.novaiptv.app.localization.LocaleFormatter
import com.novaiptv.app.player.PlayerBackend
import com.novaiptv.app.player.PlayerPrefs
import com.novaiptv.app.player.QualityPrefs
import com.novaiptv.app.ui.components.engineLabel
import com.novaiptv.app.ui.components.parseBackend
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class SportsUndoSnapshot(
    val message: String,
    val previousEdits: PlaylistEdits,
    val previousSports: SportsManageState
)

/**
 * صفحهٔ اختصاصی Sports در Nova IPTV با هویت بصری Dark Premium Sports
 * و سیستم مدیریت حرفه‌ای دسته‌ها و کانال‌ها (فقط در حالت مدیریت Manage).
 */
@Composable
fun SportsScreen(
    playlist: Playlist,
    channelRepository: ChannelRepository,
    epgRepository: EpgRepository,
    onBackClick: () -> Unit,
    onChannelClick: (List<Channel>, Int) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val epgState by epgRepository.state.collectAsState()
    val userDataRepository = remember(context) { UserDataRepository(context) }
    val savedFavorites by userDataRepository.favorites.collectAsState()
    val savedHistory by userDataRepository.history.collectAsState()

    val editsStore = remember(context) { ChannelEditsStore.of(context) }
    val sportsStore = remember(context) { SportsManageStore.of(context) }
    val editsVersion by editsStore.changes.collectAsState()
    val sportsVersion by sportsStore.changes.collectAsState()
    val edits = remember(editsVersion, playlist.id) { editsStore.editsFor(playlist.id) }
    val sportsState = remember(sportsVersion, playlist.id) { sportsStore.stateFor(playlist.id) }

    var sectionName by rememberSaveable { mutableStateOf(SportsNavSection.OVERVIEW.name) }
    val activeSection = remember(sectionName) {
        SportsNavSection.entries.firstOrNull { it.name == sectionName } ?: SportsNavSection.OVERVIEW
    }
    var selectedCategoryName by rememberSaveable { mutableStateOf(SportsCategory.ALL.name) }
    val selectedCategory = remember(selectedCategoryName) {
        SportsCategory.entries.firstOrNull { it.name == selectedCategoryName } ?: SportsCategory.ALL
    }

    // حالت مدیریت و انتخاب‌های مرتب‌شده (اولویت دقیق بر اساس ترتیب تیک‌زدن)
    var manageMode by rememberSaveable { mutableStateOf(false) }
    var selectedUrls by remember { mutableStateOf<List<String>>(emptyList()) }
    var selectedCategoryIds by remember { mutableStateOf<List<String>>(emptyList()) }
    var undoSnapshot by remember { mutableStateOf<SportsUndoSnapshot?>(null) }

    // دیالوگ‌های مدیریت
    var showMoveDialog by remember { mutableStateOf(false) }
    var showReorderDialog by remember { mutableStateOf(false) }
    var showEngineDialog by remember { mutableStateOf(false) }
    var showDefaultEngineDialog by remember { mutableStateOf(false) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    var pendingCategoryEngine by remember { mutableStateOf<Pair<List<SportsCategory>, PlayerBackend?>?>(null) }

    var reload by remember { mutableIntStateOf(0) }
    // لیست خام کانال‌های ورزشی برای جلوگیری از بارگذاری مجدد کل پلی‌لیست هنگام عملیات مدیریتی
    var rawSportsChannels by remember { mutableStateOf<List<Channel>?>(null) }
    var channelError by remember { mutableStateOf<String?>(null) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val sportsDataRepository = remember(context) { SportsDataRepository(context) }
    var onlineMatches by remember { mutableStateOf<List<SportsMatch>>(emptyList()) }
    var onlineLoading by remember { mutableStateOf(false) }
    var onlineError by remember { mutableStateOf<String?>(null) }
    val backFocus = remember { FocusRequester() }

    LaunchedEffect(playlist.id, reload) {
        userDataRepository.load()
        channelError = null
        val force = reload > 0
        when (val r = channelRepository.fetchChannels(playlist, forceRefresh = force, applyEdits = false)) {
            is ChannelRepository.Result.Error -> channelError = r.message
            is ChannelRepository.Result.Success -> {
                val merge = QualityPrefs.mergeEnabled(context)
                rawSportsChannels = withContext(Dispatchers.Default) {
                    val sports = r.channels.filter { SportsFilter.isSports(it) }
                    if (merge) ChannelMerger.merge(sports) else sports
                }
                epgRepository.load(playlist, r.channels, force)
            }
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            now = System.currentTimeMillis()
        }
    }

    LaunchedEffect(undoSnapshot) {
        if (undoSnapshot != null) {
            delay(7_000)
            undoSnapshot = null
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(activeSection, reload, lifecycleOwner) {
        if (activeSection != SportsNavSection.ONLINE && activeSection != SportsNavSection.OVERVIEW) {
            return@LaunchedEffect
        }
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var force = reload > 0
            while (true) {
                onlineLoading = onlineMatches.isEmpty()
                val collected = ArrayList<SportsMatch>()
                var firstError: String? = null
                for (sport in SportsProvidersPrefs.selectedSports(context)) {
                    val result = sportsDataRepository.matches(sport, forceRefresh = force)
                    result.onSuccess { collected.addAll(it) }
                        .onFailure { if (firstError == null) firstError = it.message }
                }
                if (collected.isNotEmpty() || firstError == null) onlineMatches = collected
                onlineError = if (onlineMatches.isEmpty()) firstError else null
                onlineLoading = false
                force = true
                delay(SportsProvidersPrefs.refreshSeconds(context) * 1_000L)
            }
        }
    }

    LaunchedEffect(Unit) {
        runCatching { backFocus.requestFocus() }
    }

    // اعمال فوری ویرایش‌ها در حافظه (در حالت مدیریت موارد مخفی هم دیده می‌شوند تا قابل نمایش دوباره باشند)
    val allChannels = remember(rawSportsChannels, edits, manageMode) {
        val base = rawSportsChannels ?: return@remember emptyList()
        base.asSequence()
            .filter { it.url !in edits.deletedUrls }
            .filter { manageMode || it.url !in edits.hiddenUrls }
            .map { ch ->
                ch.copy(
                    group = edits.effectiveGroup(ch),
                    name = edits.renamed[ch.url] ?: ch.name
                )
            }
            .toList()
    }

    val categorySummaries = remember(allChannels, sportsState, manageMode) {
        SportsCategoryClassifier.summarize(
            channels = allChannels,
            state = sportsState,
            includeHidden = manageMode
        )
    }
    val favoriteChannels = remember(savedFavorites, allChannels, playlist.id) {
        SportsCategoryClassifier.filterMatchingSaved(savedFavorites, allChannels, playlist.id)
    }
    val recentChannels = remember(savedHistory, allChannels, playlist.id) {
        SportsCategoryClassifier.filterMatchingSaved(savedHistory, allChannels, playlist.id)
    }
    val favoriteUrls = remember(favoriteChannels) {
        favoriteChannels.mapTo(HashSet()) { it.url }
    }
    val filteredChannels = remember(allChannels, selectedCategory, sportsState) {
        SportsCategoryClassifier.channelsForCategory(allChannels, selectedCategory, sportsState)
    }
    val epgData = (epgState as? EpgState.Ready)?.data

    // کانال‌های مؤثر تحت پوشش انتخاب فعلی (بسط دسته + حذف تکرار + اولویت کانال داخل دسته)
    val focusedCategoryForOps = if (activeSection == SportsNavSection.CHANNELS && selectedCategory != SportsCategory.ALL) {
        selectedCategory
    } else null

    val effectiveTargets = remember(selectedUrls, selectedCategoryIds, allChannels, sportsState, focusedCategoryForOps) {
        SportsManageLogic.resolveTargetChannels(
            selectedOrderedUrls = selectedUrls,
            selectedOrderedCategoryIds = selectedCategoryIds,
            allSportsChannels = allChannels,
            state = sportsState,
            focusedCategory = focusedCategoryForOps
        )
    }
    val totalSelectedCount = selectedUrls.size + selectedCategoryIds.size

    fun visibleSelectableUrls(): List<String> = when (activeSection) {
        SportsNavSection.FAVORITES -> favoriteChannels.map { it.url }
        SportsNavSection.RECENT -> recentChannels.map { it.url }
        SportsNavSection.CHANNELS -> filteredChannels.map { it.url }
        SportsNavSection.OVERVIEW -> allChannels.take(12).map { it.url }
        else -> emptyList()
    }

    fun applyTransaction(
        message: String,
        editsTransform: (PlaylistEdits) -> PlaylistEdits = { it },
        sportsTransform: (SportsManageState) -> SportsManageState = { it }
    ) {
        val prevEdits = editsStore.editsFor(playlist.id)
        val prevSports = sportsStore.stateFor(playlist.id)
        val nextEdits = editsTransform(prevEdits)
        val nextSports = sportsTransform(prevSports)
        if (nextEdits != prevEdits) editsStore.save(playlist.id, nextEdits)
        if (nextSports != prevSports) sportsStore.save(playlist.id, nextSports)
        undoSnapshot = SportsUndoSnapshot(message, prevEdits, prevSports)
    }

    fun toggleChannelSelect(channel: Channel) {
        selectedUrls = SelectionPriority.toggleOrdered(selectedUrls, channel.url)
    }

    fun toggleCategorySelect(category: SportsCategory) {
        selectedCategoryIds = SelectionPriority.toggleOrdered(selectedCategoryIds, category.id)
    }

    fun clearSelections() {
        selectedUrls = emptyList()
        selectedCategoryIds = emptyList()
    }

    fun applyReorder(direction: SportsReorderDirection) {
        if (focusedCategoryForOps == null && selectedCategoryIds.isNotEmpty() && selectedUrls.isEmpty()) {
            val currentCatIds = categorySummaries.map { it.category.id }
            applyTransaction(
                message = context.getString(R.string.sports_mgr_order_updated),
                sportsTransform = { current ->
                    SportsManageLogic.reorderCategories(
                        state = current,
                        currentCategoryIds = currentCatIds,
                        selectedOrderedCategoryIds = selectedCategoryIds,
                        direction = direction
                    )
                }
            )
            return
        }
        val targetCat = focusedCategoryForOps ?: SportsCategory.ALL
        val orderedTargetUrls = effectiveTargets.map { it.url }
        if (orderedTargetUrls.isEmpty()) return
        applyTransaction(
            message = context.getString(R.string.sports_mgr_order_updated),
            sportsTransform = { current ->
                SportsManageLogic.reorderChannelsInCategory(
                    state = current,
                    allSportsChannels = allChannels,
                    category = targetCat,
                    selectedOrderedUrls = orderedTargetUrls,
                    direction = direction
                )
            }
        )
    }

    fun applyCategoryEngine(
        cats: List<SportsCategory>,
        picked: PlayerBackend?,
        overwriteChannelOverrides: Boolean
    ) {
        val catIds = cats.map { it.id }.toHashSet()
        val affectedUrls = allChannels
            .filter { SportsCategoryClassifier.classify(it, sportsState).id in catIds }
            .map { it.url }
            .distinct()
        applyTransaction(
            message = context.getString(R.string.sports_mgr_engine_updated, cats.size),
            editsTransform = { current ->
                if (!overwriteChannelOverrides) current else {
                    val map = current.engineByUrl.toMutableMap()
                    for (url in affectedUrls) {
                        if (picked == null) map.remove(url) else map[url] = picked.name
                    }
                    current.copy(engineByUrl = map)
                }
            },
            sportsTransform = { current ->
                val map = current.engineByCategory.toMutableMap()
                for (id in catIds) {
                    if (picked == null) map.remove(id) else map[id] = picked.name
                }
                current.copy(engineByCategory = map)
            }
        )
        clearSelections()
    }

    val allSelectedHidden = effectiveTargets.isNotEmpty() &&
        effectiveTargets.all { it.url in edits.hiddenUrls }

    // ───────────────────────── دیالوگ‌های مدیریت ─────────────────────────

    if (showMoveDialog) {
        val movedUrls = effectiveTargets.map { it.url }.distinct()
        SportsMoveDestinationDialog(
            selectedCount = movedUrls.size,
            movedUrls = movedUrls.toSet(),
            allSportsChannels = allChannels,
            sportsState = sportsState,
            onConfirm = { targetCat, placement, anchorUrl ->
                showMoveDialog = false
                if (movedUrls.isNotEmpty()) {
                    val catName = context.getString(sportsCategoryLabelRes(targetCat))
                    applyTransaction(
                        message = context.getString(R.string.sports_mgr_moved_msg, movedUrls.size, catName),
                        sportsTransform = { current ->
                            SportsManageLogic.moveChannelsToCategory(
                                state = current,
                                allSportsChannels = allChannels,
                                movedUrlsInSelectionOrder = movedUrls,
                                targetCategory = targetCat,
                                placement = placement,
                                anchorUrl = anchorUrl
                            )
                        }
                    )
                    clearSelections()
                }
            },
            onDismiss = { showMoveDialog = false }
        )
    }

    if (showReorderDialog) {
        SportsReorderDialog(
            selectedCount = totalSelectedCount,
            onMove = { dir ->
                showReorderDialog = false
                applyReorder(dir)
            },
            onDismiss = { showReorderDialog = false }
        )
    }

    if (showEngineDialog) {
        val categoryOnlySelection = focusedCategoryForOps == null && selectedCategoryIds.isNotEmpty() && selectedUrls.isEmpty()
        val currentEngine = when {
            categoryOnlySelection && selectedCategoryIds.size == 1 ->
                parseBackend(sportsState.engineByCategory[selectedCategoryIds.first()])
            effectiveTargets.size == 1 ->
                parseBackend(edits.engineByUrl[effectiveTargets.first().url])
            else -> null
        }
        SportsEnginePickerDialog(
            title = stringResource(R.string.sports_mgr_engine_title, totalSelectedCount),
            defaultOptionLabel = stringResource(R.string.sports_mgr_engine_follow_parent),
            current = currentEngine,
            onPick = { picked ->
                showEngineDialog = false
                if (categoryOnlySelection) {
                    val cats = selectedCategoryIds.mapNotNull { id ->
                        SportsCategory.entries.firstOrNull { it.id == id && it != SportsCategory.ALL }
                    }
                    val overrideCount = SportsManageLogic.countChannelEngineOverrides(cats, allChannels, sportsState, edits)
                    if (overrideCount > 0) {
                        pendingCategoryEngine = cats to picked
                    } else {
                        applyCategoryEngine(cats, picked, overwriteChannelOverrides = false)
                    }
                } else {
                    val urls = effectiveTargets.map { it.url }.distinct()
                    if (urls.isNotEmpty()) {
                        applyTransaction(
                            message = context.getString(R.string.sports_mgr_engine_updated, urls.size),
                            editsTransform = { current ->
                                val map = current.engineByUrl.toMutableMap()
                                for (url in urls) {
                                    if (picked == null) map.remove(url) else map[url] = picked.name
                                }
                                current.copy(engineByUrl = map)
                            }
                        )
                        clearSelections()
                    }
                }
            },
            onDismiss = { showEngineDialog = false }
        )
    }

    val pendingCat = pendingCategoryEngine
    if (pendingCat != null) {
        val (cats, picked) = pendingCat
        val overrideCount = SportsManageLogic.countChannelEngineOverrides(cats, allChannels, sportsState, edits)
        val engineName = picked?.let { engineLabel(it) } ?: stringResource(R.string.bulk_edit_engine_default)
        SportsEngineOverwriteConfirmDialog(
            overrideCount = overrideCount,
            engineName = engineName,
            onKeepChannelOverrides = {
                applyCategoryEngine(cats, picked, overwriteChannelOverrides = false)
                pendingCategoryEngine = null
            },
            onOverwriteAll = {
                applyCategoryEngine(cats, picked, overwriteChannelOverrides = true)
                pendingCategoryEngine = null
            },
            onDismiss = { pendingCategoryEngine = null }
        )
    }

    if (showDefaultEngineDialog) {
        val appDefault = remember(context) { PlayerPrefs.getBackend(context) }
        SportsEnginePickerDialog(
            title = stringResource(R.string.sports_mgr_default_engine_title),
            defaultOptionLabel = stringResource(R.string.sports_mgr_engine_follow_app, engineLabel(appDefault)),
            current = parseBackend(sportsState.defaultEngine),
            onPick = { picked ->
                showDefaultEngineDialog = false
                val label = picked?.let { engineLabel(it) }
                    ?: context.getString(R.string.sports_mgr_engine_follow_app, engineLabel(appDefault))
                applyTransaction(
                    message = context.getString(R.string.sports_mgr_default_engine_updated, label),
                    sportsTransform = { it.copy(defaultEngine = picked?.name) }
                )
            },
            onDismiss = { showDefaultEngineDialog = false }
        )
    }

    if (showDeleteConfirmDialog) {
        val deleteUrls = effectiveTargets.map { it.url }.distinct()
        SportsPermanentDeleteConfirmDialog(
            count = deleteUrls.size,
            onConfirmDelete = {
                showDeleteConfirmDialog = false
                if (deleteUrls.isNotEmpty()) {
                    applyTransaction(
                        message = context.getString(R.string.sports_mgr_deleted_msg, deleteUrls.size),
                        editsTransform = { current ->
                            current.copy(
                                deletedUrls = current.deletedUrls + deleteUrls,
                                hiddenUrls = current.hiddenUrls - deleteUrls.toSet()
                            )
                        }
                    )
                    clearSelections()
                }
            },
            onDismiss = { showDeleteConfirmDialog = false }
        )
    }

    // ───────────────────────── رابط اصلی ─────────────────────────

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SportsPalette.ScreenGradient)
            .safeDrawingPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // نوار بالای صفحه با عنوان SPORTS و دکمه ورود به حالت مدیریت
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                SportsHeaderButton(
                    icon = Icons.AutoMirrored.Outlined.ArrowBack,
                    label = stringResource(R.string.settings_back),
                    onClick = {
                        if (manageMode) {
                            manageMode = false
                            clearSelections()
                        } else {
                            onBackClick()
                        }
                    },
                    testTag = "sports_back_button",
                    focusRequester = backFocus
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.sports_ui_title),
                            color = SportsPalette.Turquoise,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.6.sp,
                            maxLines = 1
                        )
                        if (rawSportsChannels != null) {
                            Text(
                                text = stringResource(
                                    R.string.channels_count,
                                    LocaleFormatter.formatNumber(context, allChannels.size)
                                ),
                                color = SportsPalette.TextMuted,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (epgState is EpgState.Loading) {
                    CircularProgressIndicator(
                        color = SportsPalette.Turquoise,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(20.dp)
                    )
                }
                SportsHeaderButton(
                    icon = if (manageMode) Icons.Outlined.Check else Icons.Outlined.Tune,
                    label = stringResource(if (manageMode) R.string.sports_mgr_done else R.string.sports_mgr_toggle),
                    onClick = {
                        manageMode = !manageMode
                        if (!manageMode) clearSelections()
                    },
                    testTag = "sports_manage_toggle"
                )
                SportsHeaderButton(
                    icon = Icons.Outlined.Refresh,
                    label = stringResource(R.string.guide_refresh),
                    onClick = { reload += 1 },
                    testTag = "sports_refresh_button"
                )
            }

            // نوار انتخاب (فقط در حالت مدیریت نمایش داده می‌شود)
            if (manageMode) {
                SportsManageHeaderBar(
                    selectedCount = totalSelectedCount,
                    defaultEngine = parseBackend(sportsState.defaultEngine),
                    onSelectAll = {
                        if (activeSection == SportsNavSection.OVERVIEW && selectedUrls.isEmpty()) {
                            selectedCategoryIds = SelectionPriority.selectAllPreservingOrder(
                                selectedCategoryIds,
                                categorySummaries.map { it.category.id }
                            )
                        } else {
                            selectedUrls = SelectionPriority.selectAllPreservingOrder(
                                selectedUrls,
                                visibleSelectableUrls()
                            )
                        }
                    },
                    onInvert = {
                        if (activeSection == SportsNavSection.OVERVIEW && selectedUrls.isEmpty() && selectedCategoryIds.isNotEmpty()) {
                            selectedCategoryIds = SportsManageLogic.invertSelection(
                                categorySummaries.map { it.category.id },
                                selectedCategoryIds
                            )
                        } else {
                            selectedUrls = SportsManageLogic.invertSelection(
                                visibleSelectableUrls(),
                                selectedUrls
                            )
                        }
                    },
                    onClearSelection = { clearSelections() },
                    onOpenDefaultEngine = { showDefaultEngineDialog = true }
                )
            }

            // نوار عملیات گروهی — فقط هنگام انتخاب حداقل یک مورد نمایش داده می‌شود
            if (manageMode && totalSelectedCount > 0) {
                SportsBulkActionBar(
                    allHidden = allSelectedHidden,
                    canRemoveFromCategory = focusedCategoryForOps != null && effectiveTargets.isNotEmpty(),
                    onMove = { showMoveDialog = true },
                    onFavorites = {
                        val targets = effectiveTargets
                        if (targets.isNotEmpty()) {
                            scope.launch {
                                val added = userDataRepository.addFavorites(playlist.id, targets)
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.sports_mgr_favorites_added, added),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    },
                    onEngine = { showEngineDialog = true },
                    onToggleHide = {
                        val catOnly = focusedCategoryForOps == null && selectedCategoryIds.isNotEmpty() && selectedUrls.isEmpty()
                        if (catOnly) {
                            val ids = selectedCategoryIds.toSet()
                            val unhide = ids.all { it in sportsState.hiddenCategories }
                            applyTransaction(
                                message = context.getString(
                                    if (unhide) R.string.sports_mgr_unhidden_msg else R.string.sports_mgr_hidden_msg,
                                    ids.size
                                ),
                                sportsTransform = { current ->
                                    current.copy(
                                        hiddenCategories = if (unhide) current.hiddenCategories - ids
                                        else current.hiddenCategories + ids
                                    )
                                }
                            )
                            clearSelections()
                        } else {
                            val urls = effectiveTargets.map { it.url }.toSet()
                            if (urls.isNotEmpty()) {
                                val unhide = allSelectedHidden
                                applyTransaction(
                                    message = context.getString(
                                        if (unhide) R.string.sports_mgr_unhidden_msg else R.string.sports_mgr_hidden_msg,
                                        urls.size
                                    ),
                                    editsTransform = { current ->
                                        current.copy(
                                            hiddenUrls = if (unhide) current.hiddenUrls - urls
                                            else current.hiddenUrls + urls
                                        )
                                    }
                                )
                                clearSelections()
                            }
                        }
                    },
                    onMoveUp = { applyReorder(SportsReorderDirection.UP) },
                    onMoveDown = { applyReorder(SportsReorderDirection.DOWN) },
                    onReorder = { showReorderDialog = true },
                    onRemoveFromCategory = {
                        val cat = focusedCategoryForOps
                        if (cat == null) {
                            Toast.makeText(
                                context,
                                context.getString(R.string.sports_mgr_hint_enter_cat),
                                Toast.LENGTH_SHORT
                            ).show()
                        } else {
                            val urls = effectiveTargets.map { it.url }
                            if (urls.isNotEmpty()) {
                                applyTransaction(
                                    message = context.getString(R.string.sports_mgr_removed_cat_msg, urls.size),
                                    sportsTransform = { current ->
                                        SportsManageLogic.removeFromCategory(current, cat, urls)
                                    }
                                )
                                clearSelections()
                            }
                        }
                    },
                    onDeleteFromPlaylist = { showDeleteConfirmDialog = true }
                )
            }

            // ساختار اصلی: نوار کناری اختصاصی Sports + محتوای اصلی
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                SportsSidebar(
                    activeSection = activeSection,
                    selectedCategory = selectedCategory,
                    categorySummaries = categorySummaries,
                    totalChannels = allChannels.size,
                    favoritesCount = favoriteChannels.size,
                    recentCount = recentChannels.size,
                    manageMode = manageMode,
                    selectedCategoryIds = selectedCategoryIds,
                    onSelectSection = { sectionName = it.name },
                    onSelectCategory = { cat ->
                        if (manageMode) {
                            toggleCategorySelect(cat)
                        } else {
                            selectedCategoryName = cat.name
                            sectionName = SportsNavSection.CHANNELS.name
                        }
                    }
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    val err = channelError
                    val list = rawSportsChannels
                    when {
                        activeSection == SportsNavSection.ONLINE -> SportsOnlineView(
                            matches = onlineMatches,
                            loading = onlineLoading,
                            error = onlineError
                        )
                        activeSection == SportsNavSection.OVERVIEW -> SportsOverviewView(
                            allSportsChannels = allChannels,
                            favoriteChannels = favoriteChannels,
                            recentChannels = recentChannels,
                            favoriteUrls = favoriteUrls,
                            categorySummaries = categorySummaries,
                            epgData = epgData,
                            now = now,
                            onlineMatches = onlineMatches,
                            manageMode = manageMode,
                            selectedCategoryIds = selectedCategoryIds,
                            selectedUrls = selectedUrls,
                            edits = edits,
                            sportsState = sportsState,
                            onSelectCategory = { cat ->
                                selectedCategoryName = cat.name
                                sectionName = SportsNavSection.CHANNELS.name
                            },
                            onToggleCategorySelect = ::toggleCategorySelect,
                            onToggleChannelSelect = ::toggleChannelSelect,
                            onOpenSection = { sectionName = it.name },
                            onChannelClick = onChannelClick
                        )
                        err != null -> SportsMessage(err, isError = true)
                        list == null -> SportsLoading()
                        activeSection == SportsNavSection.CHANNELS -> SportsChannelsView(
                            channels = filteredChannels,
                            favoriteUrls = favoriteUrls,
                            selectedCategory = selectedCategory,
                            showCategoryFilters = true,
                            emptyText = stringResource(
                                if (selectedCategory == SportsCategory.ALL) R.string.sports_empty_channels
                                else R.string.sports_ui_empty_category
                            ),
                            epgData = epgData,
                            now = now,
                            manageMode = manageMode,
                            selectedUrls = selectedUrls,
                            edits = edits,
                            sportsState = sportsState,
                            onToggleChannelSelect = ::toggleChannelSelect,
                            onSelectCategory = { selectedCategoryName = it.name },
                            onChannelClick = onChannelClick
                        )
                        activeSection == SportsNavSection.FAVORITES -> SportsChannelsView(
                            channels = favoriteChannels,
                            favoriteUrls = favoriteUrls,
                            selectedCategory = SportsCategory.ALL,
                            showCategoryFilters = false,
                            emptyText = stringResource(R.string.sports_ui_empty_favorites),
                            epgData = epgData,
                            now = now,
                            manageMode = manageMode,
                            selectedUrls = selectedUrls,
                            edits = edits,
                            sportsState = sportsState,
                            onToggleChannelSelect = ::toggleChannelSelect,
                            onSelectCategory = { selectedCategoryName = it.name },
                            onChannelClick = onChannelClick
                        )
                        activeSection == SportsNavSection.RECENT -> SportsChannelsView(
                            channels = recentChannels,
                            favoriteUrls = favoriteUrls,
                            selectedCategory = SportsCategory.ALL,
                            showCategoryFilters = false,
                            emptyText = stringResource(R.string.sports_ui_empty_recent),
                            epgData = epgData,
                            now = now,
                            manageMode = manageMode,
                            selectedUrls = selectedUrls,
                            edits = edits,
                            sportsState = sportsState,
                            onToggleChannelSelect = ::toggleChannelSelect,
                            onSelectCategory = { selectedCategoryName = it.name },
                            onChannelClick = onChannelClick
                        )
                        activeSection == SportsNavSection.MATCHES -> SportsMatchesView(
                            channels = allChannels,
                            epgState = epgState,
                            now = now,
                            onChannelClick = onChannelClick
                        )
                        activeSection == SportsNavSection.SCHEDULE -> SportsScheduleView(
                            channels = allChannels,
                            epgState = epgState,
                            now = now,
                            onChannelClick = onChannelClick
                        )
                    }
                }
            }
        }

        val snapshot = undoSnapshot
        if (snapshot != null) {
            SportsUndoBanner(
                message = snapshot.message,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 18.dp),
                onUndo = {
                    editsStore.save(playlist.id, snapshot.previousEdits)
                    sportsStore.save(playlist.id, snapshot.previousSports)
                    undoSnapshot = null
                }
            )
        }
    }
}
