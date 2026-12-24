package com.novaiptv.app.ui.channels

import com.novaiptv.app.ui.theme.nova
import androidx.compose.ui.platform.LocalConfiguration
import com.novaiptv.app.player.RemotePrefs
import androidx.compose.material3.Button
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.SideEffect
import androidx.activity.compose.BackHandler
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.os.Process
import android.view.SurfaceView
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.Lifecycle
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.os.ConfigurationCompat
import coil.compose.AsyncImage
import com.novaiptv.app.R
import com.novaiptv.app.data.Channel
import com.novaiptv.app.data.ChannelMerger
import com.novaiptv.app.data.ChannelEditsStore
import com.novaiptv.app.data.ChannelErrorType
import com.novaiptv.app.data.ChannelRepository
import com.novaiptv.app.data.epg.EpgFormat
import com.novaiptv.app.data.epg.EpgRepository
import com.novaiptv.app.data.epg.EpgState
import com.novaiptv.app.data.epg.NowNext
import com.novaiptv.app.data.playlist.Playlist
import com.novaiptv.app.data.playlist.PlaylistRepository
import com.novaiptv.app.data.user.UserDataRepository
import com.novaiptv.app.localization.LocaleFormatter
import com.novaiptv.app.player.ExoCallbacks
import com.novaiptv.app.player.ExoEngine
import com.novaiptv.app.player.PlayError
import com.novaiptv.app.player.MultiQualityMode
import com.novaiptv.app.player.PlayerSettings
import com.novaiptv.app.player.QualityPrefs
import com.novaiptv.app.player.SpeedRating
import com.novaiptv.app.ui.components.ChoiceOption
import com.novaiptv.app.ui.components.NovaChoiceDialog
import com.novaiptv.app.ui.components.NovaQualityPickerDialog
import com.novaiptv.app.ui.components.QualityChoice
import com.novaiptv.app.ui.components.NovaPillButton
import com.novaiptv.app.ui.components.engineOptions
import com.novaiptv.app.ui.components.longOkPress
import com.novaiptv.app.ui.components.parseBackend
import com.novaiptv.app.ui.components.speedColor
import com.novaiptv.app.ui.theme.NovaError
import com.novaiptv.app.ui.theme.NovaSuccess
import com.novaiptv.app.ui.theme.NovaTextPrimary
import com.novaiptv.app.ui.theme.NovaTextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.Locale
import kotlin.math.abs

private val NeonCyan get() = nova(0xFF00F0FF)
private val NeonCyanSoft get() = nova(0xFF00C8E6)
private val DeepBgTop get() = nova(0xFF020813)
private val DeepBgMid get() = nova(0xFF061629)
private val DeepBgBottom get() = nova(0xFF030A16)
private val GlassCardBg get() = nova(0xCC06162A)
private val GlassBorder get() = nova(0x5500D2EC)
private val GoldStar get() = nova(0xFFFFD600)
private val LiveGreen get() = nova(0xFF22FF66)
private val DisconnectedRed get() = nova(0xFFFF5252)

private val BadgeColors get() = listOf(
    nova(0xFFC40000),
    nova(0xFF5327CC),
    nova(0xFF008E1C),
    nova(0xFF006EFF),
    nova(0xFF0097A7),
    nova(0xFFD84315)
)

private const val GROUP_ALL = ""

