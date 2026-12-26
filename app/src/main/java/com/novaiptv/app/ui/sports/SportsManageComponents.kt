package com.novaiptv.app.ui.sports

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.ClearAll
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.FlipToBack
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VerticalAlignBottom
import androidx.compose.material.icons.outlined.VerticalAlignTop
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novaiptv.app.R
import com.novaiptv.app.data.Channel
import com.novaiptv.app.localization.LocaleFormatter
import com.novaiptv.app.player.PlayerBackend
import com.novaiptv.app.ui.components.engineLabel
import com.novaiptv.app.ui.components.engineShortLabel

/** چک‌باکس ظریف + شماره اولویت انتخاب (فقط در حالت مدیریت نمایش داده می‌شود). */
@Composable
internal fun SportsSelectionCheckbox(
    checked: Boolean,
    orderNumber: Int?,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
    ) {
        Icon(
            imageVector = if (checked) Icons.Outlined.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
            contentDescription = stringResource(
                if (checked) R.string.bulk_edit_checked else R.string.bulk_edit_unchecked
            ),
            tint = if (checked) SportsPalette.Turquoise else SportsPalette.TextSecondary,
            modifier = Modifier.size(21.dp)
        )
        if (checked && orderNumber != null) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(SportsPalette.Turquoise)
                    .padding(horizontal = 5.dp, vertical = 1.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = orderNumber.toString(),
                    color = SportsPalette.BgMatte,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/** نشان کوچک موتور پخش اختصاصی (Exo / VLC HW / VLC SW). */
@Composable
internal fun SportsEngineBadge(backend: PlayerBackend, inherited: Boolean = false) {
    val prefix = if (inherited) "↳ " else ""
    Text(
        text = "$prefix${engineShortLabel(backend)}",
        color = if (inherited) SportsPalette.TextSecondary else SportsPalette.TurquoiseSoft,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(if (inherited) Color(0x18FFFFFF) else SportsPalette.OceanBlue.copy(alpha = 0.4f))
            .padding(horizontal = 5.dp, vertical = 2.dp)
    )
}

/** نوار انتخاب حالت مدیریت (فقط وقتی Manage فعال است نمایش داده می‌شود). */
@Composable
internal fun SportsManageHeaderBar(
    selectedCount: Int,
    defaultEngine: PlayerBackend?,
    onSelectAll: () -> Unit,
    onInvert: () -> Unit,
    onClearSelection: () -> Unit,
    onOpenDefaultEngine: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SportsPalette.BgSidebar)
            .border(1.dp, SportsPalette.BorderSelected, RoundedCornerShape(12.dp))
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(
                R.string.sports_mgr_selected_count,
                selectedCount
            ),
            color = SportsPalette.TurquoiseSoft,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 6.dp)
        )
        SportsManageChip(
            icon = Icons.Outlined.SelectAll,
            label = stringResource(R.string.sports_mgr_select_all),
            testTag = "sports_mgr_select_all",
            onClick = onSelectAll
        )
        SportsManageChip(
            icon = Icons.Outlined.FlipToBack,
            label = stringResource(R.string.sports_mgr_invert),
            testTag = "sports_mgr_invert",
            onClick = onInvert
        )
        SportsManageChip(
            icon = Icons.Outlined.ClearAll,
            label = stringResource(R.string.sports_mgr_deselect_all),
            enabled = selectedCount > 0,
            testTag = "sports_mgr_clear",
            onClick = onClearSelection
        )
        val engineText = defaultEngine?.let { engineShortLabel(it) } ?: "App"
        SportsManageChip(
            icon = Icons.Outlined.Tune,
            label = "${stringResource(R.string.sports_mgr_default_engine)}: $engineText",
            testTag = "sports_mgr_default_engine",
            onClick = onOpenDefaultEngine
        )
    }
}

/**
 * نوار عملیات گروهی — مطابق نیاز کاربر، فقط هنگام انتخاب حداقل یک مورد نمایش داده می‌شود.
 */
