package com.novaiptv.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex

@Composable
fun NovaTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    iconSize: Dp = 72.dp,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    boxWidth: Dp = 136.dp,
    boxHeight: Dp = 108.dp,
    cornerRadius: Dp = 20.dp,
    iconLabelSpacing: Dp = 10.dp,
    labelFontSize: TextUnit = 20.sp,
    borderWidth: Dp = 3.dp,
    glowSpread: Dp = 18.dp,
    previewFocused: Boolean = false
) {
    val isFocused by interactionSource.collectIsFocusedAsState()
    val isPressed by interactionSource.collectIsPressedAsState()
    val isHighlighted = isFocused || isPressed || previewFocused

    val borderAlpha by animateFloatAsState(
        targetValue = if (isHighlighted) 1f else 0f,
        animationSpec = tween(FocusAnimationMillis),
        label = "tileBorderAlpha"
    )
    val glowAlpha by animateFloatAsState(
        targetValue = if (isHighlighted) 1f else 0f,
        animationSpec = tween(FocusAnimationMillis),
        label = "tileGlowAlpha"
    )
    val fillAlpha by animateFloatAsState(
        targetValue = if (isHighlighted) 1f else 0f,
        animationSpec = tween(FocusAnimationMillis),
        label = "tileFillAlpha"
    )
    val iconScale by animateFloatAsState(
        targetValue = if (isHighlighted) 1.1f else 1f,
        animationSpec = tween(FocusAnimationMillis),
        label = "tileIconScale"
    )

    Column(
        modifier = modifier
            .widthIn(min = boxWidth)
            .alpha(if (enabled) 1f else 0.4f)
            .zIndex(if (isHighlighted) 1f else 0f)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top
    ) {
        Box(
            modifier = Modifier
                .size(width = boxWidth, height = boxHeight)
                .drawBehind {
                    drawNovaNeonBox(
                        cornerRadiusPx = cornerRadius.toPx(),
                        borderWidthPx = borderWidth.toPx(),
                        glowSpreadPx = glowSpread.toPx(),
                        fillAlpha = fillAlpha,
                        borderAlpha = borderAlpha,
                        glowAlpha = glowAlpha,
                        neonColor = NovaNeonCyan
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = NovaNeonCyan,
                modifier = Modifier
                    .size(iconSize)
                    .graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                    }
            )
        }
        Spacer(modifier = Modifier.height(iconLabelSpacing))
        Text(
            text = label,
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = labelFontSize,
                lineHeight = labelFontSize * 1.2f,
                fontWeight = FontWeight.Bold,
                shadow = Shadow(
                    color = Color.Black.copy(alpha = 0.75f),
                    offset = Offset(0f, 2f),
                    blurRadius = 6f
                )
            ),
            color = Color.White,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
