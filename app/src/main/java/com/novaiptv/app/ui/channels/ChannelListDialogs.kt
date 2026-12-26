package com.novaiptv.app.ui.channels

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.novaiptv.app.data.Channel
import com.novaiptv.app.data.ChannelEditsStore
import com.novaiptv.app.data.ChannelRepository
import com.novaiptv.app.data.playlist.Playlist
import com.novaiptv.app.player.QualityPrefs
import com.novaiptv.app.ui.components.ChoiceOption
import com.novaiptv.app.ui.components.NovaChoiceDialog
import com.novaiptv.app.ui.components.NovaQualityPickerDialog
import com.novaiptv.app.ui.components.QualityChoice
import com.novaiptv.app.ui.components.engineOptions
import com.novaiptv.app.ui.components.parseBackend

@Composable
internal fun GroupContextMenuDialog(
    context: Context,
    menuGroup: String,
    editPlaylistId: String,
    uiState: ChannelListUiState,
    selectedGroup: String,
    onUpdateUiState: (ChannelListUiState) -> Unit,
    onSelectGroup: (String) -> Unit,
    onOpenEngineMenu: (String) -> Unit,
    onReload: () -> Unit,
    onDismiss: () -> Unit
) {
    val editsStore = ChannelEditsStore.of(context)
    val visibleGroups = (uiState as? ChannelListUiState.Loaded)?.groups ?: emptyList()
    val groupIndex = visibleGroups.indexOf(menuGroup)

    fun swapGroups(delta: Int) {
        val target = groupIndex + delta
        if (groupIndex !in visibleGroups.indices || target !in visibleGroups.indices) return
        val order = visibleGroups.toMutableList()
        val tmp = order[groupIndex]
        order[groupIndex] = order[target]
        order[target] = tmp
        editsStore.update(editPlaylistId) { current ->
            current.copy(groupOrder = order + current.groupOrder.filter { it !in order })
        }
        (uiState as? ChannelListUiState.Loaded)?.let { onUpdateUiState(it.copy(groups = order.toList())) }
        onReload()
    }

    fun moveGroup(toStart: Boolean) {
        val order = visibleGroups.toMutableList()
        if (!order.remove(menuGroup)) return
        if (toStart) order.add(0, menuGroup) else order.add(menuGroup)
        editsStore.update(editPlaylistId) { current ->
            current.copy(groupOrder = order + current.groupOrder.filter { it !in order })
        }
        (uiState as? ChannelListUiState.Loaded)?.let { onUpdateUiState(it.copy(groups = order.toList())) }
        onReload()
    }

    val menuOptions = buildList {
        if (groupIndex > 0) add(ChoiceOption("بردن به اول لیست") { moveGroup(true) })
        if (groupIndex in 0 until visibleGroups.lastIndex) add(ChoiceOption("بردن به آخر لیست") { moveGroup(false) })
        if (groupIndex > 0) add(ChoiceOption("بالا بردن دسته") { swapGroups(-1) })
        if (groupIndex in 0 until visibleGroups.lastIndex) add(ChoiceOption("پایین بردن دسته") { swapGroups(1) })
        add(
            ChoiceOption("پنهان کردن دسته") {
                editsStore.update(editPlaylistId) { it.copy(hiddenGroups = it.hiddenGroups + menuGroup) }
                if (selectedGroup == menuGroup) onSelectGroup(GROUP_ALL)
                (uiState as? ChannelListUiState.Loaded)?.let { loaded ->
                    onUpdateUiState(
                        loaded.copy(
                            channels = loaded.channels.filterNot { it.group == menuGroup },
                            groups = loaded.groups - menuGroup
                        )
                    )
                }
                onReload()
            }
        )
        add(ChoiceOption("موتور پخش این دسته…") { onOpenEngineMenu(menuGroup) })
    }
    NovaChoiceDialog(title = menuGroup, options = menuOptions, onDismiss = onDismiss)
}

@Composable
internal fun MyCategoriesControllerDialog(
    context: Context,
    playlist: Playlist,
    channelsRepo: ChannelRepository,
    isPersian: Boolean,
    allGroups: List<String>,
    onAllGroupsLoaded: (List<String>) -> Unit,
    onDismissAndReload: () -> Unit
) {
    val editsStore = ChannelEditsStore.of(context)
    var hidden by remember { mutableStateOf(editsStore.editsFor(playlist.id).hiddenGroups) }
    LaunchedEffect(playlist.id) {
        val result = channelsRepo.fetchChannels(playlist, applyEdits = false)
        if (result is ChannelRepository.Result.Success) {
            onAllGroupsLoaded(result.channels.map { it.group }.distinct().filter { it.isNotBlank() })
        }
    }
    fun saveHidden(value: Set<String>) {
        hidden = value
        editsStore.update(playlist.id) { it.copy(hiddenGroups = value) }
    }
    MyCategoriesDialog(
        groups = allGroups,
        hidden = hidden,
        isPersian = isPersian,
        onToggle = { saveHidden(if (it in hidden) hidden - it else hidden + it) },
        onShowAll = { saveHidden(emptySet()) },
        onDismiss = onDismissAndReload
    )
}

@Composable
internal fun GroupEngineMenuDialog(
    context: Context,
    engineGroup: String,
    editPlaylistId: String,
    onDismiss: () -> Unit
) {
    val editsStore = ChannelEditsStore.of(context)
    val currentEngine = parseBackend(editsStore.editsFor(editPlaylistId).engineByGroup[engineGroup])
    NovaChoiceDialog(
        title = "موتور پخش «$engineGroup»",
        options = engineOptions(currentEngine) { picked ->
            // اولویت: تنظیم اختصاصی هر کانال (engineByUrl) دست‌نخورده می‌ماند.
            editsStore.update(editPlaylistId) { current ->
                val map = current.engineByGroup.toMutableMap()
                if (picked == null) map.remove(engineGroup) else map[engineGroup] = picked.name
                current.copy(engineByGroup = map)
            }
        },
        onDismiss = onDismiss
    )
}

@Composable
internal fun ChannelQualityPickerDialog(
    context: Context,
    pickerChannel: Channel,
    onPick: () -> Unit,
    onDismiss: () -> Unit
) {
    val pickerKey = "${pickerChannel.group}|${pickerChannel.name}"
    val rememberedLabel = QualityPrefs.rememberedLabel(context, pickerKey)
    NovaQualityPickerDialog(
        title = pickerChannel.name,
        choices = pickerChannel.variants.map { v ->
            QualityChoice(
                label = v.label,
                hint = qualityHintFor(v.rank),
                selected = v.label == rememberedLabel
            )
        },
        initialIndex = pickerChannel.variants.indexOfFirst { it.label == rememberedLabel }.coerceAtLeast(0),
        onPick = { i ->
            QualityPrefs.remember(context, pickerKey, pickerChannel.variants[i].label)
            onPick()
        },
        onDismiss = onDismiss
    )
}