@Composable
internal fun SportsBulkActionBar(
    allHidden: Boolean,
    canRemoveFromCategory: Boolean,
    onMove: () -> Unit,
    onFavorites: () -> Unit,
    onEngine: () -> Unit,
    onToggleHide: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onReorder: () -> Unit,
    onRemoveFromCategory: () -> Unit,
    onDeleteFromPlaylist: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SportsPalette.SurfaceElevated)
            .border(1.dp, SportsPalette.Turquoise.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SportsManageChip(
            icon = Icons.Outlined.DriveFileMove,
            label = stringResource(R.string.sports_mgr_move),
            highlighted = true,
            testTag = "sports_bulk_move",
            onClick = onMove
        )
        SportsManageChip(
            icon = Icons.Outlined.StarOutline,
            label = stringResource(R.string.sports_mgr_favorites),
            testTag = "sports_bulk_favorites",
            onClick = onFavorites
        )
        SportsManageChip(
            icon = Icons.Outlined.PlayCircle,
            label = stringResource(R.string.sports_mgr_engine),
            testTag = "sports_bulk_engine",
            onClick = onEngine
        )
        SportsManageChip(
            icon = if (allHidden) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
            label = stringResource(if (allHidden) R.string.sports_mgr_unhide else R.string.sports_mgr_hide),
            testTag = "sports_bulk_hide",
            onClick = onToggleHide
        )
        SportsManageChip(
            icon = Icons.Outlined.ArrowUpward,
            label = stringResource(R.string.bulk_edit_move_up),
            testTag = "sports_bulk_up",
            onClick = onMoveUp
        )
        SportsManageChip(
            icon = Icons.Outlined.ArrowDownward,
            label = stringResource(R.string.bulk_edit_move_down),
            testTag = "sports_bulk_down",
            onClick = onMoveDown
        )
        SportsManageChip(
            icon = Icons.Outlined.SwapVert,
            label = stringResource(R.string.sports_mgr_reorder),
            testTag = "sports_bulk_reorder",
            onClick = onReorder
        )
        SportsManageChip(
            icon = Icons.Outlined.RemoveCircleOutline,
            label = stringResource(R.string.sports_mgr_remove_cat),
            enabled = canRemoveFromCategory,
            testTag = "sports_bulk_remove_cat",
            onClick = onRemoveFromCategory
        )
        SportsManageChip(
            icon = Icons.Outlined.DeleteForever,
            label = stringResource(R.string.sports_mgr_delete_playlist),
            danger = true,
            testTag = "sports_bulk_delete_playlist",
            onClick = onDeleteFromPlaylist
        )
    }
}

