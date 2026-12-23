package com.example.iptv.navigation

import androidx.compose.runtime.Composable
import com.example.iptv.player.ContentSection
import com.example.iptv.ui.home.HomeScreen

@Composable
fun HomeNavigation(
    state: AppNavState,
    onToggleLanguage: () -> Unit,
    onOpenPlaylists: () -> Unit,
    onOpenChannels: () -> Unit,
    onOpenMovies: () -> Unit,
    onOpenSeries: () -> Unit,
    onOpenSports: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenHistory: () -> Unit
) {
    HomeScreen(
        liveCount = state.items.count { it.category == ContentSection.LIVE_CHANNELS },
        moviesCount = state.items.count { it.category == ContentSection.MOVIES },
        seriesCount = state.items.count { it.category == ContentSection.SERIES },
        sportsCount = state.items.count { it.category == ContentSection.SPORTS },
        totalItemsCount = state.items.size,
        onToggleLanguage = onToggleLanguage,
        onOpenPlaylists = onOpenPlaylists,
        onOpenChannels = onOpenChannels,
        onOpenMovies = onOpenMovies,
        onOpenSeries = onOpenSeries,
        onOpenSports = onOpenSports,
        onOpenSettings = onOpenSettings,
        onOpenSearch = onOpenSearch,
        onOpenHistory = onOpenHistory
    )
}
