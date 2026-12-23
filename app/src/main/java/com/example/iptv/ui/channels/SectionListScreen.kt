package com.example.iptv.ui.channels

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items as lazyItems
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.iptv.R
import com.example.iptv.data.EpgRepository
import com.example.iptv.data.FavoritesStore
import com.example.iptv.data.QualitySelectionStore
import com.example.iptv.data.WatchProgressStore
import com.example.iptv.player.ContentSection
import com.example.iptv.player.MediaItemDescriptor
import com.example.iptv.player.PlayerEngineType
import com.example.iptv.ui.theme.TvPalette

@Composable
fun SectionListScreen(
    title: String,
    items: List<MediaItemDescriptor>,
    progressStore: WatchProgressStore,
    epgRepository: EpgRepository,
    favoritesStore: FavoritesStore,
    qualitySelectionStore: QualitySelectionStore,
    autoQuality: Boolean,
    miniMenuEnabled: Boolean,
    miniMenuMultiSelect: Boolean,
    miniMenuActions: Set<String>,
    currentEngine: PlayerEngineType,
    onEngineSelected: (PlayerEngineType) -> Unit,
    customCategories: List<String>,
    onCreateCategory: (String) -> Unit,
    onItemsChanged: (List<MediaItemDescriptor>) -> Unit,
    onSelectItem: (MediaItemDescriptor) -> Unit,
    onBack: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var favoritesOnly by remember { mutableStateOf(false) }
    var selectedCategory by remember { mutableStateOf("All") }

    val groups = remember(items) { buildChannelGroups(items) }
    val categories = remember(items, customCategories) {
        (listOf("All") + items.map { it.groupTitle }.filter { it.isNotBlank() }.distinct().sorted() + customCategories)
            .distinct()
    }

    val visibleGroups = remember(groups, query, favoritesOnly, selectedCategory, favoritesStore) {
        groups.filter { group ->
            val favOk = !favoritesOnly || group.variants.any { favoritesStore.isFavorite(it) }
            val catOk = selectedCategory == "All" || group.variants.any { it.groupTitle == selectedCategory }
            val queryOk = query.isBlank() ||
                group.title.contains(query, ignoreCase = true) ||
                group.variants.any { it.title.contains(query, ignoreCase = true) }
            favOk && catOk && queryOk
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedButton(onClick = onBack) { Text(stringResource(R.string.back_home)) }
            Text(title, color = TvPalette.TextPrimary, modifier = Modifier.weight(1f))
            Text("${visibleGroups.size}", color = TvPalette.TextSecondary)
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = TvPalette.Surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            BasicTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                textStyle = androidx.compose.ui.text.TextStyle(color = TvPalette.TextPrimary),
                cursorBrush = SolidColor(TvPalette.FocusAccent),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                decorationBox = { inner ->
                    if (query.isEmpty()) {
                        Text(stringResource(R.string.channel_search), color = TvPalette.TextSecondary)
                    }
                    inner()
                }
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChipButton(
                label = if (favoritesOnly) "Favorites ✓" else "Favorites",
                selected = favoritesOnly,
                onClick = { favoritesOnly = !favoritesOnly }
            )
            Text(
                "Engine: ${currentEngine.name}",
                color = TvPalette.TextSecondary,
                modifier = Modifier
                    .align(Alignment.CenterVertically)
                    .clickable {
                        val next = when (currentEngine) {
                            PlayerEngineType.EXO_PLAYER -> PlayerEngineType.VLC_FALLBACK
                            PlayerEngineType.VLC_FALLBACK -> PlayerEngineType.MPV
                            PlayerEngineType.MPV -> PlayerEngineType.EXO_PLAYER
                        }
                        onEngineSelected(next)
                    }
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            categories.forEach { category ->
                FilterChipButton(
                    label = category,
                    selected = selectedCategory == category,
                    onClick = { selectedCategory = category }
                )
            }
        }

        if (visibleGroups.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    if (items.isEmpty()) stringResource(R.string.channel_no_content)
                    else stringResource(R.string.channel_no_match),
                    color = TvPalette.TextSecondary
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                lazyItems(visibleGroups, key = { it.key }) { group ->
                    ChannelRow(
                        group = group,
                        isFavorite = group.variants.any { favoritesStore.isFavorite(it) },
                        progressMs = group.variants.maxOfOrNull { progressStore.getProgress(it) } ?: 0L,
                        nowTitle = group.variants.firstOrNull()?.let { epgRepository.nowNextFor(it).now?.title },
                        onPlay = {
                            val selected = if (autoQuality) {
                                group.variants.maxByOrNull { qualityRank(it.title) }
                            } else {
                                qualitySelectionStore.selected(group.key, group.variants)
                                    ?: group.variants.maxByOrNull { qualityRank(it.title) }
                            }
                            onSelectItem(selected ?: group.variants.first())
                        },
                        onToggleFavorite = {
                            val anyFav = group.variants.any { favoritesStore.isFavorite(it) }
                            group.variants.forEach { item ->
                                val fav = favoritesStore.isFavorite(item)
                                if (fav == anyFav) favoritesStore.toggle(item)
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterChipButton(label: String, selected: Boolean, onClick: () -> Unit) {
    if (selected) {
        Button(onClick = onClick) { Text(label) }
    } else {
        OutlinedButton(onClick = onClick) { Text(label) }
    }
}

@Composable
private fun ChannelRow(
    group: ChannelGroup,
    isFavorite: Boolean,
    progressMs: Long,
    nowTitle: String?,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = TvPalette.Surface),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPlay)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(group.title, color = TvPalette.TextPrimary)
                val quality = qualityLabel(group.variants.firstOrNull()?.title.orEmpty())
                val subtitle = buildString {
                    append(quality)
                    if (group.variants.size > 1) append(" · ${group.variants.size} versions")
                    if (progressMs > 0L) append(" · resume")
                    if (!nowTitle.isNullOrBlank()) append(" · Now: $nowTitle")
                }
                Text(subtitle, color = TvPalette.TextSecondary)
            }
            TextButton(onClick = onToggleFavorite) {
                Text(if (isFavorite) "★" else "☆", color = TvPalette.FocusAccent)
            }
            Spacer(Modifier.width(4.dp))
            Text("Play ›", color = TvPalette.FocusAccent)
        }
    }
}
