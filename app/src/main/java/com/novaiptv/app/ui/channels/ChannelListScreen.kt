package com.novaiptv.app.ui.channels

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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.PlayArrow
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.novaiptv.app.data.ChannelRepository
import com.novaiptv.app.data.playlist.Playlist
import com.novaiptv.app.data.playlist.PlaylistRepository
import com.novaiptv.app.localization.LocaleFormatter
import com.novaiptv.app.ui.components.NovaPillButton
import com.novaiptv.app.ui.theme.NovaBackground
import com.novaiptv.app.ui.theme.NovaBackgroundElevated
import com.novaiptv.app.ui.theme.NovaError
import com.novaiptv.app.ui.theme.NovaTextPrimary
import com.novaiptv.app.ui.theme.NovaTextSecondary

private val NeonCyanAccent = Color(0xFF00E5FF)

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
    onChannelClick: (Channel) -> Unit,
    modifier: Modifier = Modifier,
    playlistRepository: PlaylistRepository? = null,
    channelRepository: ChannelRepository? = null
) {
    val context = LocalContext.current
    val playlistsRepo = playlistRepository ?: remember(context) {
        PlaylistRepository(context.applicationContext)
    }
    val channelsRepo = channelRepository ?: remember(context) {
        ChannelRepository(context.applicationContext)
    }

    val playlists by playlistsRepo.playlists.collectAsState()
    val activeId by playlistsRepo.activeId.collectAsState()
    val isLoaded by playlistsRepo.isLoaded.collectAsState()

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

    var uiState by remember { mutableStateOf<ChannelListUiState>(ChannelListUiState.Loading) }
    var reloadTrigger by remember { mutableIntStateOf(0) }
    var forceRefresh by remember { mutableStateOf(false) }
    var selectedGroup by rememberSaveable { mutableStateOf("") }

    val backFocus = remember { FocusRequester() }
    val actionFocus = remember { FocusRequester() }
    val allGroupFocus = remember { FocusRequester() }
    val firstChannelFocus = remember { FocusRequester() }
    var requestedContentFocusKey by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(playlistsRepo) {
        if (!playlistsRepo.isLoaded.value) {
            playlistsRepo.load()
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
                if (selectedGroup.isNotEmpty() && selectedGroup !in groups) {
                    selectedGroup = ""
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

    val filteredChannels: List<Channel> = remember(uiState, selectedGroup) {
        val loaded = uiState as? ChannelListUiState.Loaded
        when {
            loaded == null -> emptyList<Channel>()
            selectedGroup.isEmpty() -> loaded.channels
            else -> loaded.channels.filter { it.group == selectedGroup }
        }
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
                        state.groups.isNotEmpty() -> allGroupFocus
                        filteredChannels.isNotEmpty() -> firstChannelFocus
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
                    if (state.groups.isNotEmpty()) {
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(vertical = 4.dp)
                        ) {
                            item(key = "group_all") {
                                GroupFilterChip(
                                    text = stringResource(R.string.channels_group_all),
                                    selected = selectedGroup.isEmpty(),
                                    onClick = { selectedGroup = "" },
                                    modifier = Modifier
                                        .focusRequester(allGroupFocus)
                                        .focusProperties {
                                            up = backFocus
                                            if (filteredChannels.isNotEmpty()) {
                                                down = firstChannelFocus
                                            }
                                        }
                                )
                            }
                            items(
                                items = state.groups,
                                key = { "group_$it" }
                            ) { group ->
                                GroupFilterChip(
                                    text = group,
                                    selected = selectedGroup == group,
                                    onClick = { selectedGroup = group },
                                    modifier = Modifier.focusProperties {
                                        up = backFocus
                                        if (filteredChannels.isNotEmpty()) {
                                            down = firstChannelFocus
                                        }
                                    }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                    }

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
                                val itemModifier = if (index == 0) {
                                    Modifier
                                        .focusRequester(firstChannelFocus)
                                        .focusProperties {
                                            up = if (state.groups.isNotEmpty()) {
                                                allGroupFocus
                                            } else {
                                                backFocus
                                            }
                                        }
                                } else {
                                    Modifier
                                }

                                ChannelRowItem(
                                    indexText = LocaleFormatter.formatNumber(context, index + 1),
                                    channel = channel,
                                    onClick = { onChannelClick(channel) },
                                    modifier = itemModifier
                                )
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
    modifier: Modifier = Modifier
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
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(14.dp)

    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.015f else 1f,
        label = "channel_row_scale"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isFocused) NeonCyanAccent else NovaTextSecondary.copy(alpha = 0.22f),
        label = "channel_row_border"
    )
    val containerColor by animateColorAsState(
        targetValue = if (isFocused) {
            NeonCyanAccent.copy(alpha = 0.14f)
        } else {
            NovaBackgroundElevated.copy(alpha = 0.60f)
        },
        label = "channel_row_bg"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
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
                width = if (isFocused) 2.dp else 1.dp,
                color = borderColor,
                shape = shape
            )
            .clickable(
                interactionSource = interactionSource,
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
            color = if (isFocused) NeonCyanAccent else NovaTextSecondary,
            modifier = Modifier.width(54.dp)
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = channel.name,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = if (isFocused) FontWeight.Bold else FontWeight.SemiBold
                ),
                color = NovaTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (channel.group.isNotEmpty()) {
                Text(
                    text = channel.group,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isFocused) NeonCyanAccent.copy(alpha = 0.9f) else NovaTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Icon(
            imageVector = Icons.Outlined.PlayArrow,
            contentDescription = null,
            tint = if (isFocused) NeonCyanAccent else NovaTextSecondary,
            modifier = Modifier.size(26.dp)
        )
    }
}