@Composable
private fun SportsManageChip(
    icon: ImageVector,
    label: String,
    testTag: String,
    enabled: Boolean = true,
    highlighted: Boolean = false,
    danger: Boolean = false,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(10.dp)
    val bg = when {
        danger -> SportsPalette.Error.copy(alpha = 0.16f)
        highlighted -> SportsPalette.Turquoise.copy(alpha = 0.18f)
        else -> SportsPalette.Surface
    }
    val border = when {
        danger -> SportsPalette.Error.copy(alpha = 0.45f)
        highlighted -> SportsPalette.Turquoise.copy(alpha = 0.55f)
        else -> SportsPalette.BorderSubtle
    }
    val iconTint = when {
        danger -> SportsPalette.Error
        highlighted -> SportsPalette.Turquoise
        else -> SportsPalette.TurquoiseSoft
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .sportsFocusCard(
                interactionSource = interaction,
                shape = shape,
                enabled = enabled,
                unfocusedContainer = bg,
                unfocusedBorder = border,
                focusedBorderWidth = 1.5.dp,
                scaleOnFocus = 1.03f,
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag(testTag)
    ) {
        Icon(icon, contentDescription = label, tint = iconTint, modifier = Modifier.size(17.dp))
        Text(
            text = label,
            color = if (danger) SportsPalette.Error else SportsPalette.TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
internal fun SportsUndoBanner(
    message: String,
    onUndo: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(SportsPalette.SurfaceElevated)
            .border(1.dp, SportsPalette.BorderSelected, RoundedCornerShape(14.dp))
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Text(
            text = message,
            color = SportsPalette.TextPrimary,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        SportsManageChip(
            icon = Icons.Outlined.SwapVert,
            label = stringResource(R.string.sports_mgr_undo),
            highlighted = true,
            testTag = "sports_mgr_undo_button",
            onClick = onUndo
        )
    }
}

/** دیالوگ چندمرحله‌ای انتقال واقعی به دسته مقصد با انتخاب موقعیت (ابتدا / انتها / قبل از / بعد از کانال). */
@Composable
internal fun SportsMoveDestinationDialog(
    selectedCount: Int,
    movedUrls: Set<String>,
    allSportsChannels: List<Channel>,
    sportsState: SportsManageState,
    onConfirm: (SportsCategory, SportsMovePlacement, String?) -> Unit,
    onDismiss: () -> Unit
) {
    var targetCat by remember { mutableStateOf<SportsCategory?>(null) }
    var pendingPlacement by remember { mutableStateOf<SportsMovePlacement?>(null) }

    val availableCats = remember {
        listOf(
            SportsCategory.FOOTBALL,
            SportsCategory.BASKETBALL,
            SportsCategory.TENNIS,
            SportsCategory.OTHER
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SportsPalette.BgNavy,
        titleContentColor = SportsPalette.TextPrimary,
        textContentColor = SportsPalette.TextSecondary,
        title = {
            val titleText = when {
                pendingPlacement != null -> stringResource(R.string.sports_mgr_pick_anchor_title)
                targetCat != null -> stringResource(
                    R.string.sports_mgr_place_title,
                    stringResource(sportsCategoryLabelRes(targetCat!!))
                )
                else -> stringResource(R.string.sports_mgr_move_title, selectedCount)
            }
            Text(titleText, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        },
        text = {
            val chosenCat = targetCat
            val chosenPlacement = pendingPlacement
            when {
                chosenCat == null -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        availableCats.forEach { cat ->
                            SportsDialogRow(
                                label = stringResource(sportsCategoryLabelRes(cat)),
                                testTag = "sports_move_target_${cat.id}",
                                onClick = { targetCat = cat }
                            )
                        }
                    }
                }
                chosenPlacement == null -> {
                    val anchorCandidates = SportsCategoryClassifier
                        .channelsForCategory(allSportsChannels, chosenCat, sportsState)
                        .filterNot { it.url in movedUrls }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SportsDialogRow(
                            label = stringResource(R.string.sports_mgr_place_start),
                            testTag = "sports_move_place_start",
                            onClick = { onConfirm(chosenCat, SportsMovePlacement.START, null) }
                        )
                        SportsDialogRow(
                            label = stringResource(R.string.sports_mgr_place_end),
                            testTag = "sports_move_place_end",
                            onClick = { onConfirm(chosenCat, SportsMovePlacement.END, null) }
                        )
                        if (anchorCandidates.isNotEmpty()) {
                            SportsDialogRow(
                                label = stringResource(R.string.sports_mgr_place_before),
                                testTag = "sports_move_place_before",
                                onClick = { pendingPlacement = SportsMovePlacement.BEFORE }
                            )
                            SportsDialogRow(
                                label = stringResource(R.string.sports_mgr_place_after),
                                testTag = "sports_move_place_after",
                                onClick = { pendingPlacement = SportsMovePlacement.AFTER }
                            )
                        }
                    }
                }
                else -> {
                    val anchorCandidates = remember(allSportsChannels, chosenCat, sportsState, movedUrls) {
                        SportsCategoryClassifier
                            .channelsForCategory(allSportsChannels, chosenCat, sportsState)
                            .filterNot { it.url in movedUrls }
                    }
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 300.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        itemsIndexed(anchorCandidates, key = { idx, ch -> "anc_${ch.url}_$idx" }) { _, ch ->
                            SportsDialogRow(
                                label = ch.name,
                                testTag = "sports_move_anchor_${ch.name}",
                                onClick = { onConfirm(chosenCat, chosenPlacement, ch.url) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.action_cancel), color = SportsPalette.TurquoiseSoft)
            }
        }
    )
}

@Composable
internal fun SportsReorderDialog(
    selectedCount: Int,
    onMove: (SportsReorderDirection) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SportsPalette.BgNavy,
        titleContentColor = SportsPalette.TextPrimary,
        title = {
            Text(
                text = stringResource(R.string.sports_mgr_reorder_title, selectedCount),
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SportsDialogRow(
                    icon = Icons.Outlined.VerticalAlignTop,
                    label = stringResource(R.string.bulk_edit_move_top),
                    testTag = "sports_reorder_top",
                    onClick = { onMove(SportsReorderDirection.TOP) }
                )
                SportsDialogRow(
                    icon = Icons.Outlined.ArrowUpward,
                    label = stringResource(R.string.bulk_edit_move_up),
                    testTag = "sports_reorder_up",
                    onClick = { onMove(SportsReorderDirection.UP) }
                )
                SportsDialogRow(
                    icon = Icons.Outlined.ArrowDownward,
                    label = stringResource(R.string.bulk_edit_move_down),
                    testTag = "sports_reorder_down",
                    onClick = { onMove(SportsReorderDirection.DOWN) }
                )
                SportsDialogRow(
                    icon = Icons.Outlined.VerticalAlignBottom,
                    label = stringResource(R.string.bulk_edit_move_bottom),
                    testTag = "sports_reorder_bottom",
                    onClick = { onMove(SportsReorderDirection.BOTTOM) }
                )
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.action_cancel), color = SportsPalette.TurquoiseSoft)
            }
        }
    )
}

/** دیالوگ انتخاب موتور واقعی پروژه (ExoPlayer و حالت‌های VLC). */
@Composable
internal fun SportsEnginePickerDialog(
    title: String,
    defaultOptionLabel: String,
    current: PlayerBackend?,
    onPick: (PlayerBackend?) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SportsPalette.BgNavy,
        titleContentColor = SportsPalette.TextPrimary,
        title = { Text(title, fontWeight = FontWeight.Bold, fontSize = 18.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SportsDialogRow(
                    label = (if (current == null) "✓ " else "") + defaultOptionLabel,
                    selected = current == null,
                    testTag = "sports_engine_default",
                    onClick = { onPick(null) }
                )
                PlayerBackend.entries.forEach { backend ->
                    SportsDialogRow(
                        label = (if (current == backend) "✓ " else "") + engineLabel(backend),
                        selected = current == backend,
                        testTag = "sports_engine_${backend.name}",
                        onClick = { onPick(backend) }
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.action_cancel), color = SportsPalette.TurquoiseSoft)
            }
        }
    )
}

@Composable
internal fun SportsEngineOverwriteConfirmDialog(
    overrideCount: Int,
    engineName: String,
    onKeepChannelOverrides: () -> Unit,
    onOverwriteAll: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SportsPalette.BgNavy,
        titleContentColor = SportsPalette.TextPrimary,
        textContentColor = SportsPalette.TextSecondary,
        title = {
            Text(stringResource(R.string.engine_override_dialog_title), fontWeight = FontWeight.Bold, fontSize = 18.sp)
        },
        text = {
            Text(
                stringResource(R.string.engine_override_dialog_message, overrideCount, engineName),
                fontSize = 13.sp
            )
        },
        confirmButton = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SportsDialogRow(
                    label = stringResource(R.string.engine_override_keep),
                    testTag = "sports_engine_keep_overrides",
                    onClick = onKeepChannelOverrides
                )
                SportsDialogRow(
                    label = stringResource(R.string.engine_override_replace),
                    testTag = "sports_engine_replace_overrides",
                    onClick = onOverwriteAll
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.action_cancel), color = SportsPalette.TurquoiseSoft)
            }
        }
    )
}