/** آخرین جای کاربر در لیست؛ بعد از برگشت از پلیر، همان دسته و کانال دوباره باز می‌شود. */
private object ListMemory {
    var group: String = GROUP_ALL
    var index: Int = 0
    var inChannels: Boolean = false
}
private const val GROUP_FAVORITES = "__nova_favorites__"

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
            reloadTrigger++
        }

        fun moveGroup(toStart: Boolean) {
            val order = visibleGroups.toMutableList()
            if (!order.remove(menuGroup)) return
            if (toStart) order.add(0, menuGroup) else order.add(menuGroup)
            editsStore.update(editPlaylistId) { current ->
                current.copy(groupOrder = order + current.groupOrder.filter { it !in order })
            }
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

        uiState = ChannelListUiState.Loading
        val shouldRefresh = forceRefresh
        forceRefresh = false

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

    val filteredChannels: List<Channel> = remember(uiState, selectedGroup, activeFavoriteUrls) {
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
            onMove = { move ->
                val list = filteredChannels.toMutableList()
                val from = list.indexOfFirst { it.url == menuChannel.url }
                if (from >= 0) {
                    val to = when (move) {
                        ChannelMove.UP -> from - 1
                        ChannelMove.DOWN -> from + 1
                        ChannelMove.FIRST -> 0
                        ChannelMove.LAST -> list.lastIndex
                    }.coerceIn(0, list.lastIndex)
                    list.add(to, list.removeAt(from))
                    val urls = list.flatMap { ch -> listOf(ch.url) + ch.variants.map { it.url } }.distinct()
                    ChannelEditsStore.of(context).update(editPlaylistId) {
                        it.copy(channelOrder = it.channelOrder + (selectedGroup to urls))
                    }
                    focusedChannelIndex = to
                    reloadTrigger++
                }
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
    val previewNowNext = remember(previewChannel, epgState, nowMs) {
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
                                    LazyColumn(
                                        state = channelListState,
                                        modifier = Modifier.fillMaxSize(),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                        contentPadding = PaddingValues(vertical = 4.dp, horizontal = 4.dp)
                                    ) {
                                        itemsIndexed(
                                            items = filteredChannels,
                                            key = { index, ch -> "${index}_${ch.url}_${ch.name}" }
                                        ) { index, channel ->
                                            val isFav = channel.isIn(activeFavoriteUrls)
                                            val isSelected = index == focusedChannelIndex
                                            val rowModifier = Modifier
                                                .then(if (index == 0) Modifier.focusRequester(firstChannelFocus) else Modifier)
                                                .then(if (index == resumeIndex) Modifier.focusRequester(resumeFocus) else Modifier)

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
                                                modifier = rowModifier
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

@Composable
private fun FloatingSidebar(
    isRtl: Boolean,
    liveFocus: FocusRequester,
    contentTarget: FocusRequester,
    onSideBack: (() -> Unit)?,
    onSearchClick: () -> Unit,
    onLiveClick: () -> Unit,
    onGuideClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onPowerClick: () -> Unit
) {
    val shape = RoundedCornerShape(26.dp)
    val items = listOf(
        Triple(Icons.Outlined.Search, false, onSearchClick),
        Triple(Icons.Outlined.Tv, true, onLiveClick),
        Triple(Icons.AutoMirrored.Outlined.FormatListBulleted, false, onGuideClick),
        Triple(Icons.Outlined.Settings, false, onSettingsClick),
        Triple(Icons.Outlined.PowerSettingsNew, false, onPowerClick)
    )

    Column(
        modifier = Modifier
            .width(66.dp)
            .fillMaxHeight()
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(nova(0xD9081B33), nova(0xD9040E1D))
                )
            )
            .border(1.2.dp, GlassBorder, shape)
            .padding(vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly
    ) {
        items.forEachIndexed { idx, (icon, isActive, onClick) ->
            SidebarIconItem(
                icon = icon,
                isActive = isActive,
                onClick = onClick,
                modifier = (if (idx == 1) Modifier.focusRequester(liveFocus) else Modifier)
                    .onPreviewKeyEvent { event ->
                        val towardContent = if (isRtl) Key.DirectionLeft else Key.DirectionRight
                        // If the target row is not composed (scrolled off, loading, empty list),
                        // requestFocus() throws; return false so default focus search handles the key.
                        val backSide = if (isRtl) Key.DirectionRight else Key.DirectionLeft
                        if (onSideBack != null && event.type == KeyEventType.KeyDown && event.key == backSide) {
                            onSideBack()
                            return@onPreviewKeyEvent true
                        }
                        event.type == KeyEventType.KeyDown && event.key == towardContent &&
                            runCatching { contentTarget.requestFocus() }.isSuccess
                    }
            )
        }
    }
}

@Composable
private fun SidebarIconItem(
    icon: ImageVector,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (isFocused) 1.15f else 1f, label = "sb_scale")

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        if (isActive || isFocused) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(4.dp)
                    .height(28.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(NeonCyan)
            )
        }
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isFocused || isActive) NeonCyan else NeonCyanSoft.copy(alpha = 0.78f),
            modifier = Modifier
                .size(28.dp)
                .scale(scale)
        )
    }
}

