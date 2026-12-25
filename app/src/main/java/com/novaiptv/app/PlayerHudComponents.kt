package com.novaiptv.app.ui.player

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.novaiptv.app.ui.theme.nova
import java.util.Locale

@Composable
internal fun ChannelHudLogo(title: String, logoUrl: String) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(shape)
            .background(nova(0x9912243A))
            .border(1.dp, HudPillBorder, shape),
        contentAlignment = Alignment.Center
    ) {
        if (logoUrl.isNotBlank()) {
            AsyncImage(
                model = logoUrl,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp)
            )
        } else {
            val initials = title.trim().split(" ").filter { it.isNotBlank() }.let { parts ->
                when {
                    parts.size >= 2 -> "${parts[0].first()}${parts[1].first()}".uppercase(Locale.US)
                    title.length >= 2 -> title.take(2).uppercase(Locale.US)
                    else -> title.take(1).uppercase(Locale.US)
                }
            }
            Text(
                text = initials,
                color = HudNeonCyan,
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

@Composable
internal fun HudSeparator() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(24.dp)
            .background(HudPillBorder)
    )
}

@Composable
internal fun HudActionItem(
    icon: ImageVector,
    label: String,
    iconTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (isFocused) 1.07f else 1f, label = "hud_btn_scale")
    val borderColor by animateColorAsState(
        if (isFocused) HudNeonCyan else Color.Transparent,
        label = "hud_btn_border"
    )
    val shape = RoundedCornerShape(50)

    Row(
        modifier = modifier
            .scale(scale)
            .drawBehind {
                if (isFocused) {
                    val cr = CornerRadius(size.height / 2f, size.height / 2f)
                    val alphas = floatArrayOf(0.24f, 0.14f, 0.07f)
                    alphas.forEachIndexed { idx, a ->
                        drawRoundRect(
                            color = HudNeonCyan.copy(alpha = a),
                            cornerRadius = cr,
                            style = Stroke(width = ((idx + 1) * 5).dp.toPx())
                        )
                    }
                }
            }
            .clip(shape)
            .background(if (isFocused) nova(0x66062D3E) else Color.Transparent, shape)
            .border(if (isFocused) 2.dp else 0.dp, borderColor, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label.ifBlank { null },
            tint = if (isFocused) HudNeonCyan else iconTint,
            modifier = Modifier.size(22.dp)
        )
        if (label.isNotEmpty()) {
            Text(
                text = label,
                color = if (isFocused) Color.White else nova(0xFFE6EEF8),
                fontSize = 14.sp,
                fontWeight = if (isFocused) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@Composable
internal fun HudDvrItem(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (isFocused) 1.07f else 1f, label = "dvr_scale")
    val shape = RoundedCornerShape(50)

    Row(
        modifier = modifier
            .scale(scale)
            .clip(shape)
            .background(if (isFocused) nova(0x55E53935) else Color.Transparent, shape)
            .border(if (isFocused) 2.dp else 0.dp, if (isFocused) HudNeonCyan else Color.Transparent, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .border(1.5.dp, HudDvrRed, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(HudDvrRed)
            )
        }
        Text(
            text = label,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}
