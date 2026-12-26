package com.novaiptv.app.navigation

import com.novaiptv.app.data.remote.RemoteControlSettingsRepository
import com.novaiptv.app.data.remote.RemoteControlSettings
import com.novaiptv.app.data.remote.ColorButtonAction
import com.novaiptv.app.data.remote.BackButtonAction
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import androidx.activity.compose.BackHandler
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.novaiptv.app.MainActivity
import com.novaiptv.app.R
import com.novaiptv.app.data.Channel
import com.novaiptv.app.data.ChannelRepository
import com.novaiptv.app.data.ChannelEditsStore
import com.novaiptv.app.data.epg.EpgFormat
import com.novaiptv.app.data.playlist.PlaylistType
import com.novaiptv.app.player.PlaySource
import com.novaiptv.app.player.PlayerBackend
import com.novaiptv.app.player.PlayerPrefs
import com.novaiptv.app.player.VlcEngine
import com.novaiptv.app.ui.addplaylist.AddPlaylistScreen
import com.novaiptv.app.ui.channels.ChannelListScreen
import com.novaiptv.app.ui.guide.GuideScreen
import com.novaiptv.app.ui.history.HistoryScreen
import com.novaiptv.app.ui.home.HomeScreen
import com.novaiptv.app.ui.player.PlayerChannel
import com.novaiptv.app.ui.player.PlayerScreen
import com.novaiptv.app.ui.player.VodPlayerScreen
import com.novaiptv.app.ui.player.buildPlayerChannels
import com.novaiptv.app.ui.playlists.PlaylistsScreen
import com.novaiptv.app.ui.search.SearchScreen
import com.novaiptv.app.ui.settings.ChannelCategoryEditorScreen
import com.novaiptv.app.ui.settings.ChannelManagementScreen
import com.novaiptv.app.ui.settings.SettingsHost
import com.novaiptv.app.ui.settings.SettingsScreen
import com.novaiptv.app.ui.sports.SportsCategoryClassifier
import com.novaiptv.app.ui.sports.SportsManageStore
import com.novaiptv.app.ui.sports.SportsScreen
import com.novaiptv.app.ui.vod.VodScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

