package com.novaiptv.app.ui.channels

import android.content.Context
import com.novaiptv.app.data.Channel
import com.novaiptv.app.data.ChannelEditsStore

internal const val GROUP_ALL = ""
internal const val GROUP_FAVORITES = "__nova_favorites__"

/**
 * Remembers last category / channel position so returning from the player
 * restores the same place in the list.
 */
internal object ListMemory {
    var group: String = GROUP_ALL
    var index: Int = 0
    var inChannels: Boolean = false
}

/**
 * Filters the loaded channel list by the selected group / favorites,
 * applying any saved custom order for that group.
 */
internal fun filterChannelsForGroup(
    context: Context,
    loaded: ChannelListUiState.Loaded,
    selectedGroup: String,
    activeFavoriteUrls: Set<String>
): List<Channel> {
    return when (selectedGroup) {
        GROUP_ALL -> loaded.channels
        GROUP_FAVORITES -> {
            val order = ChannelEditsStore.of(context)
                .editsFor(loaded.playlist.id)
                .channelOrder[GROUP_FAVORITES]
                .orEmpty()
            val rank = HashMap<String, Int>(order.size)
            order.forEachIndexed { index, url -> rank[url] = index }
            loaded.channels
                .filter { it.isIn(activeFavoriteUrls) }
                .sortedBy { rank[it.url] ?: Int.MAX_VALUE }
        }
        else -> loaded.channels.filter { it.group == selectedGroup }
    }
}

/** Builds sidebar category entries (All, Favorites, then playlist groups). */
internal fun buildCategoryEntries(
    loaded: ChannelListUiState.Loaded,
    activeFavoriteUrls: Set<String>,
    allLabel: String,
    favLabel: String
): List<CategoryEntry> {
    val counts = loaded.channels.groupingBy { it.group }.eachCount()
    return buildList {
        add(CategoryEntry(GROUP_ALL, allLabel, loaded.channels.size))
        add(
            CategoryEntry(
                GROUP_FAVORITES,
                favLabel,
                loaded.channels.count { it.isIn(activeFavoriteUrls) }
            )
        )
        loaded.groups.forEach { add(CategoryEntry(it, it, counts[it] ?: 0)) }
    }
}
