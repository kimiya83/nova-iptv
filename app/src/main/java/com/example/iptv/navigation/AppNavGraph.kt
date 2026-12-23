package com.example.iptv.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.iptv.locale.LanguageManager
import com.example.iptv.player.ContentSection
import com.example.iptv.ui.channels.EpisodePickerDialog
import com.example.iptv.ui.history.HistoryScreen
import com.example.iptv.ui.search.SearchScreen
import com.example.iptv.ui.settings.SettingsScreen
import com.example.iptv.ui.theme.TvPalette

@Composable
fun AppNavGraph(currentLanguage: String, onToggleLanguage: () -> Unit) {
    val context = LocalContext.current
    val localizedContext = remember(currentLanguage) {
        LanguageManager.wrapContext(context, currentLanguage)
    }
    val direction = if (currentLanguage == "fa") LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(
        LocalContext provides localizedContext,
        LocalLayoutDirection provides direction
    ) {
        val navController = rememberNavController()
        val state = remember(context) { AppNavState(context) }

        DisposableEffect(state) {
            onDispose {
                state.persistCurrentVodProgress()
                state.releasePlayers()
                state.close()
            }
        }

        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(TvPalette.BackgroundAccent, TvPalette.Background))
            )
        ) {
            NavHost(
                navController = navController,
                startDestination = Routes.HOME,
                modifier = Modifier.onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (event.key) {
                        Key.MediaPlayPause, Key.MediaPlay, Key.MediaPause -> {
                            state.togglePlayback()
                            true
                        }
                        else -> false
                    }
                }
            ) {
                composable(Routes.HOME) {
                    HomeNavigation(
                        state = state,
                        onToggleLanguage = onToggleLanguage,
                        onOpenPlaylists = { navController.navigate(Routes.PLAYLISTS) },
                        onOpenChannels = { navController.navigate(Routes.CHANNELS) },
                        onOpenMovies = { navController.navigate(Routes.VOD) },
                        onOpenSeries = { navController.navigate(Routes.SERIES) },
                        onOpenSports = { navController.navigate(Routes.SPORTS) },
                        onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                        onOpenSearch = { navController.navigate(Routes.SEARCH) },
                        onOpenHistory = { navController.navigate(Routes.HISTORY) }
                    )
                }
                composable(Routes.PLAYLISTS) {
                    PlaylistNavigation(state) { navController.popBackStack() }
                }
                composable(Routes.CHANNELS) {
                    LibraryNavigation(
                        state = state,
                        section = ContentSection.LIVE_CHANNELS,
                        onSelectItem = { item -> state.playItem(item, navController) },
                        onBack = { navController.popBackStack() }
                    )
                }
                composable(Routes.VOD) {
                    LibraryNavigation(
                        state = state,
                        section = ContentSection.MOVIES,
                        onSelectItem = { item -> state.playItem(item, navController) },
                        onBack = { navController.popBackStack() }
                    )
                }
                composable(Routes.SERIES) {
                    LibraryNavigation(
                        state = state,
                        section = ContentSection.SERIES,
                        onSelectItem = { item -> state.playItem(item, navController) },
                        onBack = { navController.popBackStack() }
                    )
                }
                composable(Routes.SPORTS) {
                    LibraryNavigation(
                        state = state,
                        section = ContentSection.SPORTS,
                        onSelectItem = { item -> state.playItem(item, navController) },
                        onBack = { navController.popBackStack() }
                    )
                }
                composable(Routes.SEARCH) {
                    SearchScreen(
                        allItems = state.items,
                        onSelectItem = { state.playItem(it, navController) },
                        onBack = { navController.popBackStack() }
                    )
                }
                composable(Routes.HISTORY) {
                    HistoryScreen(
                        items = state.historyStore.load(),
                        onSelectItem = { state.playItem(it, navController) },
                        onClear = { state.historyStore.clear() },
                        onBack = { navController.popBackStack() }
                    )
                }
                composable(Routes.SETTINGS) {
                    SettingsScreen(
                        brightness = state.screenBrightness,
                        onBrightnessChange = state::setScreenBrightness,
                        autoQuality = state.autoQuality,
                        onAutoQualityChange = state::setAutoQuality,
                        engine = state.engineType,
                        onEngineChange = state::setEngine,
                        miniMenuEnabled = state.miniMenuEnabled,
                        onMiniMenuEnabledChange = state::setMiniMenuEnabled,
                        miniMenuMultiSelect = state.miniMenuMultiSelect,
                        onMiniMenuMultiSelectChange = state::setMiniMenuMultiSelect,
                        miniMenuActions = state.miniMenuActions,
                        onMiniMenuActionChange = state::setMiniMenuAction,
                        onBack = { navController.popBackStack() }
                    )
                }
                composable(Routes.PLAYER) {
                    PlayerNavigation(state) {
                        state.persistCurrentVodProgress()
                        state.releasePlayers()
                        navController.popBackStack()
                    }
                }
            }

            state.pendingSeries?.let { series ->
                EpisodePickerDialog(
                    series = series,
                    onSelect = { episode ->
                        state.pendingSeries = null
                        state.playItem(episode, navController)
                    },
                    onDismiss = { state.pendingSeries = null }
                )
            }
        }
    }
}
