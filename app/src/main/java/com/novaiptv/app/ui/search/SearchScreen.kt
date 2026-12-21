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
    onChannelClick: (String, List<Channel>, Int) -> Unit,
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
        if (!playlistsRepo.isLoaded.value) playlistsRepo.load()
    }
    LaunchedEffect(userRepo) {
        if (!userRepo.isLoaded.value) userRepo.load()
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
            if (normalizedQuery.isEmpty()) emptyList()
            else {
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
        onChannelClick = { list, idx ->
            val pid = (uiState as? SearchUiState.Loaded)?.playlistId
                ?: activePlaylist?.id.orEmpty()
            onChannelClick(pid, list, idx)
        },
        onToggleFavorite = { channel ->
            val pid = (uiState as? SearchUiState.Loaded)?.playlistId
                ?: activePlaylist?.id.orEmpty()
            if (pid.isNotEmpty()) {
                coroutineScope.launch {
                    val added = userRepo.toggleFavorite(pid, channel)
                    Toast.makeText
