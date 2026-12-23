package com.example.iptv.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.example.iptv.R
import com.example.iptv.player.ContentSection
import com.example.iptv.player.MediaItemDescriptor
import com.example.iptv.ui.channels.SectionListScreen

@Composable
fun LibraryNavigation(
    state: AppNavState,
    section: ContentSection,
    onSelectItem: (MediaItemDescriptor) -> Unit,
    onBack: () -> Unit
) {
    val title = when (section) {
        ContentSection.LIVE_CHANNELS -> stringResource(R.string.channels_title)
        ContentSection.MOVIES -> stringResource(R.string.vod_title)
        ContentSection.SERIES -> stringResource(R.string.series_title)
        ContentSection.SPORTS -> stringResource(R.string.sports_title)
    }
    SectionListScreen(
        title = title,
        items = state.items.filter { it.category == section },
        progressStore = state.watchProgressStore,
        favoritesStore = state.favoritesStore,
        qualitySelectionStore = state.qualitySelectionStore,
        autoQuality = state.autoQuality,
        miniMenuEnabled = state.miniMenuEnabled,
        miniMenuMultiSelect = state.miniMenuMultiSelect,
        miniMenuActions = state.miniMenuActions,
        currentEngine = state.engineType,
        onEngineSelected = state::setEngine,
        customCategories = state.customCategories(),
        onCreateCategory = state::createCategory,
        onItemsChanged = { updated -> state.saveSectionItems(section, updated) },
        epgRepository = state.epgRepository,
        onSelectItem = onSelectItem,
        onBack = onBack
    )
}
