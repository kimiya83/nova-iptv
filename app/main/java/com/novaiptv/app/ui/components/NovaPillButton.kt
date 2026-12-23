package com.novaiptv.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex

@Composable
fun NovaPillButton(
    icon: ImageVector,
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    iconSize: Dp = 22.dp,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    textFontSize: TextUnit = 16.sp,
    horizontalPadding: Dp = 18.dp,
    verticalPadding: Dp = 10.dp,
    borderWidth: Dp = 2.5.dp,
    glowSpread: Dp = 14.dp,
    previewFocused: Boolean = false
) {
    val isFocused by interactionSource.collectIsFocusedAsState()
    val isPressed by interactionSource.collectIsPressedAsState()
    val isHighlighted = isFocused || isPressed || previewFocused

    val borderAlpha by animateFloatAsState(
        targetValue = if (isHighlighted) 1f else 0f,
        animationSpec = tween(FocusAnimationMillis),
        label = "pillBorderAlpha"
    )
    val glowAlpha by animateFloatAsState(
        targetValue = if (isHighlighted) 1f else 0f,
        animationSpec = tween(FocusAnimationMillis),
        label = "pillGlowAlpha"
    )
    val iconScale by animateFloatAsState(
        targetValue = if (isHighlighted) 1.1f else 1f,
        animationSpec = tween(FocusAnimationMillis),
        label = "pillIconScale"
    )

    Row(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.4f)
            .zIndex(if (isHighlighted) 1f else 0f)
            .drawBehind {
                val radiusPx = size.height / 2f
                val cornerRadius = CornerRadius(radiusPx, radiusPx)
                if (glowAlpha > 0.005f) {
                    val steps = 4
                    val stepAlphas = floatArrayOf(0.20f, 0.13f, 0.07f, 0.03f)
                    val spreadPx = glowSpread.toPx()
                    for (i in 0 until steps) {
                        val fraction = (i + 1).toFloat() / steps.toFloat()
                        drawRoundRect(
                            color = NovaNeonCyan.copy(alpha = stepAlphas[i] * glowAlpha),
                            cornerRadius = cornerRadius,
                            style = Stroke(width = (spreadPx * 1.6f) * fraction)
                        )
                    }
                }
                drawRoundRect(
                    color = Color.Black.copy(alpha = 0.45f),
                    cornerRadius = cornerRadius
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.22f * (1f - borderAlpha)),
                    cornerRadius = cornerRadius,
                    style = Stroke(width = 1.dp.toPx())
                )
                if (borderAlpha > 0.005f) {
                    drawRoundRect(
                        color = NovaNeonCyan.copy(alpha = borderAlpha),
                        cornerRadius = cornerRadius,
                        style = Stroke(width = borderWidth.toPx())
                    )
                }
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = horizontalPadding, vertical = verticalPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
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
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = textFontSize,
                lineHeight = textFontSize * 1.2f,
                fontWeight = FontWeight.SemiBold,
                shadow = Shadow(
                    color = Color.Black.copy(alpha = 0.75f),
                    offset = Offset(0f, 2f),
                    blurRadius = 6f
                )
            ),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