private data class CategoryEntry(val key: String, val label: String, val count: Int = 0)

private val RowShape = RoundedCornerShape(10.dp)
private val RowHighlightBrush get() = Brush.horizontalGradient(
    listOf(nova(0x5500D8F0), nova(0x3300A8CC))
)

/**
 * ظاهر یک‌دست برای ردیف دسته‌ها و کانال‌ها، بدون کاشی.
 * فقط ردیف فوکوس‌شده کادر و درخشش دارد؛ ردیف «جاری» (دستهٔ انتخاب‌شده یا کانال پیش‌نمایش)
 * فقط یک نوار باریک در ابتدای ردیف می‌گیرد، که در راست‌به‌چپ سمت راست می‌شود.
 */
private fun Modifier.flatListRow(highlighted: Boolean, current: Boolean = false): Modifier =
    this
        .drawBehind {
            if (highlighted) {
                val cr = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                floatArrayOf(0.22f, 0.14f, 0.07f).forEachIndexed { idx, a ->
                    drawRoundRect(
                        color = NeonCyan.copy(alpha = a),
                        cornerRadius = cr,
                        style = Stroke(width = ((idx + 1) * 5).dp.toPx())
                    )
                }
            } else {
                drawLine(
                    color = nova(0x14FFFFFF),
                    start = Offset(16.dp.toPx(), size.height),
                    end = Offset(size.width - 16.dp.toPx(), size.height),
                    strokeWidth = 1.dp.toPx()
                )
                if (current) {
                    val barW = 4.dp.toPx()
                    val barH = 24.dp.toPx()
                    val x = if (layoutDirection == LayoutDirection.Rtl) size.width - barW else 0f
                    drawRoundRect(
                        color = NeonCyan,
                        topLeft = Offset(x, (size.height - barH) / 2f),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                    )
                }
            }
        }
        .clip(RowShape)
        .then(
            if (highlighted) {
                Modifier
                    .background(RowHighlightBrush, RowShape)
                    .border(2.dp, NeonCyan, RowShape)
            } else {
                Modifier
            }
        )

/** لیست دسته‌ها: همه کانال‌ها، منتخب‌ها و بعد بقیهٔ دسته‌ها؛ سمت شروع صفحه (در فارسی راست). */
@Composable
private fun CategoryColumn(
    entries: List<CategoryEntry>,
    selectedKey: String,
    listState: LazyListState,
    selectedFocus: FocusRequester,
    startTarget: FocusRequester,
    onSelect: (String) -> Unit,
    onLongPress: (String) -> Unit,
    onRowFocused: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        state = listState,
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        contentPadding = PaddingValues(vertical = 4.dp, horizontal = 4.dp)
    ) {
        items(items = entries, key = { "cat_${it.key}" }) { entry ->
            val selected = entry.key == selectedKey
            val isSpecial = entry.key == GROUP_ALL || entry.key == GROUP_FAVORITES
            CategoryRow(
                text = entry.label,
                count = entry.count,
                selected = selected,
                onClick = { onSelect(entry.key) },
                onLongClick = if (isSpecial) null else ({ onLongPress(entry.key) }),
                modifier = (if (selected) Modifier.focusRequester(selectedFocus) else Modifier)
                    .focusProperties { start = startTarget }
                    .onFocusChanged { if (it.isFocused) onRowFocused() }
            )
        }
    }
}

