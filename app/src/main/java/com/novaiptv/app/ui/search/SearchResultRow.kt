package com.novaiptv.app.ui.search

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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novaiptv.app.R
import com.novaiptv.app.data.Channel
import com.novaiptv.app.data.epg.EpgFormat
import com.novaiptv.app.data.epg.NowNext
import com.novaiptv.app.ui.theme.NovaBackgroundElevated
import com.novaiptv.app.ui.theme.NovaTextPrimary
import com.novaiptv.app.ui.theme.NovaTextSecondary
import com.novaiptv.app.ui.theme.nova

internal val SearchNeonCyanAccent get() = nova(0xFF00E5FF)

@Composable
internal fun SearchResultRow(
    channel: Channel,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    rowModifier: Modifier = Modifier,
    starModifier: Modifier = Modifier,
    nowNext: NowNext? = null
) {
    val rowInteractionSource = remember { MutableInteractionSource() }
    val isRowFocused by rowInteractionSource.collectIsFocusedAsState()
    val rowShape = RoundedCornerShape(14.dp)

    val rowScale by animateFloatAsState(
        targetValue = if (isRowFocused) 1.015f else 1f,
        label = "search_row_scale"
    )
    val rowBorderColor by animateColorAsState(
        targetValue = if (isRowFocused) SearchNeonCyanAccent else NovaTextSecondary.copy(alpha = 0.22f),
        label = "search_row_border"
    )
    val rowContainerColor by animateColorAsState(
        targetValue = if (isRowFocused) {
            SearchNeonCyanAccent.copy(alpha = 0.14f)
        } else {
            NovaBackgroundElevated.copy(alpha = 0.60f)
        },
        label = "search_row_bg"
    )

    val starInteractionSource = remember { MutableInteractionSource() }
    val isStarFocused by starInteractionSource.collectIsFocusedAsState()
    val starShape = RoundedCornerShape(14.dp)

    val starScale by animateFloatAsState(
        targetValue = if (isStarFocused) 1.08f else 1f,
        label = "search_star_scale"
    )
    val starBorderColor by animateColorAsState(
        targetValue = when {
            isStarFocused -> SearchNeonCyanAccent
            isFavorite -> SearchNeonCyanAccent.copy(alpha = 0.45f)
            else -> NovaTextSecondary.copy(alpha = 0.22f)
        },
        label = "search_star_border"
    )
    val starContainerColor by animateColorAsState(
        targetValue = if (isStarFocused) {
            SearchNeonCyanAccent.copy(alpha = 0.18f)
        } else {
            NovaBackgroundElevated.copy(alpha = 0.60f)
        },
        label = "search_star_bg"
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
                    ambientColor = SearchNeonCyanAccent,
                    spotColor = SearchNeonCyanAccent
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
                    text = channel.name,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = if (isRowFocused) FontWeight.Bold else FontWeight.SemiBold
                    ),
                    color = NovaTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (channel.group.isNotEmpty()) {
                    Text(
                        text = channel.group,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isRowFocused) {
                            SearchNeonCyanAccent.copy(alpha = 0.9f)
                        } else {
                            NovaTextSecondary
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                // نمایش کوتاه برنامه در حال پخش یا بعدی از EPG
                val rowContext = LocalContext.current
                val epgLine = remember(nowNext, rowContext) {
                    val cur = nowNext?.now
                    val nxt = nowNext?.next
                    when {
                        cur != null -> "${cur.title} (${EpgFormat.range(rowContext, cur)})"
                        nxt != null -> "${rowContext.getString(R.string.guide_next)}: ${nxt.title} (${EpgFormat.range(rowContext, nxt)})"
                        else -> null
                    }
                }
                if (epgLine != null) {
                    Text(
                        text = epgLine,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.sp,
                            textDirection = TextDirection.Content
                        ),
                        color = if (isRowFocused) SearchNeonCyanAccent else NovaTextSecondary.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Icon(
                imageVector = Icons.Outlined.PlayArrow,
                contentDescription = null,
                tint = if (isRowFocused) SearchNeonCyanAccent else NovaTextSecondary,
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
                    ambientColor = SearchNeonCyanAccent,
                    spotColor = SearchNeonCyanAccent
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
                tint = if (isFavorite || isStarFocused) SearchNeonCyanAccent else NovaTextSecondary,
                modifier = Modifier.size(26.dp)
            )
        }
    }
}
