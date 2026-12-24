package com.novaiptv.app

import com.novaiptv.app.ui.theme.nova
import com.novaiptv.app.ui.components.ChoiceOption
import com.novaiptv.app.ui.components.NovaChoiceDialog
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novaiptv.app.data.Channel
import com.novaiptv.app.data.ChannelEditsStore
import com.novaiptv.app.data.ChannelRepository
import com.novaiptv.app.data.epg.EpgFormat
import com.novaiptv.app.data.epg.EpgRepository
import com.novaiptv.app.data.playlist.PlaylistRepository
import com.novaiptv.app.data.playlist.PlaylistType
import com.novaiptv.app.data.xtream.VodPlayItem
import com.novaiptv.app.data.xtream.VodProgressStore
import com.novaiptv.app.data.xtream.VodRepository
import com.novaiptv.app.data.user.UserDataRepository
import com.novaiptv.app.localization.LanguageManager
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
import com.novaiptv.app.ui.settings.ChannelManagementScreen
import com.novaiptv.app.ui.settings.SettingsHost
import com.novaiptv.app.ui.settings.SettingsScreen
import com.novaiptv.app.ui.sports.SportsScreen
import com.novaiptv.app.ui.theme.NovaIptvTheme
import com.novaiptv.app.ui.vod.VodNavState
import com.novaiptv.app.ui.vod.VodScreen
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

private enum class Screen {
    HOME,
    SETTINGS,
    ADD_PLAYLIST,
    EDIT_PLAYLIST,
    PLAYLISTS,
    CHANNELS,
    SEARCH,
    HISTORY,
    PLAYER,
    VOD,
    VOD_PLAYER,
    GUIDE,
    SPORTS
}

/** یک کانال در صف پخش، همراه با لیستی که از آن آمده (برای تاریخچه). */
private data class QueueItem(val playlistId: String, val channel: Channel)

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val crashPrefs = applicationContext.getSharedPreferences("crash_report", MODE_PRIVATE)
        setContent {
            val languageManager = remember { LanguageManager(applicationContext) }
            val currentLanguage = remember { languageManager.getCurrentLanguage() }
            val isRtl = remember(currentLanguage) { languageManager.isRtl(currentLanguage) }
            val playlistRepository = remember { PlaylistRepository(applicationContext) }
            val userDataRepository = remember { UserDataRepository(applicationContext) }
            val channelRepository = remember { ChannelRepository(applicationContext) }
            val vodRepository = remember { VodRepository(applicationContext) }
            val epgRepository = remember { EpgRepository(applicationContext) }
            val vodProgressStore = remember { VodProgressStore(applicationContext) }
            val vodNavState = remember { VodNavState() }
            val coroutineScope = rememberCoroutineScope()

            LaunchedEffect(playlistRepository, userDataRepository) {
                playlistRepository.load()
                userDataRepository.load()
            }

            val playlists by playlistRepository.playlists.collectAsState()
            val history by userDataRepository.history.collectAsState()
            val favorites by userDataRepository.favorites.collectAsState()
            val activePlaylistId by playlistRepository.activeId.collectAsState()

            var currentScreen by rememberSaveable { mutableStateOf(Screen.HOME) }
            var addPlaylistReturnScreen by rememberSaveable { mutableStateOf(Screen.HOME) }
            var playerReturnScreen by rememberSaveable { mutableStateOf(Screen.CHANNELS) }
            var editingPlaylistId by rememberSaveable { mutableStateOf<String?>(null) }
            var selectedChannelTitle by rememberSaveable { mutableStateOf("") }
            var selectedChannelUrl by rememberSaveable { mutableStateOf("") }
            var playerBackend by remember { mutableStateOf(PlayerPrefs.getBackend(applicationContext)) }
            var continueJob by remember { mutableStateOf<Job?>(null) }
            var crashText by remember { mutableStateOf(crashPrefs.getString("last", null)) }

            var playerQueue by remember { mutableStateOf<List<QueueItem>>(emptyList()) }
            var playerStartIndex by remember { mutableIntStateOf(0) }

            var vodItems by remember { mutableStateOf<List<VodPlayItem>>(emptyList()) }
            var vodStartIndex by remember { mutableIntStateOf(0) }

            val playQueue: (Screen, List<QueueItem>, Int) -> Unit = { fromScreen, queue, index ->
                val item = queue.getOrNull(index)
                if (item != null) {
                    playerReturnScreen = fromScreen
                    playerQueue = queue
                    playerStartIndex = index
                    selectedChannelTitle = item.channel.name
                    selectedChannelUrl = item.channel.url
                    currentScreen = Screen.PLAYER
                    coroutineScope.launch {
                        userDataRepository.addToHistory(item.playlistId, item.channel)
                    }
                }
            }

            continueJob?.let { job ->
                val cancel = {
                    job.cancel()
                    continueJob = null
                }
                NovaChoiceDialog(
                    title = "در حال بارگذاری…  Loading…",
                    options = listOf(ChoiceOption("لغو  Cancel") { cancel() }),
                    onDismiss = { cancel() }
                )
            }

            var askExit by remember { mutableStateOf(false) }
            BackHandler(enabled = currentScreen == Screen.HOME) { askExit = true }
            if (askExit) {
                NovaChoiceDialog(
                    title = "خارج می‌شوید؟  Exit?",
                    options = listOf(
                        ChoiceOption("ماندن  Stay") { askExit = false },
                        ChoiceOption("خروج  Exit") { finish() }
                    ),
                    onDismiss = { askExit = false }
                )
            }

            BackHandler(enabled = currentScreen != Screen.HOME) {
                currentScreen = when (currentScreen) {
                    Screen.PLAYER -> playerReturnScreen
                    Screen.VOD_PLAYER -> Screen.VOD
                    Screen.ADD_PLAYLIST -> addPlaylistReturnScreen
                    Screen.EDIT_PLAYLIST -> {
                        editingPlaylistId = null
                        Screen.PLAYLISTS
                    }
                    Screen.PLAYLISTS,
                    Screen.CHANNELS,
                    Screen.SEARCH,
                    Screen.HISTORY,
                    Screen.VOD,
                    Screen.GUIDE,
                    Screen.SPORTS,
                    Screen.SETTINGS,
                    Screen.HOME -> Screen.HOME
                }
            }

            CompositionLocalProvider(
                LocalLayoutDirection provides if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
            ) {
                NovaIptvTheme {
                    val crash = crashText
                    if (crash != null) {
                        CrashScreen(
                            text = crash,
                            onDismiss = {
                                crashPrefs.edit().remove("last").apply()
                                crashText = null
                            }
                        )
                    } else {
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
                                    onPowerClick = { finish() }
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
                                    userDataRepository = userDataRepository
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
                                                    val name = edits.engineByUrl[item.channel.url]
                                                        ?: edits.engineByGroup[item.channel.group]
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
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing) VlcEngine.release()
    }
}

@Composable
private fun CrashScreen(text: String, onDismiss: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(nova(0xFF101418))
            .safeDrawingPadding()
            .padding(16.dp)
    ) {
        Text(
            text = "CRASH REPORT - screenshot this",
            color = nova(0xFFFF6B6B),
            fontSize = 16.sp
        )
        Button(onClick = onDismiss, modifier = Modifier.padding(vertical = 8.dp)) {
            Text("Continue")
        }
        SelectionContainer {
            Text(
                text = text.take(3500),
                color = Color.White,
                fontSize = 11.sp,
                modifier = Modifier.verticalScroll(rememberScrollState())
            )
        }
    }
}
