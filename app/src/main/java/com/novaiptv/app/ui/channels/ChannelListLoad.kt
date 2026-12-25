package com.novaiptv.app.ui.channels

import com.novaiptv.app.data.Channel
import com.novaiptv.app.data.ChannelMerger
import com.novaiptv.app.data.ChannelRepository
import com.novaiptv.app.data.epg.EpgRepository
import com.novaiptv.app.data.playlist.Playlist
import com.novaiptv.app.player.MultiQualityMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Loads (or reloads) channels for [targetPlaylist] and updates UI state.
 * Merging runs off the UI thread when multi-quality mode is enabled.
 */
internal suspend fun loadChannelsForPlaylist(
    channelsRepo: ChannelRepository,
    epgRepo: EpgRepository,
    targetPlaylist: Playlist,
    forceRefresh: Boolean,
    multiMode: MultiQualityMode,
    selectedGroup: String,
    onSelectGroup: (String) -> Unit,
    onState: (ChannelListUiState) -> Unit,
    onLoadedSourceKey: (String?) -> Unit,
    onContentVersion: () -> Unit,
    activePlaylistSourceKey: String?,
    keepCurrent: Boolean,
    scope: CoroutineScope
) {
    if (!keepCurrent) onState(ChannelListUiState.Loading)

    when (val result = channelsRepo.fetchChannels(targetPlaylist, forceRefresh = forceRefresh)) {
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
                onSelectGroup(GROUP_ALL)
            }
            val shownChannels = withContext(Dispatchers.Default) {
                if (multiMode != MultiQualityMode.OFF) {
                    ChannelMerger.mergeCached(result.channels)
                } else {
                    result.channels
                }
            }
            onState(
                ChannelListUiState.Loaded(
                    playlist = targetPlaylist,
                    channels = shownChannels,
                    groups = groups
                )
            )
            onLoadedSourceKey(activePlaylistSourceKey)
            onContentVersion()
            scope.launch {
                epgRepo.load(targetPlaylist, result.channels, force = forceRefresh)
            }
        }
        is ChannelRepository.Result.Error -> {
            onState(
                ChannelListUiState.Error(
                    playlist = targetPlaylist,
                    type = result.type,
                    httpCode = result.httpCode
                )
            )
        }
    }
}