@Composable
private fun CategoryRow(
    text: String,
    count: Int?,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val interaction = remember { MutableInteractionSource() }
    val isFocused by interaction.collectIsFocusedAsState()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .flatListRow(highlighted = isFocused, current = selected)
            .longOkPress(enabled = onLongClick != null) { onLongClick?.invoke() }
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall.copy(
                fontSize = 17.sp,
                fontWeight = if (selected || isFocused) FontWeight.Bold else FontWeight.Medium,
                textDirection = TextDirection.Content
            ),
            color = if (selected && !isFocused) NeonCyan else Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (count != null) {
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = LocaleFormatter.formatNumber(context, count),
                color = NovaTextSecondary,
                fontSize = 13.sp
            )
        }
    }
}

/** عنوان دستهٔ باز شده بالای لیست کانال‌ها. */
@Composable
private fun CategoryHeader(title: String, count: Int) {
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                textDirection = TextDirection.Content
            ),
            color = NeonCyan,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = LocaleFormatter.formatNumber(context, count),
            color = NovaTextSecondary,
            fontSize = 13.sp
        )
    }
}

/** وقتی دسته خالی است (مثلاً منتخب‌ها)، چپ و راست و OK هم برمی‌گردد به دسته‌ها. */
@Composable
private fun EmptyChannelsBox(
    text: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Box(
        modifier = modifier
            .focusRequester(focus)
            .focusable()
            .onKeyEvent { e ->
                if (e.type == KeyEventType.KeyDown &&
                    (e.key == Key.DirectionLeft || e.key == Key.DirectionRight ||
                        e.key == Key.DirectionCenter || e.key == Key.Enter)
                ) {
                    onBack()
                    true
                } else {
                    false
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleLarge,
            color = NovaTextSecondary,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun NeonChannelRow(
    numberText: String,
    channel: Channel,
    isSelected: Boolean,
    isFavorite: Boolean,
    onFocus: () -> Unit,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onLongPress: () -> Unit,
    onLeadingKey: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rowInteraction = remember { MutableInteractionSource() }
    val isRowFocused by rowInteraction.collectIsFocusedAsState()
    val highlighted = isRowFocused || isSelected

    val scale by animateFloatAsState(if (isRowFocused) 1.015f else 1f, label = "row_scale")
    val qualityTag = remember(channel) { detectQualityBadge(channel.variants.firstOrNull()?.label ?: channel.name) }
    val regionTag = remember(channel.group) { shortRegionOrGroup(channel.group) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .scale(scale)
            .flatListRow(highlighted = isRowFocused, current = isSelected)
            .onKeyEvent { e ->
                if (isRowFocused && e.type == KeyEventType.KeyDown &&
                    (e.key == Key.DirectionLeft || e.key == Key.DirectionRight)) {
                    onLeadingKey()
                    true
                } else {
                    false
                }
            }
            .onFocusChanged { if (it.isFocused) onFocus() }
            .longOkPress { onLongPress() }
            .clickable(
                interactionSource = rowInteraction,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = numberText,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Medium,
                fontSize = 16.sp
            ),
            color = if (highlighted) Color.White else NovaTextSecondary,
            modifier = Modifier.width(54.dp)
        )

        ChannelBadge(
            name = channel.name,
            logoUrl = channel.logo
        )

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = channel.name,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 16.sp,
                    textDirection = TextDirection.Content
                ),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (channel.variants.size > 1) {
                Text(
                    text = "${channel.variants.size} Quality",
                    color = if (highlighted) NeonCyan else NovaTextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1
                )
            }
        }

        if (qualityTag != null) {
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .border(
                        width = 1.2.dp,
                        color = if (highlighted) NeonCyan else NeonCyanSoft.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(6.dp)
                    )
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            ) {
                Text(
                    text = qualityTag,
                    color = if (highlighted) NeonCyan else NeonCyanSoft,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (isFavorite || highlighted) {
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                contentDescription = stringResource(
                    if (isFavorite) R.string.favorite_remove else R.string.favorite_add
                ),
                tint = if (isFavorite) GoldStar else NovaTextSecondary,
                modifier = Modifier
                    .size(22.dp)
                    .focusProperties { canFocus = false }
                    .clickable(onClick = onToggleFavorite)
            )
        } else if (regionTag != null) {
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = regionTag,
                color = NovaTextSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ChannelBadge(name: String, logoUrl: String) {
    val bgColor = remember(name) {
        BadgeColors[abs(name.hashCode()) % BadgeColors.size]
    }
    val initials = remember(name) {
        val parts = name.trim().split(" ").filter { it.isNotBlank() }
        when {
            parts.size >= 2 -> "${parts[0].first()}${parts[1].first()}".uppercase(Locale.US)
            name.length >= 2 -> name.take(2).uppercase(Locale.US)
            else -> name.take(1).uppercase(Locale.US)
        }
    }

    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor),
        contentAlignment = Alignment.Center
    ) {
        if (logoUrl.isNotBlank()) {
            AsyncImage(
                model = logoUrl,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = initials,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun RightPreviewAndEpgPane(
    channel: Channel?,
    nowNext: NowNext,
    nowMs: Long,
    isPersian: Boolean,
    onOpenFullscreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val previewShape = RoundedCornerShape(18.dp)
    val surface = remember { SurfaceView(context).apply { keepScreenOn = true } }
    val previewMuted = remember { PlayerSettings.previewMuted(context) }

    var isBuffering by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }
    var hasPreviewError by remember { mutableStateOf(false) }
    var bitrateMbps by remember { mutableFloatStateOf(0f) }

    // در پس‌زمینه پیش‌نمایش متوقف می‌شود تا استریم ادامه پیدا نکند.
    val lifecycleOwner = LocalLifecycleOwner.current
    var inForeground by remember { mutableStateOf(true) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                inForeground = false
                isPlaying = false
                isBuffering = false
                ExoEngine.stop()
            } else if (event == Lifecycle.Event.ON_START) {
                inForeground = true
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(surface) {
        ExoEngine.setSurface(context, surface)
        ExoEngine.setCallbacks(context, object : ExoCallbacks {
            override fun onPlaying() {
                isPlaying = true
                isBuffering = false
                hasPreviewError = false
            }

            override fun onBuffering(active: Boolean) {
                isBuffering = active
            }

            override fun onFailure(reason: PlayError) {
                isPlaying = false
                isBuffering = false
                hasPreviewError = true
            }

            override fun onVideoAspect(aspect: Float) = Unit
        })
        onDispose {
            ExoEngine.setCallbacks(context, null)
            ExoEngine.clearSurface(surface)
            ExoEngine.stop()
            ExoEngine.setVolume(1f)
            ExoEngine.setAudioFocus(context, true)
        }
    }

    val previewVariant = remember(channel) { channel?.let { ChannelMerger.previewVariant(it) } }
    val previewUrl = previewVariant?.url ?: channel?.url
    LaunchedEffect(previewUrl, inForeground) {
        if (!inForeground) return@LaunchedEffect
        val url = previewUrl
        isPlaying = false
        hasPreviewError = false
        if (url.isNullOrBlank()) {
            ExoEngine.stop()
            return@LaunchedEffect
        }
        isBuffering = true
        delay(450L)
        ExoEngine.setVolume(if (previewMuted) 0f else 1f)
        ExoEngine.setAudioFocus(context, !previewMuted)
        val started = ExoEngine.play(context, url)
        if (!started) {
            isBuffering = false
            hasPreviewError = true
        }
    }

    LaunchedEffect(isPlaying, channel?.url) {
        if (!isPlaying) {
            bitrateMbps = 0f
            return@LaunchedEffect
        }
        val uid = Process.myUid()
        var lastBytes = TrafficStats.getUidRxBytes(uid)
        var lastTime = System.currentTimeMillis()
        while (true) {
            delay(1500L)
            val nowBytes = TrafficStats.getUidRxBytes(uid)
            val nowTime = System.currentTimeMillis()
            val dtSec = ((nowTime - lastTime).coerceAtLeast(1L)) / 1000f
            if (lastBytes >= 0L && nowBytes >= lastBytes) {
                val mbps = ((nowBytes - lastBytes) * 8f) / (dtSec * 1_000_000f)
                bitrateMbps = mbps.coerceAtLeast(0f)
            }
            lastBytes = nowBytes
            lastTime = nowTime
        }
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(previewShape)
                .background(nova(0xFF040D1A))
                .border(1.8.dp, NeonCyanSoft.copy(alpha = 0.85f), previewShape)
                .clickable(onClick = onOpenFullscreen)
        ) {
            if (channel != null && !hasPreviewError) {
                AndroidView(
                    factory = { surface },
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (channel == null || hasPreviewError) {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LiveTv,
                        contentDescription = null,
                        tint = NeonCyanSoft,
                        modifier = Modifier.size(44.dp)
                    )
                    if (channel != null) {
                        Text(
                            text = channel.name,
                            color = NovaTextPrimary,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            } else if (isBuffering && !isPlaying) {
                CircularProgressIndicator(
                    color = NeonCyan,
                    strokeWidth = 3.dp,
                    modifier = Modifier
                        .size(34.dp)
                        .align(Alignment.Center)
                )
            }

            if (isPlaying) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                        .size(12.dp)
                        .shadow(8.dp, CircleShape, ambientColor = LiveGreen, spotColor = LiveGreen)
                        .clip(CircleShape)
                        .background(LiveGreen)
                )
            }
        }

        EpgInfoCard(
            channel = channel,
            qualityHint = previewVariant?.label.orEmpty(),
            showSpeed = remember { PlayerSettings.speedIndicator(context) },
            nowNext = nowNext,
            nowMs = nowMs,
            bitrateMbps = bitrateMbps,
            isPersian = isPersian,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        )
    }
}

@Composable
private fun EpgInfoCard(
    channel: Channel?,
    nowNext: NowNext,
    nowMs: Long,
    bitrateMbps: Float,
    isPersian: Boolean,
    modifier: Modifier = Modifier,
    qualityHint: String = "",
    showSpeed: Boolean = true
) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(18.dp)
    val quality = remember(channel?.name, qualityHint) {
        detectQualityBadge(qualityHint.ifBlank { channel?.name.orEmpty() }) ?: "HD"
    }
    val cur = nowNext.now
    val nxt = nowNext.next

    Column(
        modifier = modifier
            .clip(shape)
            .background(GlassCardBg)
            .border(1.5.dp, GlassBorder, shape)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (channel != null) "${channel.name}  •  $quality" else "—",
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleMedium.copy(
                    textDirection = TextDirection.Content
                ),
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            if (showSpeed) Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val speedLevel = if (bitrateMbps > 0.05f) {
                    SpeedRating.level(bitrateMbps, "${channel?.name.orEmpty()} $qualityHint")
                } else {
                    null
                }
                val speedTint = speedLevel?.let { speedColor(it) } ?: NeonCyan
                Icon(
                    imageVector = Icons.Outlined.Speed,
                    contentDescription = null,
                    tint = speedTint,
                    modifier = Modifier.size(20.dp)
                )
                val speedText = if (bitrateMbps > 0.05f) {
                    val num = String.format(Locale.US, "%.1f", bitrateMbps)
                    if (isPersian) "${EpgFormat.digits(context, num)} مگابیت" else "$num Mbps"
                } else {
                    if (isPersian) "پخش زنده" else "LIVE"
                }
                Text(
                    text = speedText,
                    color = if (speedLevel != null) speedTint else Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Text(
            text = cur?.title ?: stringResource(R.string.guide_no_program),
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.titleMedium.copy(
                textDirection = TextDirection.Content
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val totalMs = if (cur != null) (cur.stop - cur.start).coerceAtLeast(1L) else 1L
            val progress = if (cur != null) {
                ((nowMs - cur.start).toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }
            val remainMin = if (cur != null) {
                ((cur.stop - nowMs).coerceAtLeast(0L) / 60_000L).toInt()
            } else {
                0
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(nova(0xFF0E3958)),
                contentAlignment = Alignment.CenterStart
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(NeonCyan)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (cur != null) EpgFormat.clock(context, cur.start) else "--:--",
                    color = Color.White,
                    fontSize = 14.sp,
                    style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Ltr)
                )
                val remainText = if (cur != null) {
                    if (isPersian) "( ${LocaleFormatter.formatNumber(context, remainMin)} دقیقه )"
                    else "( $remainMin min )"
                } else {
                    ""
                }
                Text(
                    text = remainText,
                    color = NovaTextSecondary,
                    fontSize = 14.sp
                )
                Text(
                    text = if (cur != null) EpgFormat.clock(context, cur.stop) else "--:--",
                    color = Color.White,
                    fontSize = 14.sp,
                    style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Ltr)
                )
            }
        }

        HorizontalDivider(color = GlassBorder, thickness = 1.dp)

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            val nextLabel = stringResource(R.string.guide_next)
            Text(
                text = if (nxt != null) "$nextLabel: ${nxt.title}" else "$nextLabel: —",
                color = Color.White,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyLarge.copy(
                    textDirection = TextDirection.Content
                ),
                modifier = Modifier.fillMaxWidth()
            )
            if (nxt != null) {
                Text(
                    text = EpgFormat.range(context, nxt),
                    color = NovaTextSecondary,
                    fontSize = 13.sp,
                    style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Ltr)
                )
            }
        }
    }
}

@Composable
private fun BottomStatusFooter(
    ipAddress: String,
    isConnected: Boolean
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(color = GlassBorder, thickness = 1.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Language,
                contentDescription = null,
                tint = NeonCyanSoft,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = ipAddress,
                color = Color.White,
                fontSize = 14.sp,
                style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Ltr)
            )
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(16.dp)
                    .background(NeonCyanSoft.copy(alpha = 0.6f))
            )
            val statusColor = if (isConnected) NovaSuccess else DisconnectedRed
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(statusColor)
            )
            Text(
                text = stringResource(
                    if (isConnected) R.string.status_connected else R.string.status_disconnected
                ),
                color = statusColor,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

private fun qualityHintFor(rank: Int): String = when (rank) {
    4 -> "Ultra HD · 2160p"
    3 -> "Full HD · 1080p"
    2 -> "HD · 720p"
    else -> "SD"
}

private fun Channel.isIn(urls: Collection<String>): Boolean =
    url in urls || variants.any { it.url in urls }

private fun detectQualityBadge(name: String): String? {
    val upper = name.uppercase(Locale.US)
    return when {
        upper.contains("4K") || upper.contains("UHD") -> "4K"
        upper.contains("FHD") || upper.contains("1080") -> "FHD"
        upper.contains("HD") || upper.contains("720") -> "HD"
        else -> null
    }
}

private fun shortRegionOrGroup(group: String): String? {
    val trimmed = group.trim()
    if (trimmed.isEmpty()) return null
    return if (trimmed.length <= 4) trimmed.uppercase(Locale.US) else null
}

internal fun resolveLocalIpAddress(): String? {
    return runCatching {
        val interfaces = NetworkInterface.getNetworkInterfaces() ?: return null
        while (interfaces.hasMoreElements()) {
            val intf = interfaces.nextElement()
            if (!intf.isUp || intf.isLoopback) continue
            val addrs = intf.inetAddresses
            while (addrs.hasMoreElements()) {
                val addr = addrs.nextElement()
                if (!addr.isLoopbackAddress && addr is Inet4Address) {
                    return addr.hostAddress
                }
            }
        }
        null
    }.getOrNull()
}

@Composable
private fun rememberNetworkConnected(context: Context): Boolean {
    val cm = remember(context) {
        runCatching {
            context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        }.getOrNull()
    }
    var connected by remember(cm) {
        mutableStateOf(
            runCatching {
                val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
                caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
            }.getOrDefault(true)
        )
    }

    DisposableEffect(cm) {
        if (cm == null) {
            onDispose { }
        } else {
            val cb = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    connected = true
                }

                override fun onLost(network: Network) {
                    connected = false
                }
            }
            val registered = runCatching {
                cm.registerDefaultNetworkCallback(cb)
                true
            }.getOrDefault(false)
            onDispose {
                if (registered) runCatching { cm.unregisterNetworkCallback(cb) }
            }
        }
    }
    return connected
}