@Composable
internal fun MainActivity.AppNavGraph(
    session: AppSession,
    coroutineScope: CoroutineScope,
    playQueue: (Screen, List<QueueItem>, Int) -> Unit
) {
    // Unpack session so the rest of the graph stays readable without session. prefixes everywhere.
    val playlistRepository = session.playlistRepository
    val userDataRepository = session.userDataRepository
    val channelRepository = session.channelRepository
    val vodRepository = session.vodRepository
    val epgRepository = session.epgRepository
    val vodProgressStore = session.vodProgressStore
    val vodNavState = session.vodNavState
    val languageManager = session.languageManager
    val currentLanguage = session.currentLanguage

    val playlists by playlistRepository.playlists.collectAsState()
    val history by userDataRepository.history.collectAsState()
    val favorites by userDataRepository.favorites.collectAsState()
    val activePlaylistId by playlistRepository.activeId.collectAsState()

    var currentScreen by session.currentScreen
    var addPlaylistReturnScreen by session.addPlaylistReturnScreen
    var playerReturnScreen by session.playerReturnScreen
    var editingPlaylistId by session.editingPlaylistId
    var selectedChannelTitle by session.selectedChannelTitle
    var selectedChannelUrl by session.selectedChannelUrl
    var playerBackend by session.playerBackend
    var continueJob by session.continueJob
    var playerQueue by session.playerQueue
    var playerStartIndex by session.playerStartIndex
    var vodItems by session.vodItems
    var vodStartIndex by session.vodStartIndex

    val remoteRepo = remember { RemoteControlSettingsRepository(applicationContext) }
    val remoteSettings by remoteRepo.settingsFlow.collectAsState(initial = RemoteControlSettings.Default)

    // Colour keys that no screen consumed are handled here.
    Box(
        modifier = Modifier.fillMaxSize().onKeyEvent { e ->
            val action = colorActionFor(e.nativeKeyEvent.keyCode, remoteSettings)
            val editing = currentScreen == Screen.ADD_PLAYLIST || currentScreen == Screen.EDIT_PLAYLIST
            val target = when (action) {
                ColorButtonAction.SEARCH -> Screen.SEARCH
                ColorButtonAction.SETTINGS -> Screen.SETTINGS
                ColorButtonAction.HISTORY -> Screen.HISTORY
                ColorButtonAction.SPORTS -> Screen.SPORTS
                ColorButtonAction.EPG -> Screen.GUIDE
                // The channel list holds both the categories and the favourites.
                ColorButtonAction.CATEGORIES, ColorButtonAction.FAVORITES -> Screen.CHANNELS
                ColorButtonAction.INFO, ColorButtonAction.NONE, null -> null
            }
            if (target == null || editing) {
                false
            } else {
                if (e.type == KeyEventType.KeyDown && e.nativeKeyEvent.repeatCount == 0) {
                    if (playlists.isEmpty()) {
                        Toast.makeText(
                            applicationContext,
                            getString(R.string.channels_empty_no_playlist),
                            Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        currentScreen = target
                    }
                }
                true
            }
        }
    ) {
    when (currentScreen) {
        Screen.HOME -> {
            HomeScreen(
                onAddPlaylistClick = {
                    addPlaylistReturnScreen = Screen.HOME
                    currentScreen = Screen.ADD_PLAYLIST
                },
                onLiveClick = {
                    coroutineScope.launch {
                        if (!playlistRepository.isLoaded.value) {
                            playlistRepository.load()
                        }
                        val list = playlistRepository.playlists.value
                        val activeId = playlistRepository.activeId.value
                        val active = list.firstOrNull { it.id == activeId }
                            ?: list.firstOrNull()
                        if (active != null) {
                            if (active.id != activeId) {
                                playlistRepository.setActive(active.id)
                            }
                            playlistRepository.update(
                                active.copy(lastUsedAt = System.currentTimeMillis())
                            )
                            currentScreen = Screen.CHANNELS
                        } else {
                            addPlaylistReturnScreen = Screen.HOME
                            currentScreen = Screen.ADD_PLAYLIST
                        }
                    }
                },
                onMoviesClick = {
                    val list = playlistRepository.playlists.value
                    val active = list.firstOrNull { it.id == playlistRepository.activeId.value }
                        ?: list.firstOrNull()
                    when {
                        active == null -> Toast.makeText(
                            applicationContext,
                            getString(R.string.vod_no_playlist),
                            Toast.LENGTH_SHORT
                        ).show()
                        active.type != PlaylistType.XTREAM -> Toast.makeText(
                            applicationContext,
                            getString(R.string.vod_only_xtream),
                            Toast.LENGTH_LONG
                        ).show()
                        else -> currentScreen = Screen.VOD
                    }
                },
                onGuideClick = {
                    val list = playlistRepository.playlists.value
                    if (list.isEmpty()) {
                        Toast.makeText(
                            applicationContext,
                            getString(R.string.channels_empty_no_playlist),
                            Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        currentScreen = Screen.GUIDE
                    }
                },
                onSportClick = {
                    if (playlistRepository.playlists.value.isEmpty()) {
                        Toast.makeText(
                            applicationContext,
                            getString(R.string.channels_empty_no_playlist),
                            Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        currentScreen = Screen.SPORTS
                    }
                },
                onSearchClick = { currentScreen = Screen.SEARCH },
                onPlaylistsClick = { currentScreen = Screen.PLAYLISTS },
                onHistoryClick = { currentScreen = Screen.HISTORY },
                lastChannelName = history.firstOrNull()?.name,
                onContinueClick = {
                    val last = history.firstOrNull()
                    if (last != null && continueJob == null) {
                        continueJob = coroutineScope.launch {
                            var queue = listOf(
                                QueueItem(
                                    last.playlistId,
                                    Channel(
                                        name = last.name,
                                        url = last.url,
                                        group = last.group,
                                        logo = last.logo,
                                        variants = last.variants
                                    )
                                )
                            )
                            var index = 0
                            val playlist = playlistRepository.playlists.value
                                .firstOrNull { it.id == last.playlistId }
                            if (playlist != null) {
                                val result = channelRepository.fetchChannels(playlist)
                                if (result is ChannelRepository.Result.Success) {
                                    val i = result.channels.indexOfFirst { it.url == last.url }
                                    if (i >= 0) {
                                        queue = result.channels.map { QueueItem(playlist.id, it) }
                                        index = i
                                    }
                                }
                            }
                            ensureActive()
                            continueJob = null
                            playQueue(Screen.HOME, queue, index)
                        }
                    }
                },
                onSettingsClick = { currentScreen = Screen.SETTINGS },
                onPowerClick = { requestExit() }
            )
        }
        Screen.SETTINGS -> {
            SettingsHost(
                onExit = { currentScreen = Screen.HOME },
                onOpenPlaylists = { currentScreen = Screen.PLAYLISTS },
                onOpenGuide = { currentScreen = Screen.GUIDE },
                onOpenSports = { currentScreen = Screen.SPORTS },
                onClearHistory = {
                    coroutineScope.launch { userDataRepository.clearHistory() }
                },
                channelManagementContent = { onBack ->
                    ChannelManagementScreen(
                        playlistRepository = playlistRepository,
                        channelRepository = channelRepository,
                        userDataRepository = userDataRepository,
                        onOpenPlaylists = { currentScreen = Screen.PLAYLISTS },
                        onBack = onBack
                    )
                },
                channelEditorContent = { _ ->
                    ChannelCategoryEditorScreen(
                        playlistRepository = playlistRepository,
                        channelRepository = channelRepository,
                        userDataRepository = userDataRepository,
                        onOpenPlaylists = { currentScreen = Screen.PLAYLISTS }
                    )
                },
                languageContent = { onBack ->
                    SettingsScreen(
                        currentLanguage = currentLanguage,
                        onSelectLanguage = { languageCode ->
                            coroutineScope.launch {
                                languageManager.setLanguage(languageCode)
                            }
                        },
                        onBackClick = onBack,
                        currentBackend = playerBackend,
                        onSelectBackend = { selected ->
                            PlayerPrefs.setBackend(applicationContext, selected)
                            selected.decode?.let { VlcEngine.setMode(applicationContext, it) }
                            playerBackend = selected
                        }
                    )
                }
            )
        }
        Screen.PLAYLISTS -> {
            PlaylistsScreen(
                playlistRepository = playlistRepository,
                userDataRepository = userDataRepository,
                onBackClick = { currentScreen = Screen.HOME },
                onAddClick = {
                    addPlaylistReturnScreen = Screen.PLAYLISTS
                    currentScreen = Screen.ADD_PLAYLIST
                },
                onPlaylistActivated = {
                    currentScreen = Screen.HOME
                },
                onEditClick = { playlist ->
                    editingPlaylistId = playlist.id
                    currentScreen = Screen.EDIT_PLAYLIST
                }
            )
        }
        Screen.ADD_PLAYLIST -> {
            AddPlaylistScreen(
                onBackClick = { currentScreen = addPlaylistReturnScreen },
                onSave = { newPlaylist ->
                    coroutineScope.launch {
                        runCatching {
                            val added = playlistRepository.add(newPlaylist)
                            playlistRepository.setActive(added.id)
                            playlistRepository.update(
                                added.copy(lastUsedAt = System.currentTimeMillis())
                            )
                        }.onSuccess {
                            Toast.makeText(
                                applicationContext,
                                getString(R.string.add_playlist_saved),
                                Toast.LENGTH_SHORT
                            ).show()
                            currentScreen = Screen.CHANNELS
                        }.onFailure {
                            Toast.makeText(
                                applicationContext,
                                getString(R.string.error_save_playlist),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }
            )
        }
        Screen.EDIT_PLAYLIST -> {
            val targetPlaylist = playlists.firstOrNull { it.id == editingPlaylistId }
            if (targetPlaylist != null) {
                AddPlaylistScreen(
                    onBackClick = {
                        editingPlaylistId = null
                        currentScreen = Screen.PLAYLISTS
                    },
                    onSave = { updatedPlaylist ->
                        coroutineScope.launch {
                            runCatching {
                                playlistRepository.update(updatedPlaylist)
                            }.onSuccess {
                                Toast.makeText(
                                    applicationContext,
                                    getString(R.string.playlist_updated),
                                    Toast.LENGTH_SHORT
                                ).show()
                                editingPlaylistId = null
                                currentScreen = Screen.PLAYLISTS
                            }.onFailure {
                                Toast.makeText(
                                    applicationContext,
                                    getString(R.string.error_save_playlist),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    },
                    initialPlaylist = targetPlaylist
                )
            } else {
                editingPlaylistId = null
                currentScreen = Screen.PLAYLISTS
            }
        }
        Screen.CHANNELS -> {
            ChannelListScreen(
                onBackClick = { currentScreen = Screen.HOME },
                onAddPlaylistClick = {
                    addPlaylistReturnScreen = Screen.CHANNELS
                    currentScreen = Screen.ADD_PLAYLIST
                },
                onChannelClick = { channels, index ->
                    val pid = playlistRepository.activeId.value
                        ?: playlistRepository.playlists.value.firstOrNull()?.id
                        ?: ""
                    playQueue(
                        Screen.CHANNELS,
                        channels.map { QueueItem(pid, it) },
                        index
                    )
                },
                playlistRepository = playlistRepository,
                channelRepository = channelRepository,
                userDataRepository = userDataRepository,
                epgRepository = epgRepository,
                onSearchClick = { currentScreen = Screen.SEARCH },
                onGuideClick = {
                    if (playlistRepository.playlists.value.isEmpty()) {
                        Toast.makeText(
                            applicationContext,
                            getString(R.string.channels_empty_no_playlist),
                            Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        currentScreen = Screen.GUIDE
                    }
                },
                onSettingsClick = { currentScreen = Screen.SETTINGS },
                onPowerClick = { currentScreen = Screen.HOME }
            )
        }
        Screen.SEARCH -> {
            SearchScreen(
                onBackClick = { currentScreen = Screen.HOME },
                onAddPlaylistClick = {
                    addPlaylistReturnScreen = Screen.SEARCH
                    currentScreen = Screen.ADD_PLAYLIST
                },
                onChannelClick = { playlistId, channels, index ->
                    playQueue(
                        Screen.SEARCH,
                        channels.map { QueueItem(playlistId, it) },
                        index
                    )
                },
                playlistRepository = playlistRepository,
                userDataRepository = userDataRepository,
                epgRepository = epgRepository
            )
        }
        Screen.HISTORY -> {
            HistoryScreen(
                onBackClick = { currentScreen = Screen.HOME },
                onChannelClick = { savedChannel ->
                    val saved = userDataRepository.history.value
                    val queue = saved.map {
                        QueueItem(
                            it.playlistId,
                            Channel(name = it.name, url = it.url, group = it.group, logo = it.logo, variants = it.variants)
                        )
                    }
                    playQueue(
                        Screen.HISTORY,
                        queue,
                        saved.indexOf(savedChannel).coerceAtLeast(0)
                    )
                },
                userDataRepository = userDataRepository,
                playlistRepository = playlistRepository
            )
        }
        Screen.GUIDE -> {
            val active = playlists.firstOrNull { it.id == activePlaylistId }
                ?: playlists.firstOrNull()
            if (active != null) {
                GuideScreen(
                    playlist = active,
                    channelRepository = channelRepository,
                    epgRepository = epgRepository,
                    onBackClick = { currentScreen = Screen.HOME },
                    onChannelClick = { channels, index ->
                        playQueue(
                            Screen.GUIDE,
                            channels.map { QueueItem(active.id, it) },
                            index
                        )
                    }
                )
            } else {
                currentScreen = Screen.HOME
            }
        }
        Screen.SPORTS -> {
            val active = playlists.firstOrNull { it.id == activePlaylistId }
                ?: playlists.firstOrNull()
            if (active != null) {
                SportsScreen(
                    playlist = active,
                    channelRepository = channelRepository,
                    epgRepository = epgRepository,
                    onBackClick = { currentScreen = Screen.HOME },
                    onChannelClick = { channels, index ->
                        playQueue(
                            Screen.SPORTS,
                            channels.map { QueueItem(active.id, it) },
                            index
                        )
                    }
                )
            } else {
                currentScreen = Screen.HOME
            }
        }
        Screen.VOD -> {
            val active = playlists.firstOrNull { it.id == activePlaylistId }
                ?: playlists.firstOrNull()
            if (active != null && active.type == PlaylistType.XTREAM) {
                VodScreen(
                    playlist = active,
                    repository = vodRepository,
                    progressStore = vodProgressStore,
                    navState = vodNavState,
                    onBackClick = { currentScreen = Screen.HOME },
                    onPlay = { items, index ->
                        if (items.isNotEmpty()) {
                            vodItems = items
                            vodStartIndex = index.coerceIn(0, items.size - 1)
                            currentScreen = Screen.VOD_PLAYER
                        }
                    }
                )
            } else {
                currentScreen = Screen.HOME
            }
        }
        Screen.VOD_PLAYER -> {
            if (vodItems.isNotEmpty()) {
                VodPlayerScreen(
                    items = vodItems,
                    startIndex = vodStartIndex,
                    progressStore = vodProgressStore,
                    onFinished = { currentScreen = Screen.VOD }
                )
            } else {
                currentScreen = Screen.VOD
            }
        }
        Screen.PLAYER -> {
            if (selectedChannelUrl.isNotEmpty()) {
                val queue = playerQueue
                val playerChannels = remember(queue, if (queue.isEmpty()) selectedChannelUrl else "") {
                    if (queue.isNotEmpty()) {
                        val editsStore = ChannelEditsStore.of(applicationContext)
                        buildPlayerChannels(
                            items = queue,
                            title = { it.channel.name },
                            url = { it.channel.url },
                            sources = { item ->
                                item.channel.variants.map { PlaySource(it.url, it.label) }
                            },
                            engine = { item ->
                                val edits = editsStore.editsFor(item.playlistId)
                                val sportsStore = if (playerReturnScreen == Screen.SPORTS) {
                                    SportsManageStore.of(applicationContext)
                                } else null
                                val sportsState = sportsStore?.stateFor(item.playlistId)
                                val sportsCatId = sportsState?.let {
                                    SportsCategoryClassifier.classify(item.channel, it).id
                                }
                                val name = edits.engineByUrl[item.channel.url]
                                    ?: sportsState?.engineByCategory?.get(sportsCatId)
                                    ?: edits.engineByGroup[item.channel.group]
                                    ?: sportsState?.defaultEngine
                                PlayerBackend.values().firstOrNull { it.name == name }
                            },
                            logo = { it.channel.logo },
                            group = { it.channel.group }
                        )
                    } else {
                        listOf(
                            PlayerChannel(
                                number = 1,
                                title = selectedChannelTitle,
                                sources = listOf(
                                    PlaySource(selectedChannelUrl, selectedChannelTitle)
                                )
                            )
                        )
                    }
                }
                val currentEpgState by epgRepository.state.collectAsState()
                // Declared before PlayerScreen so that its dialog BackHandler keeps priority.
                BackHandler(enabled = remoteSettings.backButtonAction != BackButtonAction.EXIT_SCREEN) {
                    if (remoteSettings.backButtonAction == BackButtonAction.RETURN_TO_CHANNELS) {
                        session.goBackFrom(currentScreen)
                        currentScreen = Screen.CHANNELS
                    } else {
                        requestExit()
                    }
                }
                PlayerScreen(
                    channels = playerChannels,
                    startIndex = playerStartIndex,
                    epgLine = { i ->
                        val ch = queue.getOrNull(i)?.channel
                        val nn = if (ch != null) epgRepository.nowNext(ch) else null
                        val cur = nn?.now
                        if (cur != null) {
                            cur.title + " (" + EpgFormat.range(applicationContext, cur) + ")"
                        } else {
                            ""
                        }
                    },
                    epgNowNext = { i ->
                        val ch = queue.getOrNull(i)?.channel
                        if (ch != null) epgRepository.nowNext(ch) else null
                    },
                    epgPrograms = { i ->
                        val ch = queue.getOrNull(i)?.channel
                        if (ch != null) epgRepository.upcoming(ch) else emptyList()
                    },
                    epgVersionKey = currentEpgState,
                    isFavorite = { i ->
                        val item = queue.getOrNull(i)
                        item != null && favorites.any {
                            it.playlistId == item.playlistId && it.url == item.channel.url
                        }
                    },
                    onToggleFavorite = { i ->
                        val item = queue.getOrNull(i)
                        if (item != null) {
                            coroutineScope.launch {
                                val added = userDataRepository.toggleFavorite(
                                    item.playlistId,
                                    item.channel
                                )
                                Toast.makeText(
                                    applicationContext,
                                    getString(
                                        if (added) R.string.favorite_added
                                        else R.string.favorite_removed
                                    ),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    },
                    onQuickNavigate = { currentScreen = it },
                    onChannelChanged = { index ->
                        queue.getOrNull(index)?.let { item ->
                            // Survives Activity re-creation.
                            selectedChannelTitle = item.channel.name
                            selectedChannelUrl = item.channel.url
                            coroutineScope.launch {
                                userDataRepository.addToHistory(
                                    item.playlistId,
                                    item.channel
                                )
                            }
                        }
                    }
                )
            } else {
                currentScreen = playerReturnScreen
            }
        }
    }
    }
}

/** The action assigned to a colour key, or null for any other key. */
internal fun colorActionFor(keyCode: Int, settings: RemoteControlSettings): ColorButtonAction? =
    when (keyCode) {
        android.view.KeyEvent.KEYCODE_PROG_RED -> settings.redButtonAction
        android.view.KeyEvent.KEYCODE_PROG_GREEN -> settings.greenButtonAction
        android.view.KeyEvent.KEYCODE_PROG_YELLOW -> settings.yellowButtonAction
        android.view.KeyEvent.KEYCODE_PROG_BLUE -> settings.blueButtonAction
        else -> null
    }
