package com.novaiptv.app.navigation

import android.content.Context
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import com.novaiptv.app.data.ChannelRepository
import com.novaiptv.app.data.epg.EpgRepository
import com.novaiptv.app.data.playlist.PlaylistRepository
import com.novaiptv.app.data.user.UserDataRepository
import com.novaiptv.app.data.xtream.VodPlayItem
import com.novaiptv.app.data.xtream.VodProgressStore
import com.novaiptv.app.data.xtream.VodRepository
import com.novaiptv.app.localization.LanguageManager
import com.novaiptv.app.player.PlayerBackend
import com.novaiptv.app.player.PlayerPrefs
import com.novaiptv.app.ui.vod.VodNavState
import kotlinx.coroutines.Job

/**
 * Holds shared app dependencies and navigation/player state in one place.
 * Keeps [AppNavGraph] and [com.novaiptv.app.MainActivity] from passing 20+ parameters.
 */
internal class AppSession(
    context: Context,
    val languageManager: LanguageManager = LanguageManager(context.applicationContext),
    val playlistRepository: PlaylistRepository = PlaylistRepository(context.applicationContext),
    val userDataRepository: UserDataRepository = UserDataRepository(context.applicationContext),
    val channelRepository: ChannelRepository = ChannelRepository(context.applicationContext),
    val vodRepository: VodRepository = VodRepository(context.applicationContext),
    val epgRepository: EpgRepository = EpgRepository(context.applicationContext),
    val vodProgressStore: VodProgressStore = VodProgressStore(context.applicationContext),
    val vodNavState: VodNavState = VodNavState()
) {
    val currentLanguage: String = languageManager.getCurrentLanguage()
    val isRtl: Boolean = languageManager.isRtl(currentLanguage)

    // --- Navigation ---
    val currentScreen: MutableState<Screen> = mutableStateOf(Screen.HOME)
    val addPlaylistReturnScreen: MutableState<Screen> = mutableStateOf(Screen.HOME)
    val playerReturnScreen: MutableState<Screen> = mutableStateOf(Screen.CHANNELS)
    val editingPlaylistId: MutableState<String?> = mutableStateOf(null)

    // --- Live player queue ---
    val selectedChannelTitle: MutableState<String> = mutableStateOf("")
    val selectedChannelUrl: MutableState<String> = mutableStateOf("")
    val playerBackend: MutableState<PlayerBackend> =
        mutableStateOf(PlayerPrefs.getBackend(context.applicationContext))
    val continueJob: MutableState<Job?> = mutableStateOf(null)
    val playerQueue: MutableState<List<QueueItem>> = mutableStateOf(emptyList())
    val playerStartIndex: MutableIntState = mutableIntStateOf(0)

    // --- VOD player ---
    val vodItems: MutableState<List<VodPlayItem>> = mutableStateOf(emptyList())
    val vodStartIndex: MutableIntState = mutableIntStateOf(0)

    /** Start live playback from [fromScreen] at [index] in [queue]. */
    fun playQueue(fromScreen: Screen, queue: List<QueueItem>, index: Int): QueueItem? {
        val item = queue.getOrNull(index) ?: return null
        playerReturnScreen.value = fromScreen
        playerQueue.value = queue
        playerStartIndex.intValue = index
        selectedChannelTitle.value = item.channel.name
        selectedChannelUrl.value = item.channel.url
        currentScreen.value = Screen.PLAYER
        return item
    }

    fun navigate(to: Screen) {
        currentScreen.value = to
    }

    fun goBackFrom(current: Screen): Screen {
        return when (current) {
            Screen.PLAYER -> playerReturnScreen.value
            Screen.VOD_PLAYER -> Screen.VOD
            Screen.ADD_PLAYLIST -> addPlaylistReturnScreen.value
            Screen.EDIT_PLAYLIST -> Screen.PLAYLISTS
            Screen.CHANNELS, Screen.SEARCH, Screen.HISTORY,
            Screen.PLAYLISTS, Screen.SETTINGS, Screen.VOD,
            Screen.GUIDE, Screen.SPORTS -> Screen.HOME
            Screen.HOME -> Screen.HOME
        }
    }
}
