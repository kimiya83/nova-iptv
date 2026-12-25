package com.novaiptv.app.ui.playlists

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.novaiptv.app.R
import com.novaiptv.app.data.playlist.Playlist
import com.novaiptv.app.data.playlist.PlaylistType
import com.novaiptv.app.ui.theme.NovaBackground
import com.novaiptv.app.ui.theme.NovaBackgroundElevated
import com.novaiptv.app.ui.theme.NovaError
import com.novaiptv.app.ui.theme.NovaTextPrimary
import com.novaiptv.app.ui.theme.NovaTextSecondary
import com.novaiptv.app.ui.theme.nova

internal val PlaylistsCyanAccent get() = nova(0xFF00D2EC)

@Composable
internal fun PlaylistRowItem(
    playlist: Playlist,
    host: String,
    isActive: Boolean,
    rowFocusRequester: FocusRequester,
    onSelectActive: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rowInteraction = remember { MutableInteractionSource() }
    val isRowFocused by rowInteraction.collectIsFocusedAsState()
    val cardShape = RoundedCornerShape(16.dp)

    val rowScale by animateFloatAsState(
        targetValue = if (isRowFocused) 1.015f else 1f,
        label = "playlist_row_scale"
    )
    val rowBorderColor by animateColorAsState(
        targetValue = when {
            isRowFocused -> PlaylistsCyanAccent
            isActive -> PlaylistsCyanAccent.copy(alpha = 0.55f)
            else -> NovaTextSecondary.copy(alpha = 0.24f)
        },
        label = "playlist_row_border"
    )
    val rowContainerColor by animateColorAsState(
        targetValue = when {
            isRowFocused -> PlaylistsCyanAccent.copy(alpha = 0.16f)
            isActive -> PlaylistsCyanAccent.copy(alpha = 0.08f)
            else -> NovaBackgroundElevated.copy(alpha = 0.65f)
        },
        label = "playlist_row_container"
    )

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // ردیف اصلی قابل انتخاب (کلید OK پلی‌لیست را فعال کرده و به خانه برمی‌گردد)
        Row(
            modifier = Modifier
                .weight(1f)
                .scale(rowScale)
                .shadow(
                    elevation = if (isRowFocused) 14.dp else 0.dp,
                    shape = cardShape,
                    ambientColor = PlaylistsCyanAccent,
                    spotColor = PlaylistsCyanAccent
                )
                .clip(cardShape)
                .background(color = rowContainerColor, shape = cardShape)
                .border(
                    width = if (isRowFocused) 2.5.dp else 1.dp,
                    color = rowBorderColor,
                    shape = cardShape
                )
                .focusRequester(rowFocusRequester)
                .clickable(
                    interactionSource = rowInteraction,
                    indication = null,
                    role = Role.Button,
                    onClick = onSelectActive
                )
                .padding(horizontal = 22.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = playlist.name,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = if (isRowFocused || isActive) FontWeight.Bold else FontWeight.SemiBold
                    ),
                    color = NovaTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Start
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val typeLabel = stringResource(
                        if (playlist.type == PlaylistType.M3U) {
                            R.string.playlist_type_m3u
                        } else {
                            R.string.playlist_type_xtream
                        }
                    )
                    Text(
                        text = typeLabel,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = PlaylistsCyanAccent,
                        modifier = Modifier
                            .background(
                                color = PlaylistsCyanAccent.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(6.dp)
                            )
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    )

                    if (host.isNotEmpty()) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(
                                text = host,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    textDirection = TextDirection.Ltr
                                ),
                                color = NovaTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (isActive) {
                Spacer(modifier = Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .background(
                            color = PlaylistsCyanAccent.copy(alpha = 0.20f),
                            shape = RoundedCornerShape(50)
                        )
                        .border(
                            width = 1.dp,
                            color = PlaylistsCyanAccent.copy(alpha = 0.75f),
                            shape = RoundedCornerShape(50)
                        )
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.playlist_active_badge),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = PlaylistsCyanAccent
                    )
                }
            }
        }

        // دکمه‌های انتهای ردیف: ویرایش و حذف
        RowActionButton(
            icon = Icons.Outlined.Edit,
            label = stringResource(R.string.action_edit),
            isDestructive = false,
            onClick = onEditClick
        )

        RowActionButton(
            icon = Icons.Outlined.Delete,
            label = stringResource(R.string.action_delete),
            isDestructive = true,
            onClick = onDeleteClick
        )
    }
}

