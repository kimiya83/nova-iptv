package com.novaiptv.app.ui.channels

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.novaiptv.app.data.Channel

/**
 * Mutable UI state for the channel list screen.
 * Keeps related flags together so ChannelListScreen does not declare
 * a long sequence of independent remember { } blocks for the same concern.
 */
internal class ChannelListUiController(
    initialGroup: String = ListMemory.group,
    initialIndex: Int = ListMemory.index,
    initialShowChannels: Boolean = ListMemory.inChannels
) {
    var uiState by mutableStateOf<ChannelListUiState>(ChannelListUiState.Loading)
    var reloadTrigger by mutableIntStateOf(0)
    var forceRefresh by mutableStateOf(false)
    var loadedSourceKey by mutableStateOf<String?>(null)
    var contentVersion by mutableIntStateOf(0)

    var selectedGroup by mutableStateOf(initialGroup)
    var showChannels by mutableStateOf(initialShowChannels)
    var focusedChannelIndex by mutableIntStateOf(initialIndex)

    var groupMenu by mutableStateOf<String?>(null)
    var engineMenuGroup by mutableStateOf<String?>(null)
    var channelMenu by mutableStateOf<Channel?>(null)
    var showMyCategories by mutableStateOf(false)
    var qualityPickerFor by mutableStateOf<Int?>(null)
    var allGroups by mutableStateOf<List<String>>(emptyList())
    var focusChannelsTick by mutableIntStateOf(0)
    var requestedContentFocusKey by mutableStateOf<String?>(null)

    fun persistListMemory() {
        ListMemory.group = selectedGroup
        ListMemory.index = focusedChannelIndex
        ListMemory.inChannels = showChannels
    }

    fun requestReload(force: Boolean = false) {
        if (force) forceRefresh = true
        reloadTrigger++
    }
}
