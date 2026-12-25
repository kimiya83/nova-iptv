package com.novaiptv.app.ui.channels

import androidx.compose.ui.platform.LocalConfiguration
import com.novaiptv.app.player.RemotePrefs
import androidx.compose.material3.Button
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.SideEffect
import androidx.activity.compose.BackHandler
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.os.ConfigurationCompat
import com.novaiptv.app.R
import com.novaiptv.app.data.Channel
import com.novaiptv.app.data.ChannelMerger
import com.novaiptv.app.data.ChannelEditsStore
import com.novaiptv.app.data.ChannelErrorType
import com.novaiptv.app.data.ChannelRepository
import com.novaiptv.app.data.epg.EpgRepository
import com.novaiptv.app.data.epg.EpgState
import com.novaiptv.app.data.epg.NowNext
import com.novaiptv.app.data.playlist.Playlist
import com.novaiptv.app.data.playlist.PlaylistRepository
import com.novaiptv.app.data.user.UserDataRepository
import com.novaiptv.app.localization.LocaleFormatter
import com.novaiptv.app.player.MultiQualityMode
import com.novaiptv.app.player.QualityPrefs
import com.novaiptv.app.ui.components.ChoiceOption
import com.novaiptv.app.ui.components.NovaChoiceDialog
import com.novaiptv.app.ui.components.NovaQualityPickerDialog
import com.novaiptv.app.ui.components.QualityChoice
import com.novaiptv.app.ui.components.NovaPillButton
import com.novaiptv.app.ui.components.engineOptions
import com.novaiptv.app.data.epg.ChannelEpgPrefs
import com.novaiptv.app.ui.components.parseBackend
import com.novaiptv.app.ui.theme.NovaError
import com.novaiptv.app.ui.theme.NovaTextPrimary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal const val GROUP_ALL = ""

/** آخرین جای کاربر در لیست؛ بعد از برگشت از پلیر، همان دسته و کانال دوباره باز می‌شود. */
private object ListMemory {
    var group: String = GROUP_ALL
    var index: Int = 0
    var inChannels: Boolean = false
}

internal const val GROUP_FAVORITES = "__nova_favorites__"

private sealed interface ChannelListUiState {
    data object Loading : ChannelListUiState
    data object NoPlaylist : ChannelListUiState
    data class Error(
        val playlist: Playlist,
        val type: ChannelErrorType,
        val httpCode: Int?
    ) : ChannelListUiState

    data class Loaded(
        val playlist: Playlist,
        val channels: List<Channel>,
        val groups: List<String>
    ) : ChannelListUiState
}