@Composable
private fun RowActionButton(
    icon: ImageVector,
    label: String,
    isDestructive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(14.dp)

    val accentColor = if (isDestructive) NovaError else PlaylistsCyanAccent

    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.05f else 1f,
        label = "row_action_scale"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isFocused -> accentColor
            else -> NovaTextSecondary.copy(alpha = 0.28f)
        },
        label = "row_action_border"
    )
    val containerColor by animateColorAsState(
        targetValue = when {
            isFocused -> accentColor.copy(alpha = 0.22f)
            else -> NovaBackgroundElevated.copy(alpha = 0.65f)
        },
        label = "row_action_container"
    )

    Row(
        modifier = modifier
            .scale(scale)
            .shadow(
                elevation = if (isFocused) 12.dp else 0.dp,
                shape = shape,
                ambientColor = accentColor,
                spotColor = accentColor
            )
            .clip(shape)
            .background(color = containerColor, shape = shape)
            .border(
                width = if (isFocused) 2.dp else 1.dp,
                color = borderColor,
                shape = shape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isFocused) accentColor else NovaTextPrimary,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = if (isFocused) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (isFocused) accentColor else NovaTextPrimary,
            maxLines = 1
        )
    }
}

@Composable
internal fun DeletePlaylistDialog(
    playlistName: String,
    onDismiss: () -> Unit,
    onConfirmDelete: () -> Unit
) {
    val cancelFocus = remember { FocusRequester() }
    val dialogShape = RoundedCornerShape(24.dp)

    LaunchedEffect(Unit) {
        runCatching { cancelFocus.requestFocus() }
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .widthIn(min = 360.dp, max = 520.dp)
                .clip(dialogShape)
                .background(NovaBackgroundElevated)
                .border(
                    width = 1.5.dp,
                    color = PlaylistsCyanAccent.copy(alpha = 0.45f),
                    shape = dialogShape
                )
                .padding(28.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Text(
                text = stringResource(R.string.playlist_delete_title),
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = NovaTextPrimary,
                textAlign = TextAlign.Start
            )

            Text(
                text = stringResource(R.string.playlist_delete_message, playlistName),
                style = MaterialTheme.typography.bodyLarge,
                color = NovaTextSecondary,
                textAlign = TextAlign.Start
            )

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DialogButton(
                    text = stringResource(R.string.action_cancel),
                    isDestructive = false,
                    onClick = onDismiss,
                    modifier = Modifier.focusRequester(cancelFocus)
                )
                DialogButton(
                    text = stringResource(R.string.action_delete),
                    isDestructive = true,
                    onClick = onConfirmDelete
                )
            }
        }
    }
}

@Composable
private fun DialogButton(
    text: String,
    isDestructive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(50)
    val accent = if (isDestructive) NovaError else PlaylistsCyanAccent

    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.04f else 1f,
        label = "dialog_btn_scale"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isFocused -> accent
            isDestructive -> NovaError.copy(alpha = 0.65f)
            else -> NovaTextSecondary.copy(alpha = 0.35f)
        },
        label = "dialog_btn_border"
    )
    val containerColor by animateColorAsState(
        targetValue = when {
            isFocused -> accent.copy(alpha = 0.25f)
            isDestructive -> NovaError.copy(alpha = 0.14f)
            else -> NovaBackground.copy(alpha = 0.55f)
        },
        label = "dialog_btn_container"
    )

    Box(
        modifier = modifier
            .scale(scale)
            .shadow(
                elevation = if (isFocused) 12.dp else 0.dp,
                shape = shape,
                ambientColor = accent,
                spotColor = accent
            )
            .clip(shape)
            .background(color = containerColor, shape = shape)
            .border(
                width = if (isFocused) 2.5.dp else 1.5.dp,
                color = borderColor,
                shape = shape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 24.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.SemiBold
            ),
            color = if (isFocused || isDestructive) accent else NovaTextPrimary
        )
    }
}
