package com.novaiptv.app.ui.search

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.novaiptv.app.R
import com.novaiptv.app.data.Channel
import com.novaiptv.app.data.ChannelErrorType
import com.novaiptv.app.data.ChannelRepository
import com.novaiptv.app.data.playlist.Playlist
import com.novaiptv.app.data.playlist.PlaylistRepository
import com.novaiptv.app.data.user.UserDataRepository
import com.novaiptv.app.localization.LocaleFormatter
import com.novaiptv.app.ui.components.NovaPillButton
import com.novaiptv.app.ui.theme.NovaBackground
import com.novaiptv.app.ui.theme.NovaBackgroundElevated
import com.novaiptv.app.ui.theme.NovaError
import com.novaiptv.app.ui.theme.NovaIptvTheme
import com.novaiptv.app.ui.theme.NovaTextPrimary
import com.novaiptv.app.ui.theme.NovaTextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val NeonCyanAccent = Color(0xFF00E5FF)
private const val SEARCH_DEBOUNCE_MS = 250L
private const val MAX_SEARCH_RESULTS = 200

sealed interface SearchUiState {
    data object Loading : SearchUiState
    data object NoPlaylist : SearchUiState
    data class Error(
        val playlistName: String,
        val type: ChannelErrorType,
        val httpCode: Int?
    ) : SearchUiState

    data class Loaded(
        val playlistId: String,
        val playlistName: String,
        val channels: List<Channel>
    ) : SearchUiState
}

private data class NormalizedChannel(
    val channel: Channel,
    val normalizedName: String,
    val normalizedGroup: String
)

private fun normalizeSearchText(input: String): String {
    if (input.isEmpty()) return ""
    val sb = StringBuilder(input.length)
    for (ch in input) {
        when (ch) {
            '\u064A', '\u0649' -> sb.append('\u06CC')
            '\u0643' -> sb.append('\u06A9')
            '\u200C', '\u0640' -> Unit
            in '\u064B'..'\u065F', '\u0670', in '\u06D6'..'\u06ED' -> Unit
            in '\u06F0'..'\u06F9' -> sb.append(('0'.code + (ch.code - '\u06F0'.code)).toChar())
            in '\u0660'..'\u0669' -> sb.append(('0'.code + (ch.code - '\u0660'.code)).toChar())
            else -> sb.append(ch.lowercaseChar())
        }
    }
    return sb.toString()
}