@Composable
fun ChannelListScreen(
    onBackClick: () -> Unit,
    onAddPlaylistClick: () -> Unit,
    onChannelClick: (List<Channel>, Int) -> Unit,
    modifier: Modifier = Modifier,
    playlistRepository: PlaylistRepository? = null,
    channelRepository: ChannelRepository? = null,
    userDataRepository: UserDataRepository? = null,
    epgRepository: EpgRepository? = null,
    onSearchClick: () -> Unit = {},
    onGuideClick: () -> Unit = {},
    onSettingsClick: () -> Unit = {},
    onPowerClick: () -> Unit = onBackClick
) {
    val context = LocalContext.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val isPersian = remember(context.resources.configuration) {
        ConfigurationCompat.getLocales(context.resources.configuration).get(0)?.language == "fa"
    }

    val playlistsRepo = playlistRepository ?: remember(context) {
        PlaylistRepository(context.applicationContext)
    }
    val channelsRepo = channelRepository ?: remember(context) {
        ChannelRepository(context.applicationContext)
    }
    val userRepo = userDataRepository ?: remember(context) {
        UserDataRepository(context.applicationContext)
    }
    val epgRepo = epgRepository ?: remember(context) {
        EpgRepository(context.applicationContext)
    }
    val coroutineScope = rememberCoroutineScope()

    val playlists by playlistsRepo.playlists.collectAsState()
    val activeId by playlistsRepo.activeId.collectAsState()
    val isLoaded by playlistsRepo.isLoaded.collectAsState()
    val favorites by userRepo.favorites.collectAsState()
    val epgState by epgRepo.state.collectAsState()

    val activePlaylist = remember(playlists, activeId) {
        playlists.firstOrNull { it.id == activeId } ?: playlists.firstOrNull()
    }
    val activePlaylistSourceKey = remember(
        activePlaylist?.id,
        activePlaylist?.m3uUrl,
        activePlaylist?.serverUrl,
        activePlaylist?.username,
        activePlaylist?.password,
        activePlaylist?.type
    ) {
        activePlaylist?.let { "${it.id}|${it.resolvedUrl()}" }
    }

    val activeFavoriteUrls = remember(favorites, activePlaylist?.id) {
        val pid = activePlaylist?.id ?: return@remember emptySet<String>()
        favorites.asSequence()
            .filter { it.playlistId == pid }
            .map { it.url }
            .toSet()
    }

    var uiState by remember { mutableStateOf<ChannelListUiState>(ChannelListUiState.Loading) }
    var reloadTrigger by remember { mutableIntStateOf(0) }
    var forceRefresh by remember { mutableStateOf(false) }
    // کلید لیستی که الان روی صفحه است، و شمارندهٔ تغییر محتوای آن
    var loadedSourceKey by remember { mutableStateOf<String?>(null) }
    var contentVersion by remember { mutableIntStateOf(0) }
    var selectedGroup by rememberSaveable { mutableStateOf(ListMemory.group) }
    var groupMenu by remember { mutableStateOf<String?>(null) }
    var engineMenuGroup by remember { mutableStateOf<String?>(null) }
    var channelMenu by remember { mutableStateOf<Channel?>(null) }
    val history by userRepo.history.collectAsState()

    var focusedChannelIndex by rememberSaveable { mutableIntStateOf(ListMemory.index) }
    // false = فقط لیست دسته‌ها، true = لیست کانال‌های دستهٔ انتخاب‌شده
    var showChannels by rememberSaveable { mutableStateOf(ListMemory.inChannels) }
    SideEffect {
        ListMemory.group = selectedGroup
        ListMemory.index = focusedChannelIndex
        ListMemory.inChannels = showChannels
    }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val isConnected = rememberNetworkConnected(context)
    var localIp by remember { mutableStateOf("—") }
    LaunchedEffect(isConnected) {
        localIp = withContext(Dispatchers.IO) { resolveLocalIpAddress() } ?: "—"
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    val actionFocus = remember { FocusRequester() }
    val selectedCategoryFocus = remember { FocusRequester() }
    val multiMode = remember { QualityPrefs.multiMode(context) }
    var qualityPickerFor by remember { mutableStateOf<Int?>(null) }
    val categoryListState = rememberLazyListState()
    val channelListState = rememberLazyListState(initialFirstVisibleItemIndex = ListMemory.index)
    val resumeFocus = remember { FocusRequester() }
    val resumeIndex = remember { ListMemory.index }
    var focusChannelsTick by remember { mutableIntStateOf(0) }
    val firstChannelFocus = remember { FocusRequester() }
    val sidebarLiveFocus = remember { FocusRequester() }
    val wideScreen = LocalConfiguration.current.screenWidthDp >= 840
    val sideKeyBack = remember { RemotePrefs.sideKeyBack(context) }
    var requestedContentFocusKey by remember { mutableStateOf<String?>(null) }

    val editPlaylistId = activePlaylist?.id
    val menuGroup = groupMenu
    if (menuGroup != null && editPlaylistId != null) {
        val editsStore = ChannelEditsStore.of(context)
        val visibleGroups = (uiState as? ChannelListUiState.Loaded)?.groups ?: emptyList()
        val groupIndex = visibleGroups.indexOf(menuGroup)

        fun swapGroups(delta: Int) {
            val target = groupIndex + delta
            if (groupIndex !in visibleGroups.indices || target !in visibleGroups.indices) return
            val order = visibleGroups.toMutableList()
            val tmp = order[groupIndex]
            order[groupIndex] = order[target]
            order[target] = tmp
            editsStore.update(editPlaylistId) { current ->
                current.copy(groupOrder = order + current.groupOrder.filter { it !in order })
            }
            (uiState as? ChannelListUiState.Loaded)?.let { uiState = it.copy(groups = order.toList()) }
            reloadTrigger++
        }

        fun moveGroup(toStart: Boolean) {
            val order = visibleGroups.toMutableList()
            if (!order.remove(menuGroup)) return
            if (toStart) order.add(0, menuGroup) else order.add(menuGroup)
            editsStore.update(editPlaylistId) { current ->
                current.copy(groupOrder = order + current.groupOrder.filter { it !in order })
            }
            (uiState as? ChannelListUiState.Loaded)?.let { uiState = it.copy(groups = order.toList()) }
            reloadTrigger++
        }

        val menuOptions = buildList {
            if (groupIndex > 0) add(ChoiceOption("بردن به اول لیست") { moveGroup(true) })
            if (groupIndex in 0 until visibleGroups.lastIndex) add(ChoiceOption("بردن به آخر لیست") { moveGroup(false) })
            if (groupIndex > 0) add(ChoiceOption("بالا بردن دسته") { swapGroups(-1) })
            if (groupIndex in 0 until visibleGroups.lastIndex) add(ChoiceOption("پایین بردن دسته") { swapGroups(1) })
            add(
                ChoiceOption("پنهان کردن دسته") {
                    editsStore.update(editPlaylistId) { it.copy(hiddenGroups = it.hiddenGroups + menuGroup) }
                    if (selectedGroup == menuGroup) selectedGroup = GROUP_ALL
                    (uiState as? ChannelListUiState.Loaded)?.let { loaded ->
                        uiState = loaded.copy(
                            channels = loaded.channels.filterNot { it.group == menuGroup },
                            groups = loaded.groups - menuGroup
                        )
                    }
                    reloadTrigger++
                }
            )
            add(ChoiceOption("موتور پخش این دسته…") { engineMenuGroup = menuGroup })
        }
        NovaChoiceDialog(title = menuGroup, options = menuOptions, onDismiss = { groupMenu = null })
    }

    var showMyCategories by remember { mutableStateOf(false) }
    var allGroups by remember { mutableStateOf<List<String>>(emptyList()) }
    val myPlaylist = activePlaylist
    if (showMyCategories && myPlaylist != null) {
        val editsStore = ChannelEditsStore.of(context)
        var hidden by remember { mutableStateOf(editsStore.editsFor(myPlaylist.id).hiddenGroups) }
        LaunchedEffect(myPlaylist.id) {
            val result = channelsRepo.fetchChannels(myPlaylist, applyEdits = false)
            if (result is ChannelRepository.Result.Success) {
                allGroups = result.channels.map { it.group }.distinct().filter { it.isNotBlank() }
            }
        }
        fun saveHidden(value: Set<String>) {
            hidden = value
            editsStore.update(myPlaylist.id) { it.copy(hiddenGroups = value) }
        }
        MyCategoriesDialog(
            groups = allGroups,
            hidden = hidden,
            isPersian = isPersian,
            onToggle = { saveHidden(if (it in hidden) hidden - it else hidden + it) },
            onShowAll = { saveHidden(emptySet()) },
            onDismiss = {
                showMyCategories = false
                reloadTrigger++
            }
        )
    }

    val engineGroup = engineMenuGroup
    if (engineGroup != null && editPlaylistId != null) {
        val editsStore = ChannelEditsStore.of(context)
        val currentEngine = parseBackend(editsStore.editsFor(editPlaylistId).engineByGroup[engineGroup])
        NovaChoiceDialog(
            title = "موتور پخش «$engineGroup»",
            options = engineOptions(currentEngine) { picked ->
                editsStore.update(editPlaylistId) { current ->
                    val map = current.engineByGroup.toMutableMap()
                    if (picked == null) map.remove(engineGroup) else map[engineGroup] = picked.name
                    current.copy(engineByGroup = map)
                }
            },
            onDismiss = { engineMenuGroup = null }
        )
    }

    LaunchedEffect(playlistsRepo) {
        if (!playlistsRepo.isLoaded.value) playlistsRepo.load()
    }
    LaunchedEffect(userRepo) {
        if (!userRepo.isLoaded.value) userRepo.load()
    }

    LaunchedEffect(isLoaded, activePlaylistSourceKey, reloadTrigger) {
        if (!isLoaded) {
            uiState = ChannelListUiState.Loading
            return@LaunchedEffect
        }

        val targetPlaylist = activePlaylist
        if (targetPlaylist == null) {
            uiState = ChannelListUiState.NoPlaylist
            return@LaunchedEffect
        }

        val shouldRefresh = forceRefresh
        forceRefresh = false
        // بعد از ویرایش (جابه‌جایی، پنهان کردن و …) لیست قبلی روی صفحه می‌ماند.
        // «در حال بارگذاری» فقط برای لیست تازه یا به‌روزرسانی دستی است.
        val keepCurrent = !shouldRefresh &&
            uiState is ChannelListUiState.Loaded &&
            loadedSourceKey == activePlaylistSourceKey
        if (!keepCurrent) uiState = ChannelListUiState.Loading

        when (val result = channelsRepo.fetchChannels(targetPlaylist, forceRefresh = shouldRefresh)) {
            is ChannelRepository.Result.Success -> {
                val groups = result.channels
                    .asSequence()
                    .map { it.group }
                    .filter { it.isNotBlank() }
                    .distinct()
                    .toList()
                if (selectedGroup != GROUP_ALL &&
                    selectedGroup != GROUP_FAVORITES &&
                    selectedGroup !in groups
                ) {
                    selectedGroup = GROUP_ALL
                }
                // Merging runs several regexes per channel; keep it off the UI thread.
                val shownChannels = withContext(Dispatchers.Default) {
                    if (multiMode != MultiQualityMode.OFF) ChannelMerger.mergeCached(result.channels) else result.channels
                }
                uiState = ChannelListUiState.Loaded(
                    playlist = targetPlaylist,
                    channels = shownChannels,
                    groups = groups
                )
                loadedSourceKey = activePlaylistSourceKey
                contentVersion++
                coroutineScope.launch {
                    epgRepo.load(targetPlaylist, result.channels, force = shouldRefresh)
                }
            }
            is ChannelRepository.Result.Error -> {
                uiState = ChannelListUiState.Error(
                    playlist = targetPlaylist,
                    type = result.type,
                    httpCode = result.httpCode
                )
            }
        }
    }

    val filteredChannels: List<Channel> = remember(uiState, contentVersion, selectedGroup, activeFavoriteUrls) {
        val loaded = uiState as? ChannelListUiState.Loaded
        when {
            loaded == null -> emptyList()
            selectedGroup == GROUP_ALL -> loaded.channels
            selectedGroup == GROUP_FAVORITES -> {
                // ترتیب علاقه‌مندی‌ها جدا از ترتیب دسته‌ها ذخیره می‌شود
                val order = ChannelEditsStore.of(context)
                    .editsFor(loaded.playlist.id)
                    .channelOrder[GROUP_FAVORITES]
                    .orEmpty()
                val rank = HashMap<String, Int>()
                order.forEachIndexed { index, url -> rank[url] = index }
                loaded.channels
                    .filter { it.isIn(activeFavoriteUrls) }
                    .sortedBy { rank[it.url] ?: Int.MAX_VALUE }
            }
            else -> loaded.channels.filter { it.group == selectedGroup }
        }
    }

    val menuChannel = channelMenu
    if (menuChannel != null && editPlaylistId != null) {
        val menuUrls = listOf(menuChannel.url) + menuChannel.variants.map { it.url }
        ChannelLongPressMenu(
            channel = menuChannel,
            playlistId = editPlaylistId,
            groups = (uiState as? ChannelListUiState.Loaded)?.groups ?: emptyList(),
            inHistory = history.any { it.playlistId == editPlaylistId && it.url in menuUrls },
            canMove = selectedGroup != GROUP_ALL,
            moveList = filteredChannels,
            onSaveOrder = { list ->
                val urls = list.flatMap { ch -> listOf(ch.url) + ch.variants.map { it.url } }.distinct()
                ChannelEditsStore.of(context).update(editPlaylistId) {
                    it.copy(channelOrder = it.channelOrder + (selectedGroup to urls))
                }
                focusedChannelIndex = list.indexOfFirst { it.url == menuChannel.url }.coerceAtLeast(0)
                // ترتیب جدید همین حالا در جای خودش نشان داده می‌شود
                (uiState as? ChannelListUiState.Loaded)?.let { loaded ->
                    val slots = loaded.channels.indices.filter { loaded.channels[it].group == selectedGroup }
                    if (slots.size == list.size) {
                        val reordered = loaded.channels.toMutableList()
                        slots.forEachIndexed { i, slot -> reordered[slot] = list[i] }
                        uiState = loaded.copy(channels = reordered)
                    }
                }
                contentVersion++
                reloadTrigger++
            },
            onToggleFavorite = {
                coroutineScope.launch {
                    val favoriteUrls = menuUrls.filter { it in activeFavoriteUrls }
                    if (favoriteUrls.isEmpty()) {
                        userRepo.toggleFavorite(editPlaylistId, menuChannel)
                    } else {
                        favoriteUrls.forEach {
                            userRepo.toggleFavorite(editPlaylistId, menuChannel.copy(url = it))
                        }
                    }
                }
            },
            onRemoveHistory = {
                coroutineScope.launch {
                    menuUrls.forEach { userRepo.removeFromHistory(editPlaylistId, it) }
                }
            },
            onChanged = { reloadTrigger++ },
            loadEpgChannels = {
                val playlist = (uiState as? ChannelListUiState.Loaded)?.playlist ?: activePlaylist
                if (playlist == null) emptyList() else epgRepo.listChannels(playlist)
            },
            loadEpgError = { epgRepo.lastListError },
            onDismiss = { channelMenu = null }
        )
    }

    LaunchedEffect(filteredChannels.size, selectedGroup) {
        if (filteredChannels.isNotEmpty() && focusedChannelIndex !in filteredChannels.indices) {
            focusedChannelIndex = 0
        }
    }

    // بعد از کلیک روی دسته، لیست کانال‌های همان دسته از بالا باز می‌شود و فوکوس می‌رود روی کانال اول
    LaunchedEffect(focusChannelsTick) {
        if (focusChannelsTick > 0) {
            runCatching { channelListState.scrollToItem(0) }
            delay(120)
            runCatching { firstChannelFocus.requestFocus() }
        }
    }

    LaunchedEffect(uiState) {
        when (val state = uiState) {
            ChannelListUiState.Loading -> Unit
            ChannelListUiState.NoPlaylist -> runCatching { actionFocus.requestFocus() }
            is ChannelListUiState.Error -> runCatching { actionFocus.requestFocus() }
            is ChannelListUiState.Loaded -> {
                val key = "${state.playlist.id}_${state.channels.size}"
                if (requestedContentFocusKey != key) {
                    requestedContentFocusKey = key
                    delay(150)
                    val ok = try {
                        if (showChannels) resumeFocus.requestFocus() else selectedCategoryFocus.requestFocus()
                        true
                    } catch (e: Exception) {
                        false
                    }
                    if (!ok && showChannels) {
                        showChannels = false
                        delay(150)
                        runCatching { selectedCategoryFocus.requestFocus() }
                    }
                }
            }
        }
    }

    val allLabel = if (isPersian) "همه کانال‌ها" else "All channels"
    val favLabel = if (isPersian) "منتخب‌ها" else "Favorites"
    val categoryEntries = remember(uiState, activeFavoriteUrls, allLabel, favLabel) {
        val loaded = uiState as? ChannelListUiState.Loaded
        if (loaded == null) {
            emptyList()
        } else {
            val counts = loaded.channels.groupingBy { it.group }.eachCount()
            buildList {
                add(CategoryEntry(GROUP_ALL, allLabel, loaded.channels.size))
                add(CategoryEntry(GROUP_FAVORITES, favLabel, loaded.channels.count { it.isIn(activeFavoriteUrls) }))
                loaded.groups.forEach { add(CategoryEntry(it, it, counts[it] ?: 0)) }
            }
        }
    }

    // از لیست کانال‌ها (با چپ، راست یا Back) سریع برمی‌گردد به لیست دسته‌ها و فوکوس روی دستهٔ فعلی می‌نشیند
    val goToCategories: () -> Unit = {
        showChannels = false
        coroutineScope.launch {
            val idx = categoryEntries.indexOfFirst { it.key == selectedGroup }.coerceAtLeast(0)
            runCatching { categoryListState.scrollToItem(idx) }
            delay(120)
            runCatching { selectedCategoryFocus.requestFocus() }
        }
    }
    BackHandler(enabled = showChannels) { goToCategories() }

    // کلیک روی کانال: در حالت «انتخاب کیفیت» و چندکیفیتی، اول کادرهای کیفیت باز می‌شوند
    val openChannel: (Int) -> Unit = { index ->
        val ch = filteredChannels.getOrNull(index)
        if (ch != null) {
            if (multiMode == MultiQualityMode.ASK && ch.variants.size > 1) {
                qualityPickerFor = index
            } else {
                onChannelClick(filteredChannels, index)
            }
        }
    }

    val pickerIndex = qualityPickerFor
    val pickerChannel = pickerIndex?.let { filteredChannels.getOrNull(it) }
    if (pickerIndex != null && pickerChannel != null) {
        val pickerKey = "${pickerChannel.group}|${pickerChannel.name}"
        val rememberedLabel = QualityPrefs.rememberedLabel(context, pickerKey)
        NovaQualityPickerDialog(
            title = pickerChannel.name,
            choices = pickerChannel.variants.map { v ->
                QualityChoice(
                    label = v.label,
                    hint = qualityHintFor(v.rank),
                    selected = v.label == rememberedLabel
                )
            },
            initialIndex = pickerChannel.variants.indexOfFirst { it.label == rememberedLabel }.coerceAtLeast(0),
            onPick = { i ->
                QualityPrefs.remember(context, pickerKey, pickerChannel.variants[i].label)
                qualityPickerFor = null
                onChannelClick(filteredChannels, pickerIndex)
            },
            onDismiss = { qualityPickerFor = null }
        )
    }

    val previewChannel = filteredChannels.getOrNull(focusedChannelIndex)
    val previewNowNext = remember(previewChannel, epgState, nowMs, ChannelEpgPrefs.version) {
        if (previewChannel == null) NowNext(null, null)
        else {
            val ready = (epgState as? EpgState.Ready)?.data
            ready?.nowNext(previewChannel, nowMs) ?: epgRepo.nowNext(previewChannel, nowMs)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(DeepBgTop, DeepBgMid, DeepBgBottom)
                )
            )
            .safeDrawingPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                FloatingSidebar(
                    onSideBack = if (sideKeyBack) onBackClick else null,
                    isRtl = isRtl,
                    liveFocus = sidebarLiveFocus,
                    contentTarget = when {
                        uiState !is ChannelListUiState.Loaded -> actionFocus
                        showChannels && !wideScreen -> firstChannelFocus
                        else -> selectedCategoryFocus
                    },
                    onSearchClick = onSearchClick,
                    onLiveClick = {
                        if (uiState is ChannelListUiState.Loaded) {
                            if (showChannels) goToCategories() else runCatching { selectedCategoryFocus.requestFocus() }
                        }
                    },
                    onGuideClick = onGuideClick,
                    onSettingsClick = onSettingsClick,
                    onPowerClick = onPowerClick
                )

                when (val state = uiState) {
                    ChannelListUiState.Loading -> {
                        Box(
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                CircularProgressIndicator(color = NeonCyan, strokeWidth = 3.dp)
                                Text(
                                    text = stringResource(R.string.channels_loading),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = NovaTextPrimary
                                )
                            }
                        }
                    }

                    ChannelListUiState.NoPlaylist -> {
                        Box(
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(18.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.LiveTv,
                                    contentDescription = null,
                                    tint = NeonCyan,
                                    modifier = Modifier.size(56.dp)
                                )
                                Text(
                                    text = stringResource(R.string.channels_empty_no_playlist),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = NovaTextPrimary,
                                    textAlign = TextAlign.Center
                                )
                                NovaPillButton(
                                    icon = Icons.Outlined.Add,
                                    text = stringResource(R.string.action_add_playlist),
                                    onClick = onAddPlaylistClick,
                                    modifier = Modifier.focusRequester(actionFocus)
                                )
                            }
                        }
                    }

                    is ChannelListUiState.Error -> {
                        val localizedErrorMessage = when (state.type) {
                            ChannelErrorType.NO_INTERNET_OR_DNS ->
                                stringResource(R.string.error_no_internet_dns)
                            ChannelErrorType.TIMEOUT ->
                                stringResource(R.string.error_timeout)
                            ChannelErrorType.HTTP_ERROR ->
                                stringResource(R.string.error_http_code, state.httpCode ?: 0)
                            ChannelErrorType.INVALID_FORMAT ->
                                stringResource(R.string.error_invalid_playlist_format)
                        }
                        Box(
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ErrorOutline,
                                    contentDescription = null,
                                    tint = NovaError,
                                    modifier = Modifier.size(54.dp)
                                )
                                Text(
                                    text = localizedErrorMessage,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = NovaTextPrimary,
                                    textAlign = TextAlign.Center
                                )
                                NovaPillButton(
                                    icon = Icons.Outlined.Refresh,
                                    text = stringResource(R.string.action_retry),
                                    onClick = {
                                        forceRefresh = true
                                        reloadTrigger++
                                    },
                                    modifier = Modifier.focusRequester(actionFocus)
                                )
                            }
                        }
                    }

                    is ChannelListUiState.Loaded -> {
                        // تلویزیون و صفحهٔ پهن: سه ستون کنار هم (دسته‌ها، کانال‌ها، پیش‌نمایش)
                        if (wideScreen || !showChannels) {
                            Box(
                                modifier = (if (wideScreen) Modifier.width(230.dp) else Modifier.weight(1f))
                                    .fillMaxHeight(),
                                contentAlignment = Alignment.TopCenter
                            ) {
                              Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Button(onClick = { showMyCategories = true }) {
                                    Text(if (isPersian) "دسته‌های من" else "My categories")
                                }
                                CategoryColumn(
                                    entries = categoryEntries,
                                    selectedKey = selectedGroup,
                                    listState = categoryListState,
                                    selectedFocus = selectedCategoryFocus,
                                    startTarget = sidebarLiveFocus,
                                    onSelect = { key ->
                                        selectedGroup = key
                                        focusedChannelIndex = 0
                                        showChannels = true
                                        focusChannelsTick++
                                    },
                                    onLongPress = { key -> groupMenu = key },
                                    onRowFocused = { showChannels = false },
                                    modifier = Modifier
                                        .widthIn(max = 620.dp)
                                        .fillMaxWidth()
                                        .weight(1f)
                                )
                              }
                            }
                        }
                        if (wideScreen || showChannels) {
                            // لیست کانال‌های دستهٔ انتخاب‌شده + پیش‌نمایش
                            Column(
                                modifier = Modifier
                                    .weight(0.56f)
                                    .fillMaxHeight()
                            ) {
                                CategoryHeader(
                                    title = categoryEntries.firstOrNull { it.key == selectedGroup }?.label
                                        ?: selectedGroup,
                                    count = filteredChannels.size
                                )
                                if (filteredChannels.isEmpty()) {
                                    EmptyChannelsBox(
                                        text = if (selectedGroup == GROUP_FAVORITES) {
                                            if (isPersian) {
                                                "هنوز کانال منتخبی نداری.\nروی کانال، دکمه OK را نگه دار تا به منتخب‌ها اضافه شود"
                                            } else {
                                                "No favorites yet.\nPress and hold OK on a channel to add it."
                                            }
                                        } else {
                                            stringResource(R.string.channels_empty_list)
                                        },
                                        onBack = goToCategories,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    // کلید پایدار و یکتا برای جلوگیری از پرش فوکوس و خطای کلید تکراری
                                    val channelRowKeys = remember(filteredChannels) {
                                        val seen = HashMap<String, Int>(filteredChannels.size)
                                        filteredChannels.map { ch ->
                                            val base = "${ch.url}|${ch.tvgId}|${ch.name}"
                                            val occ = seen.getOrDefault(base, 0)
                                            seen[base] = occ + 1
                                            if (occ == 0) base else "$base#$occ"
                                        }
                                    }
                                    LazyColumn(
                                        state = channelListState,
                                        modifier = Modifier.fillMaxSize(),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                        contentPadding = PaddingValues(vertical = 4.dp, horizontal = 4.dp)
                                    ) {
                                        itemsIndexed(
                                            items = filteredChannels,
                                            key = { index, _ -> channelRowKeys[index] }
                                        ) { index, channel ->
                                            val isFav = channel.isIn(activeFavoriteUrls)
                                            val isSelected = index == focusedChannelIndex
                                            val rowModifier = Modifier
                                                .then(if (index == 0) Modifier.focusRequester(firstChannelFocus) else Modifier)
                                                .then(if (index == resumeIndex) Modifier.focusRequester(resumeFocus) else Modifier)

                                            // محاسبه برنامه فعلی/بعدی برای نمایش در ردیف کانال
                                            val rowNowNext = remember(channel, epgState, nowMs, ChannelEpgPrefs.version) {
                                                (epgState as? EpgState.Ready)?.data?.nowNext(channel, nowMs)
                                                    ?: epgRepo.nowNext(channel, nowMs)
                                            }
                                            NeonChannelRow(
                                                numberText = LocaleFormatter.formatNumber(context, index + 1),
                                                channel = channel,
                                                isSelected = isSelected,
                                                isFavorite = isFav,
                                                onFocus = {
                                                    focusedChannelIndex = index
                                                    showChannels = true
                                                },
                                                onClick = { openChannel(index) },
                                                onLongPress = { channelMenu = channel },
                                                onToggleFavorite = {
                                                    coroutineScope.launch {
                                                        val added = if (isFav && channel.variants.isNotEmpty()) {
                                                            // کانال ادغام‌شده: علاقه‌مندی هر کیفیتش برداشته می‌شود
                                                            channel.variants
                                                                .filter { it.url in activeFavoriteUrls }
                                                                .forEach { v ->
                                                                    userRepo.toggleFavorite(
                                                                        state.playlist.id,
                                                                        channel.copy(url = v.url, variants = emptyList())
                                                                    )
                                                                }
                                                            false
                                                        } else {
                                                            userRepo.toggleFavorite(state.playlist.id, channel)
                                                        }
                                                        Toast.makeText(
                                                            context,
                                                            context.getString(
                                                                if (added) R.string.favorite_added
                                                                else R.string.favorite_removed
                                                            ),
                                                            Toast.LENGTH_SHORT
                                                        ).show()
                                                    }
                                                },
                                                onLeadingKey = goToCategories,
                                                modifier = rowModifier,
                                                nowNext = rowNowNext
                                            )
                                        }
                                    }
                                }
                            }

                            RightPreviewAndEpgPane(
                                channel = previewChannel,
                                nowNext = previewNowNext,
                                nowMs = nowMs,
                                isPersian = isPersian,
                                onOpenFullscreen = {
                                    if (filteredChannels.isNotEmpty()) {
                                        openChannel(focusedChannelIndex.coerceIn(0, filteredChannels.lastIndex))
                                    }
                                },
                                modifier = Modifier
                                    .weight(0.44f)
                                    .fillMaxHeight()
                            )
                        }
                    }
                }
            }

            BottomStatusFooter(
                ipAddress = localIp,
                isConnected = isConnected
            )
        }
    }
}
