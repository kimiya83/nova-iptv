package com.novaiptv.app.ui.channels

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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.novaiptv.app.R
import com.novaiptv.app.data.Channel
import com.novaiptv.app.data.ChannelErrorType
import com.novaiptv.app.data.ChannelEditsStore
import com.novaiptv.app.data.ChannelRepository
import com.novaiptv.app.data.playlist.Playlist
import com.novaiptv.app.data.playlist.PlaylistRepository
import com.novaiptv.app.data.user.UserDataRepository
import com.novaiptv.app.localization.LocaleFormatter
import com.novaiptv.app.ui.components.ChoiceOption
import com.novaiptv.app.ui.components.NovaChoiceDialog
import com.novaiptv.app.ui.components.NovaPillButton
import com.novaiptv.app.ui.components.engineOptions
import com.novaiptv.app.ui.components.longOkPress
import com.novaiptv.app.ui.components.parseBackend
import com.novaiptv.app.ui.theme.NovaBackground
import com.novaiptv.app.ui.theme.NovaBackgroundElevated
import com.novaiptv.app.ui.theme.NovaError
import com.novaiptv.app.ui.theme.NovaTextPrimary
import com.novaiptv.app.ui.theme.NovaTextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val NeonCyanAccent = Color(0xFF00E5FF)
private const val GROUP_ALL = ""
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

/**
 * [onChannelClick] لیست کانال‌های نمایش‌داده‌شده (بعد از فیلتر گروه/علاقه‌مندی)
 * و اندیس کانال انتخاب‌شده را می‌دهد تا پلیر بتواند کانال بعدی/قبلی را پخش کند.
 */
