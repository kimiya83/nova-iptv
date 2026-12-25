package com.novaiptv.app.ui.playlists

import android.widget.Toast
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.novaiptv.app.R
import com.novaiptv.app.data.ChannelEditsStore
import com.novaiptv.app.data.playlist.Playlist
import com.novaiptv.app.data.playlist.PlaylistRepository
import com.novaiptv.app.data.user.UserDataRepository
import com.novaiptv.app.data.xtream.VodProgressStore
import com.novaiptv.app.ui.components.NovaPillButton
import com.novaiptv.app.ui.theme.NovaBackground
import com.novaiptv.app.ui.theme.NovaBackgroundElevated
import com.novaiptv.app.ui.theme.NovaTextPrimary
import java.io.File
import kotlinx.coroutines.launch

@Composable
fun PlaylistsScreen(
    playlistRepository: PlaylistRepository,
    userDataRepository: UserDataRepository,
    onBackClick: () -> Unit,
    onAddClick: () -> Unit,
    onPlaylistActivated: (Playlist) -> Unit,
    onEditClick: (Playlist) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val playlists by playlistRepository.playlists.collectAsState()
    val activeId by playlistRepository.activeId.collectAsState()

    PlaylistsScreenContent(
        playlists = playlists,
        activeId = activeId,
        hostOf = playlistRepository::hostOf,
        onBackClick = onBackClick,
        onAddClick = onAddClick,
        onSelectActive = { playlist ->
            coroutineScope.launch {
                playlistRepository.setActive(playlist.id)
                playlistRepository.update(
                    playlist.copy(lastUsedAt = System.currentTimeMillis())
                )
                Toast.makeText(
                    context,
                    context.getString(R.string.playlist_set_active, playlist.name),
                    Toast.LENGTH_SHORT
                ).show()
                onPlaylistActivated(playlist)
            }
        },
        onEditClick = onEditClick,
        onDeleteConfirm = { playlist ->
            coroutineScope.launch {
                playlistRepository.delete(playlist.id)
                userDataRepository.removePlaylistData(playlist.id)
                ChannelEditsStore.of(context).delete(playlist.id)
                VodProgressStore(context).clearPlaylist(playlist.id)
                File(context.cacheDir, "epg_${playlist.id}.json").delete()
                Toast.makeText(
                    context,
                    context.getString(R.string.playlist_deleted),
                    Toast.LENGTH_SHORT
                ).show()
            }
        },
        modifier = modifier
    )
}

@Composable
internal fun PlaylistsScreenContent(
    playlists: List<Playlist>,
    activeId: String?,
    hostOf: (String) -> String,
    onBackClick: () -> Unit,
    onAddClick: () -> Unit,
    onSelectActive: (Playlist) -> Unit,
    onEditClick: (Playlist) -> Unit,
    onDeleteConfirm: (Playlist) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val emptyAddFocus = remember { FocusRequester() }
    val rowFocusRequesters = remember { mutableMapOf<String, FocusRequester>() }

    var pendingDeletePlaylist by remember { mutableStateOf<Playlist?>(null) }
    var deletedRecoveryTarget by remember { mutableStateOf<Pair<String, Int>?>(null) }
    var hasRequestedInitialFocus by remember { mutableStateOf(false) }

    val playlistIds = remember(playlists) { playlists.map { it.id } }

    // Initial focus on active row (or empty Add button).
    LaunchedEffect(playlistIds, activeId) {
        if (!hasRequestedInitialFocus) {
            hasRequestedInitialFocus = true
            if (playlists.isEmpty()) {
                runCatching { emptyAddFocus.requestFocus() }
            } else {
                val activeIndex = playlists.indexOfFirst { it.id == activeId }.let {
                    if (it >= 0) it else 0
                }
                val targetPlaylist = playlists[activeIndex]
                listState.scrollToItem(activeIndex)
                val requester = rowFocusRequesters.getOrPut(targetPlaylist.id) {
                    FocusRequester()
                }
                runCatching { requester.requestFocus() }
            }
        }
    }

    // Recover focus cleanly after deleting a row so focus is never lost.
    LaunchedEffect(playlistIds, deletedRecoveryTarget) {
        val (deletedId, deletedIndex) = deletedRecoveryTarget ?: return@LaunchedEffect
        if (playlists.any { it.id == deletedId }) return@LaunchedEffect

        deletedRecoveryTarget = null
        rowFocusRequesters.remove(deletedId)

        if (playlists.isEmpty()) {
            runCatching { emptyAddFocus.requestFocus() }
        } else {
            val targetIndex = deletedIndex.coerceIn(0, playlists.lastIndex)
            val targetPlaylist = playlists[targetIndex]
            listState.scrollToItem(targetIndex)
            val requester = rowFocusRequesters.getOrPut(targetPlaylist.id) {
                FocusRequester()
            }
            runCatching { requester.requestFocus() }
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
            .padding(horizontal = 48.dp, vertical = 28.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar: Back pill + Title + Add Playlist pill button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NovaPillButton(
                    icon = Icons.AutoMirrored.Outlined.ArrowBack,
                    text = stringResource(R.string.settings_back),
                    onClick = onBackClick
                )

                Spacer(modifier = Modifier.width(24.dp))

                Text(
                    text = stringResource(R.string.playlists_title),
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = NovaTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Start,
                    modifier = Modifier.weight(1f)
                )

                Spacer(modifier = Modifier.width(16.dp))

                NovaPillButton(
                    icon = Icons.Outlined.Add,
                    text = stringResource(R.string.action_add_playlist),
                    onClick = onAddClick
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            if (playlists.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.FormatListBulleted,
                            contentDescription = null,
                            tint = PlaylistsCyanAccent,
                            modifier = Modifier.size(56.dp)
                        )
                        Text(
                            text = stringResource(R.string.playlists_empty),
                            style = MaterialTheme.typography.titleLarge,
                            color = NovaTextPrimary,
                            textAlign = TextAlign.Center
                        )
                        NovaPillButton(
                            icon = Icons.Outlined.Add,
                            text = stringResource(R.string.action_add_playlist),
                            onClick = onAddClick,
                            modifier = Modifier.focusRequester(emptyAddFocus)
                        )
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    itemsIndexed(
                        items = playlists,
                        key = { _, playlist -> playlist.id }
                    ) { index, playlist ->
                        val rowFocusRequester = remember(playlist.id) {
                            rowFocusRequesters.getOrPut(playlist.id) { FocusRequester() }
                        }
                        val isActive = playlist.id == activeId
                        val host = remember(playlist.id, playlist.type, playlist.m3uUrl, playlist.serverUrl) {
                            hostOf(playlist.sourceUrlForHost())
                        }

                        PlaylistRowItem(
                            playlist = playlist,
                            host = host,
                            isActive = isActive,
                            rowFocusRequester = rowFocusRequester,
                            onSelectActive = { onSelectActive(playlist) },
                            onEditClick = { onEditClick(playlist) },
                            onDeleteClick = { pendingDeletePlaylist = playlist }
                        )
                    }
                }
            }
        }
    }

    val deleteTarget = pendingDeletePlaylist
    if (deleteTarget != null) {
        DeletePlaylistDialog(
            playlistName = deleteTarget.name,
            onDismiss = { pendingDeletePlaylist = null },
            onConfirmDelete = {
                val index = playlists.indexOfFirst { it.id == deleteTarget.id }.coerceAtLeast(0)
                deletedRecoveryTarget = deleteTarget.id to index
                pendingDeletePlaylist = null
                onDeleteConfirm(deleteTarget)
            }
        )
    }
}
