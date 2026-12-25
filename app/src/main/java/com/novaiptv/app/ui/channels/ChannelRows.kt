package com.novaiptv.app.ui.channels

import com.novaiptv.app.ui.theme.nova
import androidx.compose.material3.Button
import androidx.compose.foundation.focusable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.novaiptv.app.R
import com.novaiptv.app.data.Channel
import com.novaiptv.app.data.epg.EpgFormat
import com.novaiptv.app.data.epg.NowNext
import com.novaiptv.app.ui.components.longOkPress
import com.novaiptv.app.ui.theme.NovaTextSecondary
import java.util.Locale
import kotlin.math.abs

private val RowShape = RoundedCornerShape(10.dp)

private val RowHighlightBrush get() = Brush.horizontalGradient(
    listOf(nova(0x5500D8F0), nova(0x3300A8CC))
)

/**
 * ظاهر یک‌دست برای ردیف دسته‌ها و کانال‌ها، بدون کاشی.
 * فقط ردیف فوکوس‌شده کادر و درخشش دارد؛ ردیف «جاری» (دستهٔ انتخاب‌شده یا کانال پیش‌نمایش)
 * فقط یک نوار باریک در ابتدای ردیف می‌گیرد، که در راست‌به‌چپ سمت راست می‌شود.
 */
internal fun Modifier.flatListRow(highlighted: Boolean, current: Boolean = false): Modifier =
    this
        .drawBehind {
            if (highlighted) {
                val cr = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                floatArrayOf(0.22f, 0.14f, 0.07f).forEachIndexed { idx, a ->
                    drawRoundRect(
                        color = NeonCyan.copy(alpha = a),
                        cornerRadius = cr,
                        style = Stroke(width = ((idx + 1) * 5).dp.toPx())
                    )
                }
            } else {
                drawLine(
                    color = nova(0x14FFFFFF),
                    start = Offset(16.dp.toPx(), size.height),
                    end = Offset(size.width - 16.dp.toPx(), size.height),
                    strokeWidth = 1.dp.toPx()
                )
                if (current) {
                    val barW = 4.dp.toPx()
                    val barH = 24.dp.toPx()
                    val x = if (layoutDirection == LayoutDirection.Rtl) size.width - barW else 0f
                    drawRoundRect(
                        color = NeonCyan,
                        topLeft = Offset(x, (size.height - barH) / 2f),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                    )
                }
            }
        }
        .clip(RowShape)
        .then(
            if (highlighted) {
                Modifier
                    .background(RowHighlightBrush, RowShape)
                    .border(2.dp, NeonCyan, RowShape)
            } else {
                Modifier
            }
        )

/** وقتی دسته خالی است (مثلاً منتخب‌ها)، چپ و راست و OK هم برمی‌گردد به دسته‌ها. */
@Composable
internal fun EmptyChannelsBox(
    text: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Box(
        modifier = modifier
            .focusRequester(focus)
            .focusable()
            .onKeyEvent { e ->
                if (e.type == KeyEventType.KeyDown &&
                    (e.key == Key.DirectionLeft || e.key == Key.DirectionRight ||
                        e.key == Key.DirectionCenter || e.key == Key.Enter)
                ) {
                    onBack()
                    true
                } else {
                    false
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleLarge,
            color = NovaTextSecondary,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
internal fun NeonChannelRow(
    numberText: String,
    channel: Channel,
    isSelected: Boolean,
    isFavorite: Boolean,
    onFocus: () -> Unit,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onLongPress: () -> Unit,
    onLeadingKey: () -> Unit,
    modifier: Modifier = Modifier,
    nowNext: NowNext? = null
) {
    val context = LocalContext.current
    val rowInteraction = remember { MutableInteractionSource() }
    val isRowFocused by rowInteraction.collectIsFocusedAsState()
    val highlighted = isRowFocused || isSelected

    val scale by animateFloatAsState(if (isRowFocused) 1.015f else 1f, label = "row_scale")
    val qualityTag = remember(channel) { detectQualityBadge(channel.variants.firstOrNull()?.label ?: channel.name) }
    val regionTag = remember(channel.group) { shortRegionOrGroup(channel.group) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .scale(scale)
            .flatListRow(highlighted = isRowFocused, current = isSelected)
            .onKeyEvent { e ->
                if (isRowFocused && e.type == KeyEventType.KeyDown &&
                    (e.key == Key.DirectionLeft || e.key == Key.DirectionRight)) {
                    onLeadingKey()
                    true
                } else {
                    false
                }
            }
            .onFocusChanged { if (it.isFocused) onFocus() }
            .longOkPress { onLongPress() }
            .clickable(
                interactionSource = rowInteraction,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = numberText,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Medium,
                fontSize = 16.sp
            ),
            color = if (highlighted) Color.White else NovaTextSecondary,
            modifier = Modifier.width(54.dp)
        )

        ChannelBadge(
            name = channel.name,
            logoUrl = channel.logo
        )

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = channel.name,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 16.sp,
                    textDirection = TextDirection.Content
                ),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (channel.variants.size > 1) {
                Text(
                    text = "${channel.variants.size} Quality",
                    color = if (highlighted) NeonCyan else NovaTextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1
                )
            }
            // نمایش خلاصهٔ برنامه در حال پخش یا بعدی از EPG
            val epgLine = remember(nowNext, context) {
                val cur = nowNext?.now
                val nxt = nowNext?.next
                when {
                    cur != null -> "${cur.title} (${EpgFormat.range(context, cur)})"
                    nxt != null -> "${context.getString(R.string.guide_next)}: ${nxt.title} (${EpgFormat.range(context, nxt)})"
                    else -> null
                }
            }
            if (epgLine != null) {
                Text(
                    text = epgLine,
                    color = if (highlighted) NeonCyanSoft else NovaTextSecondary.copy(alpha = 0.85f),
                    fontSize = 12.sp,
                    style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Content),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (qualityTag != null) {
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .border(
                        width = 1.2.dp,
                        color = if (highlighted) NeonCyan else NeonCyanSoft.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(6.dp)
                    )
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            ) {
                Text(
                    text = qualityTag,
                    color = if (highlighted) NeonCyan else NeonCyanSoft,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (isFavorite || highlighted) {
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                contentDescription = stringResource(
                    if (isFavorite) R.string.favorite_remove else R.string.favorite_add
                ),
                tint = if (isFavorite) GoldStar else NovaTextSecondary,
                modifier = Modifier
                    .size(22.dp)
                    .focusProperties { canFocus = false }
                    .clickable(onClick = onToggleFavorite)
            )
        } else if (regionTag != null) {
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = regionTag,
                color = NovaTextSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ChannelBadge(name: String, logoUrl: String) {
    val bgColor = remember(name) {
        BadgeColors[abs(name.hashCode()) % BadgeColors.size]
    }
    val initials = remember(name) {
        val parts = name.trim().split(" ").filter { it.isNotBlank() }
        when {
            parts.size >= 2 -> "${parts[0].first()}${parts[1].first()}".uppercase(Locale.US)
            name.length >= 2 -> name.take(2).uppercase(Locale.US)
            else -> name.take(1).uppercase(Locale.US)
        }
    }

    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor),
        contentAlignment = Alignment.Center
    ) {
        if (logoUrl.isNotBlank()) {
            AsyncImage(
                model = logoUrl,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = initials,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1
            )
        }
    }
}
