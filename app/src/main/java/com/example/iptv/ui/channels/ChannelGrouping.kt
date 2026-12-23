package com.example.iptv.ui.channels

import com.example.iptv.player.MediaItemDescriptor

internal data class ChannelGroup(
    val key: String,
    val title: String,
    val variants: List<MediaItemDescriptor>
)

internal fun cleanChannelTitle(value: String): String = value
    .replace(Regex("(?i)\\b(4K|UHD|FHD|FULL\\s?HD|1080P|720P|HD|SD)\\b"), " ")
    .replace(Regex("[\\[\\](){},._-]+"), " ")
    .replace(Regex("\\s+"), " ")
    .trim()
    .ifBlank { value.trim() }

internal fun channelKey(item: MediaItemDescriptor): String =
    "${item.category.name}:${cleanChannelTitle(item.title).lowercase()}:${item.groupTitle.lowercase()}"

internal fun qualityLabel(title: String): String = when {
    Regex("(?i)4K|UHD").containsMatchIn(title) -> "4K"
    Regex("(?i)FHD|FULL\\s?HD|1080P").containsMatchIn(title) -> "FHD"
    Regex("(?i)720P|\\bHD\\b").containsMatchIn(title) -> "HD"
    Regex("(?i)\\bSD\\b").containsMatchIn(title) -> "SD"
    else -> "Source"
}

internal fun qualityRank(title: String): Int = when (qualityLabel(title)) {
    "4K" -> 4
    "FHD" -> 3
    "HD" -> 2
    "SD" -> 1
    else -> 0
}

internal fun buildChannelGroups(items: List<MediaItemDescriptor>): List<ChannelGroup> =
    items.withIndex()
        .groupBy { channelKey(it.value) }
        .values
        .sortedBy { group -> group.minOf { it.index } }
        .map { indexed ->
            val variants = indexed.map { it.value }.sortedByDescending { qualityRank(it.title) }
            ChannelGroup(
                key = channelKey(variants.first()),
                title = cleanChannelTitle(variants.first().title),
                variants = variants
            )
        }

internal fun moveGroupToEdge(
    group: ChannelGroup,
    first: Boolean,
    groups: List<ChannelGroup>,
    onItemsChanged: (List<MediaItemDescriptor>) -> Unit
) {
    val from = groups.indexOfFirst { it.key == group.key }
    if (from < 0) return
    val reordered = groups.toMutableList().apply {
        val item = removeAt(from)
        add(if (first) 0 else size, item)
    }
    onItemsChanged(reordered.flatMap { it.variants })
}

internal fun moveGroupOrder(
    group: ChannelGroup,
    direction: Int,
    groups: List<ChannelGroup>,
    onItemsChanged: (List<MediaItemDescriptor>) -> Unit
) {
    val from = groups.indexOfFirst { it.key == group.key }
    val to = from + direction
    if (from !in groups.indices || to !in groups.indices) return
    val reordered = groups.toMutableList().apply { add(to, removeAt(from)) }
    onItemsChanged(reordered.flatMap { it.variants })
}
