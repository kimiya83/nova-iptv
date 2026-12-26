package com.novaiptv.app.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.VerticalAlignBottom
import androidx.compose.material.icons.filled.VerticalAlignTop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novaiptv.app.R
import com.novaiptv.app.ui.components.novaFocusSurface

import com.novaiptv.app.data.PriorityMoveDirection
import com.novaiptv.app.data.SelectionPriority

/** جهت جابه‌جایی موارد انتخاب‌شده در لیست */
internal enum class BulkMoveDirection {
    UP,
    DOWN,
    TOP,
    BOTTOM;

    fun toPriorityDirection(): PriorityMoveDirection = when (this) {
        UP -> PriorityMoveDirection.UP
        DOWN -> PriorityMoveDirection.DOWN
        TOP -> PriorityMoveDirection.TOP
        BOTTOM -> PriorityMoveDirection.BOTTOM
    }
}

/**
 * جابه‌جایی گروهی موارد انتخاب‌شده با حفظ دقیق ترتیب زمان تیک‌زدن کاربر.
 * خروجی یک لیست جدید از کلیدها (URL کانال‌ها یا نام دسته‌ها) است.
 */
internal fun reorderSelectedItems(
    allKeys: List<String>,
    selectedOrderedKeys: List<String>,
    direction: BulkMoveDirection
): List<String> = SelectionPriority.reorderBySelectionOrder(
    allKeys = allKeys,
    selectedOrderedKeys = selectedOrderedKeys,
    direction = direction.toPriorityDirection()
)

@Composable
internal fun CategoryEngineOverwriteDialog(
    overrideCount: Int,
    engineName: String,
    onKeepChannelOverrides: () -> Unit,
    onOverwriteAll: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ManageBgBottom,
        titleContentColor = Color.White,
        textContentColor = ManageTextSecondary,
        title = {
            Text(
                text = stringResource(R.string.engine_override_dialog_title),
                fontWeight = FontWeight.Bold,
                fontSize = 19.sp
            )
        },
        text = {
            Text(
                text = stringResource(R.string.engine_override_dialog_message, overrideCount, engineName),
                fontSize = 14.sp,
                lineHeight = 20.sp
            )
        },
        confirmButton = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MoveDialogRow(
                    icon = Icons.Filled.Folder,
                    label = stringResource(R.string.engine_override_keep),
                    testTag = "engine_override_keep_button",
                    onClick = onKeepChannelOverrides
                )
                MoveDialogRow(
                    icon = Icons.Filled.Add,
                    label = stringResource(R.string.engine_override_replace),
                    testTag = "engine_override_replace_button",
                    onClick = onOverwriteAll
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(stringResource(R.string.action_cancel), color = ManageCyan)
            }
        }
    )
}

@Composable
internal fun BulkMoveOptionsDialog(
    selectedCount: Int,
    onMove: (BulkMoveDirection) -> Unit,
    onOpenPreciseMove: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ManageBgBottom,
        titleContentColor = Color.White,
        textContentColor = ManageTextSecondary,
        title = {
            Text(
                text = stringResource(R.string.bulk_edit_move_dialog_title, selectedCount),
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MoveDialogRow(
                    icon = Icons.Filled.VerticalAlignTop,
                    label = stringResource(R.string.bulk_edit_move_top),
                    testTag = "bulk_move_top_button",
                    onClick = { onMove(BulkMoveDirection.TOP) }
                )
                MoveDialogRow(
                    icon = Icons.Filled.ArrowUpward,
                    label = stringResource(R.string.bulk_edit_move_up),
                    testTag = "bulk_move_up_button",
                    onClick = { onMove(BulkMoveDirection.UP) }
                )
                MoveDialogRow(
                    icon = Icons.Filled.ArrowDownward,
                    label = stringResource(R.string.bulk_edit_move_down),
                    testTag = "bulk_move_down_button",
                    onClick = { onMove(BulkMoveDirection.DOWN) }
                )
                MoveDialogRow(
                    icon = Icons.Filled.VerticalAlignBottom,
                    label = stringResource(R.string.bulk_edit_move_bottom),
                    testTag = "bulk_move_bottom_button",
                    onClick = { onMove(BulkMoveDirection.BOTTOM) }
                )
                if (onOpenPreciseMove != null) {
                    MoveDialogRow(
                        icon = Icons.Filled.ArrowUpward,
                        label = stringResource(R.string.bulk_edit_move_precise),
                        testTag = "bulk_move_precise_button",
                        onClick = onOpenPreciseMove
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(stringResource(R.string.action_cancel), color = ManageCyan)
            }
        }
    )
}

@Composable
private fun MoveDialogRow(
    icon: ImageVector,
    label: String,
    testTag: String,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(10.dp)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .novaFocusSurface(
                interactionSource = interaction,
                shape = shape,
                unfocusedContainerColor = ManageCardNormal,
                unfocusedBorderColor = ManageCardBorder,
                onClick = onClick
            )
            .testTag(testTag),
        shape = shape,
        color = Color.Transparent
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = ManageCyan, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
            Text(label, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
internal fun BulkCategoryTargetDialog(
    title: String,
    categories: List<String>,
    onNewCategory: () -> Unit,
    onSelectCategory: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ManageBgBottom,
        titleContentColor = Color.White,
        textContentColor = ManageTextSecondary,
        title = {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 20.sp)
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "__new_category__") {
                    val interaction = remember { MutableInteractionSource() }
                    val shape = RoundedCornerShape(10.dp)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .novaFocusSurface(
                                interactionSource = interaction,
                                shape = shape,
                                unfocusedContainerColor = ManageCyan.copy(alpha = 0.14f),
                                unfocusedBorderColor = ManageCyan.copy(alpha = 0.5f),
                                onClick = onNewCategory
                            )
                            .testTag("bulk_new_category_button"),
                        shape = shape,
                        color = Color.Transparent
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, tint = ManageCyan, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.bulk_edit_new_category),
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
                items(items = categories, key = { it }) { catName ->
                    val interaction = remember { MutableInteractionSource() }
                    val shape = RoundedCornerShape(10.dp)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .novaFocusSurface(
                                interactionSource = interaction,
                                shape = shape,
                                unfocusedContainerColor = ManageCardNormal,
                                unfocusedBorderColor = ManageCardBorder,
                                onClick = { onSelectCategory(catName) }
                            ),
                        shape = shape,
                        color = Color.Transparent,
                        border = BorderStroke(0.dp, Color.Transparent)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Folder, contentDescription = null, tint = ManageCyan, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = catName,
                                color = Color.White,
                                fontSize = 15.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(stringResource(R.string.action_cancel), color = ManageCyan)
            }
        }
    )
}
