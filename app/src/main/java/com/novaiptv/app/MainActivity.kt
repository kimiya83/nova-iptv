package com.novaiptv.app

import android.os.Bundle
import android.os.SystemClock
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
import com.novaiptv.app.data.ChannelRepository
import com.novaiptv.app.data.epg.EpgRepository
import com.novaiptv.app.data.playlist.PlaylistRepository
import com.novaiptv.app.data.user.UserDataRepository
import com.novaiptv.app.data.xtream.VodPlayItem
import com.novaiptv.app.data.xtream.VodProgressStore
import com.novaiptv.app.data.xtream.VodRepository
import com.novaiptv.app.localization.LanguageManager
import com.novaiptv.app.navigation.AppNavGraph
import com.novaiptv.app.navigation.QueueItem
import com.novaiptv.app.navigation.Screen
import com.novaiptv.app.player.PlayerPrefs
import com.novaiptv.app.player.VlcEngine
import com.novaiptv.app.ui.components.ChoiceOption
import com.novaiptv.app.ui.components.NovaChoiceDialog
import com.novaiptv.app.ui.theme.NovaIptvTheme
import com.novaiptv.app.ui.theme.nova
import com.novaiptv.app.ui.vod.VodNavState
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private var lastExitPress = 0L

    /** خروج با دو بار زدن پشت سر هم، بدون پنجرهٔ تأیید. */
    internal fun requestExit() {
        val now = SystemClock.elapsedRealtime()
        if (lastExitPress != 0L && now - lastExitPress < 2000L) {
            finish()
        } else {
            lastExitPress = now
            Toast.makeText(
                applicationContext,
                "برای خروج دوباره بزنید  Press again to exit",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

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

            val playlistsState = playlistRepository.playlists.collectAsState()
            val historyState = userDataRepository.history.collectAsState()
            val favoritesState = userDataRepository.favorites.collectAsState()
            val activePlaylistIdState = playlistRepository.activeId.collectAsState()

            val currentScreenState = rememberSaveable { mutableStateOf(Screen.HOME) }
            var currentScreen by currentScreenState
            val addPlaylistReturnScreenState = rememberSaveable { mutableStateOf(Screen.HOME) }
            var addPlaylistReturnScreen by addPlaylistReturnScreenState
            val playerReturnScreenState = rememberSaveable { mutableStateOf(Screen.CHANNELS) }
            var playerReturnScreen by playerReturnScreenState
            val editingPlaylistIdState = rememberSaveable { mutableStateOf<String?>(null) }
            var editingPlaylistId by editingPlaylistIdState
            val selectedChannelTitleState = rememberSaveable { mutableStateOf("") }
            var selectedChannelTitle by selectedChannelTitleState
            val selectedChannelUrlState = rememberSaveable { mutableStateOf("") }
            var selectedChannelUrl by selectedChannelUrlState
            val playerBackendState = remember { mutableStateOf(PlayerPrefs.getBackend(applicationContext)) }
            val continueJobState = remember { mutableStateOf<Job?>(null) }
            var continueJob by continueJobState
            var crashText by remember { mutableStateOf(crashPrefs.getString("last", null)) }

            val playerQueueState = remember { mutableStateOf<List<QueueItem>>(emptyList()) }
            var playerQueue by playerQueueState
            val playerStartIndexState = remember { mutableIntStateOf(0) }
            var playerStartIndex by playerStartIndexState

            val vodItemsState = remember { mutableStateOf<List<VodPlayItem>>(emptyList()) }
            val vodStartIndexState = remember { mutableIntStateOf(0) }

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

            BackHandler(enabled = currentScreen == Screen.HOME) { requestExit() }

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
                        AppNavGraph(
                            playlistRepository = playlistRepository,
                            userDataRepository = userDataRepository,
                            channelRepository = channelRepository,
                            vodRepository = vodRepository,
                            epgRepository = epgRepository,
                            vodProgressStore = vodProgressStore,
                            vodNavState = vodNavState,
                            languageManager = languageManager,
                            currentLanguage = currentLanguage,
                            coroutineScope = coroutineScope,
                            playQueue = playQueue,
                            playlistsState = playlistsState,
                            historyState = historyState,
                            favoritesState = favoritesState,
                            activePlaylistIdState = activePlaylistIdState,
                            currentScreenState = currentScreenState,
                            addPlaylistReturnScreenState = addPlaylistReturnScreenState,
                            playerReturnScreenState = playerReturnScreenState,
                            editingPlaylistIdState = editingPlaylistIdState,
                            selectedChannelTitleState = selectedChannelTitleState,
                            selectedChannelUrlState = selectedChannelUrlState,
                            playerBackendState = playerBackendState,
                            continueJobState = continueJobState,
                            playerQueueState = playerQueueState,
                            playerStartIndexState = playerStartIndexState,
                            vodItemsState = vodItemsState,
                            vodStartIndexState = vodStartIndexState
                        )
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