@Composable
fun SearchScreen(
    onBackClick: () -> Unit,
    onAddPlaylistClick: () -> Unit,
    onChannelClick: (String, Channel) -> Unit,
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

    var uiState by remember { mutableStateOf<SearchUiState>(SearchUiState.Loading) }
    var reloadTrigger by remember { mutableIntStateOf(0) }
    var forceRefresh by remember { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var indexedChannels by remember { mutableStateOf<List<NormalizedChannel>>(emptyList()) }
    var searchResults by remember { mutableStateOf<List<Channel>>(emptyList()) }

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

    LaunchedEffect(isLoaded, activePlaylistSourceKey, reloadTrigger) {
        if (!isLoaded) {
            uiState = SearchUiState.Loading
            return@LaunchedEffect
        }

        val targetPlaylist: Playlist? = activePlaylist
        if (targetPlaylist == null) {
            indexedChannels = emptyList()
            uiState = SearchUiState.NoPlaylist
            return@LaunchedEffect
        }

        uiState = SearchUiState.Loading
        val shouldRefresh = forceRefresh
        forceRefresh = false

        when (val result = channelsRepo.fetchChannels(targetPlaylist, forceRefresh = shouldRefresh)) {
            is ChannelRepository.Result.Success -> {
                indexedChannels = withContext(Dispatchers.Default) {
                    result.channels.map { ch ->
                        NormalizedChannel(
                            channel = ch,
                            normalizedName = normalizeSearchText(ch.name),
                            normalizedGroup = normalizeSearchText(ch.group)
                        )
                    }
                }
                uiState = SearchUiState.Loaded(
                    playlistId = targetPlaylist.id,
                    playlistName = targetPlaylist.name,
                    channels = result.channels
                )
            }
            is ChannelRepository.Result.Error -> {
                indexedChannels = emptyList()
                uiState = SearchUiState.Error(
                    playlistName = targetPlaylist.name,
                    type = result.type,
                    httpCode = result.httpCode
                )
            }
        }
    }

    LaunchedEffect(query, indexedChannels) {
        if (query.isBlank()) {
            searchResults = emptyList()
            return@LaunchedEffect
        }
        delay(SEARCH_DEBOUNCE_MS)
        val filtered = withContext(Dispatchers.Default) {
            val normalizedQuery = normalizeSearchText(query).trim()
            if (normalizedQuery.isEmpty()) {
                emptyList()
            } else {
                val matches = ArrayList<Channel>(MAX_SEARCH_RESULTS)
                for (item in indexedChannels) {
                    if (item.normalizedName.contains(normalizedQuery) ||
                        item.normalizedGroup.contains(normalizedQuery)
                    ) {
                        matches.add(item.channel)
                        if (matches.size >= MAX_SEARCH_RESULTS) break
                    }
                }
                matches
            }
        }
        searchResults = filtered
    }

    SearchScreenContent(
        uiState = uiState,
        query = query,
        results = searchResults,
        favoriteUrls = activeFavoriteUrls,
        onQueryChange = { query = it },
        onBackClick = onBackClick,
        onAddPlaylistClick = onAddPlaylistClick,
        onRetryClick = {
            forceRefresh = true
            reloadTrigger++
        },
        onChannelClick = { channel ->
            val pid = (uiState as? SearchUiState.Loaded)?.playlistId
                ?: activePlaylist?.id.orEmpty()
            onChannelClick(pid, channel)
        },
        onToggleFavorite = { channel ->
            val pid = (uiState as? SearchUiState.Loaded)?.playlistId
                ?: activePlaylist?.id.orEmpty()
            if (pid.isNotEmpty()) {
                coroutineScope.launch {
                    val added = userRepo.toggleFavorite(pid, channel)
                    Toast.makeText(
                        context,
                        context.getString(
                            if (added) R.string.favorite_added else R.string.favorite_removed
                        ),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        },
        modifier = modifier
    )
}

@Composable
fun SearchScreenContent(
    uiState: SearchUiState,
    query: String,
    results: List<Channel>,
    favoriteUrls: Set<String>,
    onQueryChange: (String) -> Unit,
    onBackClick: () -> Unit,
    onAddPlaylistClick: () -> Unit,
    onRetryClick: () -> Unit,
    onChannelClick: (Channel) -> Unit,
    onToggleFavorite: (Channel) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val backFocus = remember { FocusRequester() }
    val actionFocus = remember { FocusRequester() }
    val searchFieldFocus = remember { FocusRequester() }
    val firstResultFocus = remember { FocusRequester() }
    var requestedLoadedFocus by remember { mutableStateOf(false) }

    LaunchedEffect(uiState) {
        when (uiState) {
            SearchUiState.Loading -> Unit
            SearchUiState.NoPlaylist,
            is SearchUiState.Error -> {
                requestedLoadedFocus = false
                runCatching { actionFocus.requestFocus() }
            }
            is SearchUiState.Loaded -> {
                if (!requestedLoadedFocus) {
                    requestedLoadedFocus = true
                    runCatching { searchFieldFocus.requestFocus() }
                }
            }
        }
    }

    val fieldInteractionSource = remember { MutableInteractionSource() }
    val isFieldFocused by fieldInteractionSource.collectIsFocusedAsState()
    val hasResults = query.isNotBlank() && results.isNotEmpty()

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
            .imePadding()
            .padding(horizontal = 40.dp, vertical = 24.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val backDownTarget = when (uiState) {
                    SearchUiState.NoPlaylist,
                    is SearchUiState.Error -> actionFocus
                    is SearchUiState.Loaded -> searchFieldFocus
                    SearchUiState.Loading -> backFocus
                }

                NovaPillButton(
                    icon = Icons.AutoMirrored.Outlined.ArrowBack,
                    text = stringResource(R.string.settings_back),
                    onClick = onBackClick,
                    modifier = Modifier
                        .focusRequester(backFocus)
                        .focusProperties {
                            up = backFocus
                            down = backDownTarget
                        }
                )

                Spacer(modifier = Modifier.width(20.dp))

                Text(
                    text = stringResource(R.string.search_title),
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = NovaTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                if (uiState is SearchUiState.Loaded && query.isNotBlank()) {
                    val countText = LocaleFormatter.formatNumber(context, results.size)
                    Text(
                        text = stringResource(R.string.search_results_count, countText),
                        style = MaterialTheme.typography.titleSmall,
                        color = NovaTextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            when (uiState) {
                SearchUiState.Loading -> {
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

                SearchUiState.NoPlaylist -> {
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

                is SearchUiState.Error -> {
                    val localizedErrorMessage = when (uiState.type) {
                        ChannelErrorType.NO_INTERNET_OR_DNS ->
                            stringResource(R.string.error_no_internet_dns)
                        ChannelErrorType.TIMEOUT ->
                            stringResource(R.string.error_timeout)
                        ChannelErrorType.HTTP_ERROR ->
                            stringResource(R.string.error_http_code, uiState.httpCode ?: 0)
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
                                onClick = onRetryClick,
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

                is SearchUiState.Loaded -> {
                    val fieldShape = RoundedCornerShape(14.dp)
                    OutlinedTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        interactionSource = fieldInteractionSource,
                        textStyle = MaterialTheme.typography.titleMedium.copy(
                            color = NovaTextPrimary,
                            textDirection = TextDirection.Content
                        ),
                        placeholder = {
                            Text(
                                text = stringResource(R.string.search_hint),
                                style = MaterialTheme.typography.titleMedium,
                                color = NovaTextSecondary
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = null,
                                tint = if (isFieldFocused) NeonCyanAccent else NovaTextSecondary
                            )
                        },
                        shape = fieldShape,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonCyanAccent,
                            unfocusedBorderColor = NovaTextSecondary.copy(alpha = 0.45f),
                            focusedContainerColor = NovaBackgroundElevated.copy(alpha = 0.85f),
                            unfocusedContainerColor = NovaBackgroundElevated.copy(alpha = 0.55f),
                            cursorColor = NeonCyanAccent,
                            focusedTextColor = NovaTextPrimary,
                            unfocusedTextColor = NovaTextPrimary
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                keyboardController?.hide()
                                if (hasResults) {
                                    runCatching { firstResultFocus.requestFocus() }
                                }
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .shadow(
                                elevation = if (isFieldFocused) 12.dp else 0.dp,
                                shape = fieldShape,
                                ambientColor = NeonCyanAccent,
                                spotColor = NeonCyanAccent
                            )
                            .focusRequester(searchFieldFocus)
                            .focusProperties {
                                up = backFocus
                                if (hasResults) {
                                    down = firstResultFocus
                                }
                            }
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    when {
                        query.isBlank() -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stringResource(R.string.search_prompt),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = NovaTextSecondary,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        results.isEmpty() -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stringResource(R.string.search_no_results),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = NovaTextSecondary,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        else -> {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(vertical = 6.dp)
                            ) {
                                itemsIndexed(
                                    items = results,
                                    key = { index, channel -> "${index}_${channel.url}_${channel.name}" }
                                ) { index, channel ->
                                    val isFav = channel.url in favoriteUrls
                                    val rowModifier = if (index == 0) {
                                        Modifier
                                            .focusRequester(firstResultFocus)
                                            .focusProperties { up = searchFieldFocus }
                                    } else {
                                        Modifier
                                    }
                                    val starModifier = if (index == 0) {
                                        Modifier.focusProperties { up = searchFieldFocus }
                                    } else {
                                        Modifier
                                    }

                                    SearchResultRow(
                                        channel = channel,
                                        isFavorite = isFav,
                                        onClick = { onChannelClick(channel) },
                                        onToggleFavorite = { onToggleFavorite(channel) },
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

@Composable
private fun SearchResultRow(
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
        label = "search_row_scale"
    )
    val rowBorderColor by animateColorAsState(
        targetValue = if (isRowFocused) NeonCyanAccent else NovaTextSecondary.copy(alpha = 0.22f),
        label = "search_row_border"
    )
    val rowContainerColor by animateColorAsState(
        targetValue = if (isRowFocused) {
            NeonCyanAccent.copy(alpha = 0.14f)
        } else {
            NovaBackgroundElevated.copy(alpha = 0.60f)
        },
        label = "search_row_bg"
    )

    val starInteractionSource = remember { MutableInteractionSource() }
    val isStarFocused by starInteractionSource.collectIsFocusedAsState()
    val starShape = RoundedCornerShape(14.dp)

    val starScale by animateFloatAsState(
        targetValue = if (isStarFocused) 1.08f else 1f,
        label = "search_star_scale"
    )
    val starBorderColor by animateColorAsState(
        targetValue = when {
            isStarFocused -> NeonCyanAccent
            isFavorite -> NeonCyanAccent.copy(alpha = 0.45f)
            else -> NovaTextSecondary.copy(alpha = 0.22f)
        },
        label = "search_star_border"
    )
    val starContainerColor by animateColorAsState(
        targetValue = if (isStarFocused) {
            NeonCyanAccent.copy(alpha = 0.18f)
        } else {
            NovaBackgroundElevated.copy(alpha = 0.60f)
        },
        label = "search_star_bg"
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

@Preview(
    name = "Search English",
    widthDp = 960,
    heightDp = 540,
    locale = "en",
    showBackground = true
)
@Composable
private fun SearchScreenEnPreview() {
    val sampleChannels = listOf(
        Channel(name = "BBC World News", url = "http://example.com/1", group = "News"),
        Channel(name = "BeIN Sports 1 HD", url = "http://example.com/2", group = "Sports"),
        Channel(name = "Nova Cinema", url = "http://example.com/3", group = "Movies")
    )
    NovaIptvTheme {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            SearchScreenContent(
                uiState = SearchUiState.Loaded(
                    playlistId = "p1",
                    playlistName = "Main IPTV",
                    channels = sampleChannels
                ),
                query = "Sports",
                results = listOf(sampleChannels[1]),
                favoriteUrls = setOf("http://example.com/2"),
                onQueryChange = {},
                onBackClick = {},
                onAddPlaylistClick = {},
                onRetryClick = {},
                onChannelClick = {},
                onToggleFavorite = {}
            )
        }
    }
}

@Preview(
    name = "Search Persian",
    widthDp = 960,
    heightDp = 540,
    locale = "fa",
    showBackground = true
)
@Composable
private fun SearchScreenFaPreview() {
    val sampleChannels = listOf(
        Channel(name = "ورزش ۳ اچ‌دی", url = "http://example.com/1", group = "ورزشی"),
        Channel(name = "شبکه نسیم", url = "http://example.com/2", group = "سرگرمی")
    )
    NovaIptvTheme {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            SearchScreenContent(
                uiState = SearchUiState.Loaded(
                    playlistId = "p1",
                    playlistName = "لیست اصلی",
                    channels = sampleChannels
                ),
                query = "ورزش",
                results = listOf(sampleChannels[0]),
                favoriteUrls = setOf("http://example.com/1"),
                onQueryChange = {},
                onBackClick = {},
                onAddPlaylistClick = {},
                onRetryClick = {},
                onChannelClick = {},
                onToggleFavorite = {}
            )
        }
    }
}package com.novaiptv.app.ui.search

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.novaiptv.app.R
import com.novaiptv.app.data.Channel
import com.novaiptv.app.data.ChannelErrorType
import com.novaiptv.app.data.ChannelRepository
import com.novaiptv.app.data.playlist.Playlist
import com.novaiptv.app.data.playlist.PlaylistRepository
import com.novaiptv.app.data.user.UserDataRepository
import com.novaiptv.app.localization.LocaleFormatter
import com.novaiptv.app.ui.components.NovaPillButton
import com.novaiptv.app.ui.theme.NovaBackground
import com.novaiptv.app.ui.theme.NovaBackgroundElevated
import com.novaiptv.app.ui.theme.NovaError
import com.novaiptv.app.ui.theme.NovaIptvTheme
import com.novaiptv.app.ui.theme.NovaTextPrimary
import com.novaiptv.app.ui.theme.NovaTextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val NeonCyanAccent = Color(0xFF00E5FF)
private const val SEARCH_DEBOUNCE_MS = 250L
private const val MAX_SEARCH_RESULTS = 200

sealed interface SearchUiState {
    data object Loading : SearchUiState
    data object NoPlaylist : SearchUiState
    data class Error(
        val playlistName: String,
        val type: ChannelErrorType,
        val httpCode: Int?
    ) : SearchUiState

    data class Loaded(
        val playlistId: String,
        val playlistName: String,
        val channels: List<Channel>
    ) : SearchUiState
}

private data class NormalizedChannel(
    val channel: Channel,
    val normalizedName: String,
    val normalizedGroup: String
)

private fun normalizeSearchText(input: String): String {
    if (input.isEmpty()) return ""
    val sb = StringBuilder(input.length)
    for (ch in input) {
        when (ch) {
            '\u064A', '\u0649' -> sb.append('\u06CC')
            '\u0643' -> sb.append('\u06A9')
            '\u200C', '\u0640' -> Unit
            in '\u064B'..'\u065F', '\u0670', in '\u06D6'..'\u06ED' -> Unit
            in '\u06F0'..'\u06F9' -> sb.append(('0'.code + (ch.code - '\u06F0'.code)).toChar())
            in '\u0660'..'\u0669' -> sb.append(('0'.code + (ch.code - '\u0660'.code)).toChar())
            else -> sb.append(ch.lowercaseChar())
        }
    }
    return sb.toString()
}

@Composable
fun SearchScreen(
    onBackClick: () -> Unit,
    onAddPlaylistClick: () -> Unit,
    onChannelClick: (String, Channel) -> Unit,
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

    var uiState by remember { mutableStateOf<SearchUiState>(SearchUiState.Loading) }
    var reloadTrigger by remember { mutableIntStateOf(0) }
    var forceRefresh by remember { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var indexedChannels by remember { mutableStateOf<List<NormalizedChannel>>(emptyList()) }
    var searchResults by remember { mutableStateOf<List<Channel>>(emptyList()) }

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

    LaunchedEffect(isLoaded, activePlaylistSourceKey, reloadTrigger) {
        if (!isLoaded) {
            uiState = SearchUiState.Loading
            return@LaunchedEffect
        }

        val targetPlaylist: Playlist? = activePlaylist
        if (targetPlaylist == null) {
            indexedChannels = emptyList()
            uiState = SearchUiState.NoPlaylist
            return@LaunchedEffect
        }

        uiState = SearchUiState.Loading
        val shouldRefresh = forceRefresh
        forceRefresh = false

        when (val result = channelsRepo.fetchChannels(targetPlaylist, forceRefresh = shouldRefresh)) {
            is ChannelRepository.Result.Success -> {
                indexedChannels = withContext(Dispatchers.Default) {
                    result.channels.map { ch ->
                        NormalizedChannel(
                            channel = ch,
                            normalizedName = normalizeSearchText(ch.name),
                            normalizedGroup = normalizeSearchText(ch.group)
                        )
                    }
                }
                uiState = SearchUiState.Loaded(
                    playlistId = targetPlaylist.id,
                    playlistName = targetPlaylist.name,
                    channels = result.channels
                )
            }
            is ChannelRepository.Result.Error -> {
                indexedChannels = emptyList()
                uiState = SearchUiState.Error(
                    playlistName = targetPlaylist.name,
                    type = result.type,
                    httpCode = result.httpCode
                )
            }
        }
    }

    LaunchedEffect(query, indexedChannels) {
        if (query.isBlank()) {
            searchResults = emptyList()
            return@LaunchedEffect
        }
        delay(SEARCH_DEBOUNCE_MS)
        val filtered = withContext(Dispatchers.Default) {
            val normalizedQuery = normalizeSearchText(query).trim()
            if (normalizedQuery.isEmpty()) {
                emptyList()
            } else {
                val matches = ArrayList<Channel>(MAX_SEARCH_RESULTS)
                for (item in indexedChannels) {
                    if (item.normalizedName.contains(normalizedQuery) ||
                        item.normalizedGroup.contains(normalizedQuery)
                    ) {
                        matches.add(item.channel)
                        if (matches.size >= MAX_SEARCH_RESULTS) break
                    }
                }
                matches
            }
        }
        searchResults = filtered
    }

    SearchScreenContent(
        uiState = uiState,
        query = query,
        results = searchResults,
        favoriteUrls = activeFavoriteUrls,
        onQueryChange = { query = it },
        onBackClick = onBackClick,
        onAddPlaylistClick = onAddPlaylistClick,
        onRetryClick = {
            forceRefresh = true
            reloadTrigger++
        },
        onChannelClick = { channel ->
            val pid = (uiState as? SearchUiState.Loaded)?.playlistId
                ?: activePlaylist?.id.orEmpty()
            onChannelClick(pid, channel)
        },
        onToggleFavorite = { channel ->
            val pid = (uiState as? SearchUiState.Loaded)?.playlistId
                ?: activePlaylist?.id.orEmpty()
            if (pid.isNotEmpty()) {
                coroutineScope.launch {
                    val added = userRepo.toggleFavorite(pid, channel)
                    Toast.makeText(
                        context,
                        context.getString(
                            if (added) R.string.favorite_added else R.string.favorite_removed
                        ),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        },
        modifier = modifier
    )
}

@Composable
fun SearchScreenContent(
    uiState: SearchUiState,
    query: String,
    results: List<Channel>,
    favoriteUrls: Set<String>,
    onQueryChange: (String) -> Unit,
    onBackClick: () -> Unit,
    onAddPlaylistClick: () -> Unit,
    onRetryClick: () -> Unit,
    onChannelClick: (Channel) -> Unit,
    onToggleFavorite: (Channel) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val backFocus = remember { FocusRequester() }
    val actionFocus = remember { FocusRequester() }
    val searchFieldFocus = remember { FocusRequester() }
    val firstResultFocus = remember { FocusRequester() }
    var requestedLoadedFocus by remember { mutableStateOf(false) }

    LaunchedEffect(uiState) {
        when (uiState) {
            SearchUiState.Loading -> Unit
            SearchUiState.NoPlaylist,
            is SearchUiState.Error -> {
                requestedLoadedFocus = false
                runCatching { actionFocus.requestFocus() }
            }
            is SearchUiState.Loaded -> {
                if (!requestedLoadedFocus) {
                    requestedLoadedFocus = true
                    runCatching { searchFieldFocus.requestFocus() }
                }
            }
        }
    }

    val fieldInteractionSource = remember { MutableInteractionSource() }
    val isFieldFocused by fieldInteractionSource.collectIsFocusedAsState()
    val hasResults = query.isNotBlank() && results.isNotEmpty()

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
            .imePadding()
            .padding(horizontal = 40.dp, vertical = 24.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val backDownTarget = when (uiState) {
                    SearchUiState.NoPlaylist,
                    is SearchUiState.Error -> actionFocus
                    is SearchUiState.Loaded -> searchFieldFocus
                    SearchUiState.Loading -> backFocus
                }

                NovaPillButton(
                    icon = Icons.AutoMirrored.Outlined.ArrowBack,
                    text = stringResource(R.string.settings_back),
                    onClick = onBackClick,
                    modifier = Modifier
                        .focusRequester(backFocus)
                        .focusProperties {
                            up = backFocus
                            down = backDownTarget
                        }
                )

                Spacer(modifier = Modifier.width(20.dp))

                Text(
                    text = stringResource(R.string.search_title),
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = NovaTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                if (uiState is SearchUiState.Loaded && query.isNotBlank()) {
                    val countText = LocaleFormatter.formatNumber(context, results.size)
                    Text(
                        text = stringResource(R.string.search_results_count, countText),
                        style = MaterialTheme.typography.titleSmall,
                        color = NovaTextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            when (uiState) {
                SearchUiState.Loading -> {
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

                SearchUiState.NoPlaylist -> {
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

                is SearchUiState.Error -> {
                    val localizedErrorMessage = when (uiState.type) {
                        ChannelErrorType.NO_INTERNET_OR_DNS ->
                            stringResource(R.string.error_no_internet_dns)
                        ChannelErrorType.TIMEOUT ->
                            stringResource(R.string.error_timeout)
                        ChannelErrorType.HTTP_ERROR ->
                            stringResource(R.string.error_http_code, uiState.httpCode ?: 0)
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
                                onClick = onRetryClick,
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

                is SearchUiState.Loaded -> {
                    val fieldShape = RoundedCornerShape(14.dp)
                    OutlinedTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        interactionSource = fieldInteractionSource,
                        textStyle = MaterialTheme.typography.titleMedium.copy(
                            color = NovaTextPrimary,
                            textDirection = TextDirection.Content
                        ),
                        placeholder = {
                            Text(
                                text = stringResource(R.string.search_hint),
                                style = MaterialTheme.typography.titleMedium,
                                color = NovaTextSecondary
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = null,
                                tint = if (isFieldFocused) NeonCyanAccent else NovaTextSecondary
                            )
                        },
                        shape = fieldShape,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonCyanAccent,
                            unfocusedBorderColor = NovaTextSecondary.copy(alpha = 0.45f),
                            focusedContainerColor = NovaBackgroundElevated.copy(alpha = 0.85f),
                            unfocusedContainerColor = NovaBackgroundElevated.copy(alpha = 0.55f),
                            cursorColor = NeonCyanAccent,
                            focusedTextColor = NovaTextPrimary,
                            unfocusedTextColor = NovaTextPrimary
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                keyboardController?.hide()
                                if (hasResults) {
                                    runCatching { firstResultFocus.requestFocus() }
                                }
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .shadow(
                                elevation = if (isFieldFocused) 12.dp else 0.dp,
                                shape = fieldShape,
                                ambientColor = NeonCyanAccent,
                                spotColor = NeonCyanAccent
                            )
                            .focusRequester(searchFieldFocus)
                            .focusProperties {
                                up = backFocus
                                if (hasResults) {
                                    down = firstResultFocus
                                }
                            }
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    when {
                        query.isBlank() -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stringResource(R.string.search_prompt),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = NovaTextSecondary,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        results.isEmpty() -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stringResource(R.string.search_no_results),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = NovaTextSecondary,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        else -> {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(vertical = 6.dp)
                            ) {
                                itemsIndexed(
                                    items = results,
                                    key = { index, channel -> "${index}_${channel.url}_${channel.name}" }
                                ) { index, channel ->
                                    val isFav = channel.url in favoriteUrls
                                    val rowModifier = if (index == 0) {
                                        Modifier
                                            .focusRequester(firstResultFocus)
                                            .focusProperties { up = searchFieldFocus }
                                    } else {
                                        Modifier
                                    }
                                    val starModifier = if (index == 0) {
                                        Modifier.focusProperties { up = searchFieldFocus }
                                    } else {
                                        Modifier
                                    }

                                    SearchResultRow(
                                        channel = channel,
                                        isFavorite = isFav,
                                        onClick = { onChannelClick(channel) },
                                        onToggleFavorite = { onToggleFavorite(channel) },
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

@Composable
private fun SearchResultRow(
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
        label = "search_row_scale"
    )
    val rowBorderColor by animateColorAsState(
        targetValue = if (isRowFocused) NeonCyanAccent else NovaTextSecondary.copy(alpha = 0.22f),
        label = "search_row_border"
    )
    val rowContainerColor by animateColorAsState(
        targetValue = if (isRowFocused) {
            NeonCyanAccent.copy(alpha = 0.14f)
        } else {
            NovaBackgroundElevated.copy(alpha = 0.60f)
        },
        label = "search_row_bg"
    )

    val starInteractionSource = remember { MutableInteractionSource() }
    val isStarFocused by starInteractionSource.collectIsFocusedAsState()
    val starShape = RoundedCornerShape(14.dp)

    val starScale by animateFloatAsState(
        targetValue = if (isStarFocused) 1.08f else 1f,
        label = "search_star_scale"
    )
    val starBorderColor by animateColorAsState(
        targetValue = when {
            isStarFocused -> NeonCyanAccent
            isFavorite -> NeonCyanAccent.copy(alpha = 0.45f)
            else -> NovaTextSecondary.copy(alpha = 0.22f)
        },
        label = "search_star_border"
    )
    val starContainerColor by animateColorAsState(
        targetValue = if (isStarFocused) {
            NeonCyanAccent.copy(alpha = 0.18f)
        } else {
            NovaBackgroundElevated.copy(alpha = 0.60f)
        },
        label = "search_star_bg"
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

@Preview(
    name = "Search English",
    widthDp = 960,
    heightDp = 540,
    locale = "en",
    showBackground = true
)
@Composable
private fun SearchScreenEnPreview() {
    val sampleChannels = listOf(
        Channel(name = "BBC World News", url = "http://example.com/1", group = "News"),
        Channel(name = "BeIN Sports 1 HD", url = "http://example.com/2", group = "Sports"),
        Channel(name = "Nova Cinema", url = "http://example.com/3", group = "Movies")
    )
    NovaIptvTheme {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            SearchScreenContent(
                uiState = SearchUiState.Loaded(
                    playlistId = "p1",
                    playlistName = "Main IPTV",
                    channels = sampleChannels
                ),
                query = "Sports",
                results = listOf(sampleChannels[1]),
                favoriteUrls = setOf("http://example.com/2"),
                onQueryChange = {},
                onBackClick = {},
                onAddPlaylistClick = {},
                onRetryClick = {},
                onChannelClick = {},
                onToggleFavorite = {}
            )
        }
    }
}

@Preview(
    name = "Search Persian",
    widthDp = 960,
    heightDp = 540,
    locale = "fa",
    showBackground = true
)
@Composable
private fun SearchScreenFaPreview() {
    val sampleChannels = listOf(
        Channel(name = "ورزش ۳ اچ‌دی", url = "http://example.com/1", group = "ورزشی"),
        Channel(name = "شبکه نسیم", url = "http://example.com/2", group = "سرگرمی")
    )
    NovaIptvTheme {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            SearchScreenContent(
                uiState = SearchUiState.Loaded(
                    playlistId = "p1",
                    playlistName = "لیست اصلی",
                    channels = sampleChannels
                ),
                query = "ورزش",
                results = listOf(sampleChannels[0]),
                favoriteUrls = setOf("http://example.com/1"),
                onQueryChange = {},
                onBackClick = {},
                onAddPlaylistClick = {},
                onRetryClick = {},
                onChannelClick = {},
                onToggleFavorite = {}
            )
        }
    }
}