@Composable
internal fun SportsPermanentDeleteConfirmDialog(
    count: Int,
    onConfirmDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SportsPalette.BgNavy,
        titleContentColor = SportsPalette.TextPrimary,
        textContentColor = SportsPalette.TextSecondary,
        title = {
            Text(stringResource(R.string.sports_mgr_delete_confirm_title), fontWeight = FontWeight.Bold, fontSize = 18.sp)
        },
        text = {
            Text(stringResource(R.string.sports_mgr_delete_confirm_msg, count), fontSize = 13.sp)
        },
        confirmButton = {
            TextButton(
                onClick = onConfirmDelete,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("sports_delete_confirm_button")
            ) {
                Text(
                    stringResource(R.string.sports_mgr_delete_confirm_action),
                    color = SportsPalette.Error,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.action_cancel), color = SportsPalette.TurquoiseSoft)
            }
        }
    )
}

@Composable
private fun SportsDialogRow(
    label: String,
    testTag: String,
    icon: ImageVector? = null,
    selected: Boolean = false,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .sportsFocusCard(
                interactionSource = interaction,
                shape = RoundedCornerShape(10.dp),
                selected = selected,
                unfocusedContainer = SportsPalette.Surface,
                focusedBorderWidth = 1.5.dp,
                scaleOnFocus = 1.02f,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag(testTag)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = SportsPalette.TurquoiseSoft, modifier = Modifier.size(18.dp))
        }
        Text(
            text = label,
            color = SportsPalette.TextPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