@Composable
fun ChannelListScreen(
    onBackClick: () -> Unit,
    onAddPlaylistClick: () -> Unit,
    onChannelClick: (List<Channel>, Int) -> Unit,
    modifier: Modifier = Modifier,
    playlistRepository: PlaylistRepository? = null,
    channelRepository: ChannelRepository? = null,
    userDataRepository: UserDataRepository? = null
) {
    val context = LocalContext.current
    val playlistsRepo = playlistRepository ?: remember(context) {
        PlaylistRepository(context.applicationContext)
    }
    val channelsRepo = channelRepository ?: remember(context) {
        ChannelRepository(context.applicationContext)
    }
    val userRepo = userDataRepository ?: remember(context) {
        UserDataRepository(context.applicationContext)
    }
    val coroutineScope = rememberCoroutineScope()

    val playlists by playlistsRepo.playlists.collectAsState()
    val activeId by playlistsRepo.activeId.collectAsState()
    val isLoaded by playlistsRepo.isLoaded.collectAsState()
    val favorites by userRepo.favorites.collectAsState()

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
    var selectedGroup by rememberSaveable { mutableStateOf(GROUP_ALL) }
    var groupMenu by remember { mutableStateOf<String?>(null) }
    var engineMenuGroup by remember { mutableStateOf<String?>(null) }

    val backFocus = remember { FocusRequester() }
    val actionFocus = remember { FocusRequester() }
    val allGroupFocus = remember { FocusRequester() }
    val firstChannelFocus = remember { FocusRequester() }
    // اگر آیتم مقصد از لیست lazy حذف شده باشد، فوکوس نباید به آن اشاره کند
    var allGroupChipAttached by remember { mutableStateOf(false) }
    var firstChannelAttached by remember { mutableStateOf(false) }
    // با انتخاب یک دسته، فوکوس به کانال‌های همان دسته می‌رود
    var enterChannelsTrigger by remember { mutableIntStateOf(0) }
    LaunchedEffect(enterChannelsTrigger) {
        if (enterChannelsTrigger > 0) {
            delay(120)
            runCatching { firstChannelFocus.requestFocus() }
        }
    }
    var requestedContentFocusKey by remember { mutableStateOf<String?>(null) }

    // منوی دسته: نگه‌داشتن OK (یا دکمه Menu ریموت) روی نام دسته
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

        val menuOptions = buildList {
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
            onDismiss = { engineMenuGroup = null },
        )
    }

    LaunchedEffect(playlistsRepo) {
        if (!playlistsRepo.isLoaded.value) {
            playlistsRepo.load()
        }
    }

    LaunchedEffect(userRepo) {
        if (!userRepo.isLoaded.value) {
            userRepo.load()
        }
    }

    LaunchedEffect(activeFavoriteUrls, selectedGroup) {
        if (selectedGroup == GROUP_FAVORITES && activeFavoriteUrls.isEmpty()) {
            selectedGroup = GROUP_ALL
        }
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
                uiState = ChannelListUiState.Loaded(
                    playlist = targetPlaylist,
                    channels = result.channels,
                    groups = groups
                )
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

    LaunchedEffect(uiState) {
        when (val state = uiState) {
            ChannelListUiState.Loading -> Unit
            ChannelListUiState.NoPlaylist -> runCatching { actionFocus.requestFocus() }
            is ChannelListUiState.Error -> runCatching { actionFocus.requestFocus() }
            is ChannelListUiState.Loaded -> {
                val key = "${state.playlist.id}_${state.channels.size}"
                if (requestedContentFocusKey != key) {
                    requestedContentFocusKey = key
                    runCatching { firstChannelFocus.requestFocus() }
                }
            }
        }
    }

    val headerTitle = when (val state = uiState) {
        is ChannelListUiState.Loaded -> state.playlist.name
        is ChannelListUiState.Error -> state.playlist.name
        else -> activePlaylist?.name ?: stringResource(R.string.tile_live_stream)
    }

    val filteredChannels: List<Channel> = remember(uiState, selectedGroup, activeFavoriteUrls) {
        val loaded = uiState as? ChannelListUiState.Loaded
        when {
            loaded == null -> emptyList()
            selectedGroup == GROUP_ALL -> loaded.channels
            selectedGroup == GROUP_FAVORITES ->
                loaded.channels.filter { it.url in activeFavoriteUrls }
            else -> loaded.channels.filter { it.group == selectedGroup }
        }
    }

    val hasFavoriteChip = remember(uiState, activeFavoriteUrls) {
        val loaded = uiState as? ChannelListUiState.Loaded
        loaded != null && loaded.channels.any { it.url in activeFavoriteUrls }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        NovaBackground,
                        NovaBackgroundElevated,
                        NovaBackground
                    )
                )
            )
            .safeDrawingPadding()
            .padding(horizontal = 40.dp, vertical = 24.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val downTargetFromBack = when (val state = uiState) {
                    is ChannelListUiState.NoPlaylist,
                    is ChannelListUiState.Error -> actionFocus
                    is ChannelListUiState.Loaded -> when {
                        (state.groups.isNotEmpty() || hasFavoriteChip) && allGroupChipAttached -> allGroupFocus
                        filteredChannels.isNotEmpty() && firstChannelAttached -> firstChannelFocus
                        else -> backFocus
                    }
                    ChannelListUiState.Loading -> backFocus
                }

                NovaPillButton(
                    icon = Icons.AutoMirrored.Outlined.ArrowBack,
                    text = stringResource(R.string.settings_back),
                    onClick = onBackClick,
                    modifier = Modifier
                        .focusRequester(backFocus)
                        .focusProperties {
                            up = backFocus
                            down = downTargetFromBack
                        }
                )

                Spacer(modifier = Modifier.width(20.dp))

                Text(
                    text = headerTitle,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = NovaTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                if (uiState is ChannelListUiState.Loaded) {
                    val countText = LocaleFormatter.formatNumber(context, filteredChannels.size)
                    Text(
                        text = stringResource(R.string.channels_count, countText),
                        style = MaterialTheme.typography.titleSmall,
                        color = NovaTextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            when (val state = uiState) {
                ChannelListUiState.Loading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            CircularProgressIndicator(
                                color = NeonCyanAccent,
                                strokeWidth = 3.dp
                            )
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
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(20.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LiveTv,
                                contentDescription = null,
                                tint = NeonCyanAccent,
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
                                modifier = Modifier
                                    .focusRequester(actionFocus)
                                    .focusProperties {
                                        up = backFocus
                                        down = actionFocus
                                    }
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
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ErrorOutline,
                                contentDescription = null,
                                tint = NovaError,
                                modifier = Modifier.size(56.dp)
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
                                modifier = Modifier
                                    .focusRequester(actionFocus)
                                    .focusProperties {
                                        up = backFocus
                                        down = actionFocus
                                    }
                            )
                        }
                    }
                }

                is ChannelListUiState.Loaded -> {
                    val showGroupBar = state.groups.isNotEmpty() || hasFavoriteChip
                    // Row در حالت RTL (فارسی) لیست دسته‌ها را سمت راست و در انگلیسی سمت چپ می‌گذارد
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        if (showGroupBar) {
                            LazyColumn(
                                modifier = Modifier.width(260.dp).fillMaxHeight(),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(vertical = 4.dp)
                            ) {
                                item(key = "group_all") {
                                    DisposableEffect(Unit) {
                                        allGroupChipAttached = true
                                        onDispose { allGroupChipAttached = false }
                                    }
                                    GroupFilterChip(
                                        text = stringResource(R.string.channels_group_all),
                                        selected = selectedGroup == GROUP_ALL,
                                        onClick = { selectedGroup = GROUP_ALL; enterChannelsTrigger++ },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .focusRequester(allGroupFocus)
                                            .focusProperties {
                                                up = backFocus
                                                if (filteredChannels.isNotEmpty() && firstChannelAttached) {
                                                    end = firstChannelFocus
                                                }
                                            }
                                    )
                                }
                                if (hasFavoriteChip) {
                                    item(key = "group_favorites") {
                                        GroupFilterChip(
                                    text = stringResource(R.string.channels_group_favorites),
                                    selected = selectedGroup == GROUP_FAVORITES,
                                    onClick = { selectedGroup = GROUP_FAVORITES; enterChannelsTrigger++ },
                                    modifier = Modifier.fillMaxWidth().focusProperties {
                                        up = backFocus
                                        if (filteredChannels.isNotEmpty() && firstChannelAttached) {
                                            end = firstChannelFocus
                                        }
                                    }
                                )
                                    }
                                }
                                items(
                                    items = state.groups,
                                    key = { "group_$it" }
                                ) { group ->
                                    GroupFilterChip(
                                        text = group,
                                        selected = selectedGroup == group,
                                        onClick = { selectedGroup = group; enterChannelsTrigger++ },
                                        onLongClick = { groupMenu = group },
                                        modifier = Modifier.fillMaxWidth().focusProperties {
                                            if (filteredChannels.isNotEmpty() && firstChannelAttached) {
                                                end = firstChannelFocus
                                            }
                                        }
                                    )
                                }
                            }
                        }
                        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    if (filteredChannels.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.channels_empty_list),
                                style = MaterialTheme.typography.titleLarge,
                                color = NovaTextSecondary
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(vertical = 6.dp)
                        ) {
                            itemsIndexed(
                                items = filteredChannels,
                                key = { index, channel -> "${index}_${channel.url}_${channel.name}" }
                            ) { index, channel ->
                                val isFav = channel.url in activeFavoriteUrls
                                if (index == 0) {
                                    DisposableEffect(Unit) {
                                        firstChannelAttached = true
                                        onDispose { firstChannelAttached = false }
                                    }
                                }
                                val rowModifier = if (index == 0) {
                                    Modifier
                                        .focusRequester(firstChannelFocus)
                                        .focusProperties {
                                            up = backFocus
                                        }
                                } else {
                                    Modifier
                                }
                                val starModifier = if (index == 0) {
                                    Modifier.focusProperties {
                                        up = backFocus
                                    }
                                } else {
                                    Modifier
                                }

                                ChannelRowItem(
                                    indexText = LocaleFormatter.formatNumber(context, index + 1),
                                    channel = channel,
                                    isFavorite = isFav,
                                    onClick = { onChannelClick(filteredChannels, index) },
                                    onToggleFavorite = {
                                        coroutineScope.launch {
                                            val added = userRepo.toggleFavorite(
                                                state.playlist.id,
                                                channel
                                            )
                                            Toast.makeText(
                                                context,
                                                context.getString(
                                                    if (added) {
                                                        R.string.favorite_added
                                                    } else {
                                                        R.string.favorite_removed
                                                    }
                                                ),
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    },
                                    rowModifier = rowModifier,
                                    starModifier = starModifier
                                )
                            }
                        }
                    }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupFilterChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(50)

    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.05f else 1f,
        label = "group_chip_scale"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isFocused || selected -> NeonCyanAccent
            else -> NovaTextSecondary.copy(alpha = 0.35f)
        },
        label = "group_chip_border"
    )
    val containerColor by animateColorAsState(
        targetValue = when {
            selected && isFocused -> NeonCyanAccent.copy(alpha = 0.28f)
            selected -> NeonCyanAccent.copy(alpha = 0.18f)
            isFocused -> NovaBackgroundElevated
            else -> NovaBackgroundElevated.copy(alpha = 0.55f)
        },
        label = "group_chip_container"
    )

    Box(
        modifier = modifier
            .scale(scale)
            .shadow(
                elevation = if (isFocused) 12.dp else 0.dp,
                shape = shape,
                ambientColor = NeonCyanAccent,
                spotColor = NeonCyanAccent
            )
            .clip(shape)
            .background(color = containerColor, shape = shape)
            .border(
                width = if (isFocused || selected) 2.dp else 1.dp,
                color = borderColor,
                shape = shape
            )
            .longOkPress(enabled = onLongClick != null) { onLongClick?.invoke() }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
            .padding(horizontal = 18.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = if (selected || isFocused) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected || isFocused) NeonCyanAccent else NovaTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ChannelRowItem(
    indexText: String,
    channel: Channel,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    rowModifier: Modifier = Modifier,
    starModifier: Modifier = Modifier
) {
    val rowInteractionSource = remember { MutableInteractionSource() }
    val isRowFocused by rowInteractionSource.collectIsFocusedAsState()
    val rowShape = RoundedCornerShape(14.dp)

    val rowScale by animateFloatAsState(
        targetValue = if (isRowFocused) 1.015f else 1f,
        label = "channel_row_scale"
    )
    val rowBorderColor by animateColorAsState(
        targetValue = if (isRowFocused) NeonCyanAccent else NovaTextSecondary.copy(alpha = 0.22f),
        label = "channel_row_border"
    )
    val rowContainerColor by animateColorAsState(
        targetValue = if (isRowFocused) {
            NeonCyanAccent.copy(alpha = 0.14f)
        } else {
            NovaBackgroundElevated.copy(alpha = 0.60f)
        },
        label = "channel_row_bg"
    )

    val starInteractionSource = remember { MutableInteractionSource() }
    val isStarFocused by starInteractionSource.collectIsFocusedAsState()
    val starShape = RoundedCornerShape(14.dp)

    val starScale by animateFloatAsState(
        targetValue = if (isStarFocused) 1.08f else 1f,
        label = "channel_star_scale"
    )
    val starBorderColor by animateColorAsState(
        targetValue = when {
            isStarFocused -> NeonCyanAccent
            isFavorite -> NeonCyanAccent.copy(alpha = 0.45f)
            else -> NovaTextSecondary.copy(alpha = 0.22f)
        },
        label = "channel_star_border"
    )
    val starContainerColor by animateColorAsState(
        targetValue = when {
            isStarFocused -> NeonCyanAccent.copy(alpha = 0.18f)
            else -> NovaBackgroundElevated.copy(alpha = 0.60f)
        },
        label = "channel_star_bg"
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = rowModifier
                .weight(1f)
                .scale(rowScale)
                .shadow(
                    elevation = if (isRowFocused) 12.dp else 0.dp,
                    shape = rowShape,
                    ambientColor = NeonCyanAccent,
                    spotColor = NeonCyanAccent
                )
                .clip(rowShape)
                .background(color = rowContainerColor, shape = rowShape)
                .border(
                    width = if (isRowFocused) 2.dp else 1.dp,
                    color = rowBorderColor,
                    shape = rowShape
                )
                .clickable(
                    interactionSource = rowInteractionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = onClick
                )
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = indexText,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = if (isRowFocused) NeonCyanAccent else NovaTextSecondary,
                modifier = Modifier.width(54.dp)
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = channel.name,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = if (isRowFocused) FontWeight.Bold else FontWeight.SemiBold
                    ),
                    color = NovaTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (channel.group.isNotEmpty()) {
                    Text(
                        text = channel.group,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isRowFocused) {
                            NeonCyanAccent.copy(alpha = 0.9f)
                        } else {
                            NovaTextSecondary
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Icon(
                imageVector = Icons.Outlined.PlayArrow,
                contentDescription = null,
                tint = if (isRowFocused) NeonCyanAccent else NovaTextSecondary,
                modifier = Modifier.size(26.dp)
            )
        }

        Box(
            modifier = starModifier
                .size(54.dp)
                .scale(starScale)
                .shadow(
                    elevation = if (isStarFocused) 12.dp else 0.dp,
                    shape = starShape,
                    ambientColor = NeonCyanAccent,
                    spotColor = NeonCyanAccent
                )
                .clip(starShape)
                .background(color = starContainerColor, shape = starShape)
                .border(
                    width = if (isStarFocused) 2.dp else 1.dp,
                    color = starBorderColor,
                    shape = starShape
                )
                .clickable(
                    interactionSource = starInteractionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = onToggleFavorite
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                contentDescription = stringResource(
                    if (isFavorite) R.string.favorite_remove else R.string.favorite_add
                ),
                tint = if (isFavorite || isStarFocused) NeonCyanAccent else NovaTextSecondary,
                modifier = Modifier.size(26.dp)
            )
        }
    }
}
