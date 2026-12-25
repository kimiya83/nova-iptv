package com.novaiptv.app.ui.history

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.novaiptv.app.R
import com.novaiptv.app.ui.theme.NovaBackgroundElevated
import com.novaiptv.app.ui.theme.NovaTextPrimary
import com.novaiptv.app.ui.theme.NovaTextSecondary
import com.novaiptv.app.ui.theme.nova

private val NeonCyanAccent get() = nova(0xFF00E5FF)

@Composable
internal fun HistoryRowItem(
    name: String,
    subtitle: String,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    rowModifier: Modifier = Modifier,
    starModifier: Modifier = Modifier
) {
    val rowInteractionSource = remember { MutableInteractionSource() }
    val isRowFocused by rowInteractionSource.collectIsFocusedAsState()
    val rowShape = RoundedCornerShape(14.dp)

    val rowScale by animateFloatAsState(
        targetValue = if (isRowFocused) 1.015f else 1f,
        label = "history_row_scale"
    )
    val rowBorderColor by animateColorAsState(
        targetValue = if (isRowFocused) NeonCyanAccent else NovaTextSecondary.copy(alpha = 0.22f),
        label = "history_row_border"
    )
    val rowContainerColor by animateColorAsState(
        targetValue = if (isRowFocused) {
            NeonCyanAccent.copy(alpha = 0.14f)
        } else {
            NovaBackgroundElevated.copy(alpha = 0.60f)
        },
        label = "history_row_bg"
    )

    val starInteractionSource = remember { MutableInteractionSource() }
    val isStarFocused by starInteractionSource.collectIsFocusedAsState()
    val starShape = RoundedCornerShape(14.dp)

    val starScale by animateFloatAsState(
        targetValue = if (isStarFocused) 1.08f else 1f,
        label = "history_star_scale"
    )
    val starBorderColor by animateColorAsState(
        targetValue = when {
            isStarFocused -> NeonCyanAccent
            isFavorite -> NeonCyanAccent.copy(alpha = 0.45f)
            else -> NovaTextSecondary.copy(alpha = 0.22f)
        },
        label = "history_star_border"
    )
    val starContainerColor by animateColorAsState(
        targetValue = if (isStarFocused) {
            NeonCyanAccent.copy(alpha = 0.18f)
        } else {
            NovaBackgroundElevated.copy(alpha = 0.60f)
        },
        label = "history_star_bg"
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = rowModifier
                .weight(1f)
                .scale(rowScale)
                .shadow(
                    elevation = if (isRowFocused) 12.dp else 0.dp,
                    shape = rowShape,
                    ambientColor = NeonCyanAccent,
                    spotColor = NeonCyanAccent
                )
                .clip(rowShape)
                .background(color = rowContainerColor, shape = rowShape)
                .border(
                    width = if (isRowFocused) 2.dp else 1.dp,
                    color = rowBorderColor,
                    shape = rowShape
                )
                .clickable(
                    interactionSource = rowInteractionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = onClick
                )
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = if (isRowFocused) FontWeight.Bold else FontWeight.SemiBold
                    ),
                    color = NovaTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle.isNotEmpty()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isRowFocused) {
                            NeonCyanAccent.copy(alpha = 0.9f)
                        } else {
                            NovaTextSecondary
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Icon(
                imageVector = Icons.Outlined.PlayArrow,
                contentDescription = null,
                tint = if (isRowFocused) NeonCyanAccent else NovaTextSecondary,
                modifier = Modifier.size(26.dp)
            )
        }

        Box(
            modifier = starModifier
                .size(54.dp)
                .scale(starScale)
                .shadow(
                    elevation = if (isStarFocused) 12.dp else 0.dp,
                    shape = starShape,
                    ambientColor = NeonCyanAccent,
                    spotColor = NeonCyanAccent
                )
                .clip(starShape)
                .background(color = starContainerColor, shape = starShape)
                .border(
                    width = if (isStarFocused) 2.dp else 1.dp,
                    color = starBorderColor,
                    shape = starShape
                )
                .clickable(
                    interactionSource = starInteractionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = onToggleFavorite
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                contentDescription = stringResource(
                    if (isFavorite) R.string.favorite_remove else R.string.favorite_add
                ),
                tint = if (isFavorite || isStarFocused) NeonCyanAccent else NovaTextSecondary,
                modifier = Modifier.size(26.dp)
            )
        }
    }
}
