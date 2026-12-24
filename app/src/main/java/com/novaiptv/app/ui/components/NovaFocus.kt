package com.novaiptv.app.ui.components

import com.novaiptv.app.ui.theme.nova
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.novaiptv.app.ui.theme.NovaCyan
import com.novaiptv.app.ui.theme.NovaCyanBright
import com.novaiptv.app.ui.theme.NovaSurfaceFocused

internal val NovaNeonCyan get() = nova(0xFF00D2EC)
internal const val FocusAnimationMillis = 150
private const val FocusedScale = 1.08f

/**
 * Draws the neon focus box (4-layer API 24+ compatible glow, translucent dark fill,
 * and crisp neon cyan border) without affecting layout measurements.
 */
internal fun DrawScope.drawNovaNeonBox(
    cornerRadiusPx: Float,
    borderWidthPx: Float,
    glowSpreadPx: Float,
    fillAlpha: Float,
    borderAlpha: Float,
    glowAlpha: Float,
    neonColor: Color = NovaNeonCyan
) {
    val cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx)
    if (glowAlpha > 0.005f) {
        val steps = 4
        val stepAlphas = floatArrayOf(0.20f, 0.13f, 0.07f, 0.03f)
        for (i in 0 until steps) {
            val fraction = (i + 1).toFloat() / steps.toFloat()
            val strokeWidth = (glowSpreadPx * 1.6f) * fraction
            drawRoundRect(
                color = neonColor.copy(alpha = stepAlphas[i] * glowAlpha),
                cornerRadius = cornerRadius,
                style = Stroke(width = strokeWidth)
            )
        }
    }
    if (fillAlpha > 0.005f) {
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.35f * fillAlpha),
            cornerRadius = cornerRadius
        )
    }
    if (borderAlpha > 0.005f) {
        drawRoundRect(
            color = neonColor.copy(alpha = borderAlpha),
            cornerRadius = cornerRadius,
            style = Stroke(width = borderWidthPx)
        )
    }
}

/**
 * TV focus style shared by secondary focusable Nova items:
 * cyan border + soft glow + scale-up (1.08). Supports D-pad focus and touch press/click.
 */
fun Modifier.novaFocusSurface(
    interactionSource: MutableInteractionSource,
    shape: Shape,
    enabled: Boolean = true,
    unfocusedContainerColor: Color = Color.Transparent,
    unfocusedBorderColor: Color = Color.Transparent,
    focusedContainerColor: Color = NovaSurfaceFocused,
    onClick: () -> Unit
): Modifier = composed {
    val isFocused by interactionSource.collectIsFocusedAsState()
    val isPressed by interactionSource.collectIsPressedAsState()
    val isHighlighted = isFocused || isPressed

    val scale by animateFloatAsState(
        targetValue = if (isHighlighted) FocusedScale else 1f,
        animationSpec = tween(FocusAnimationMillis),
        label = "novaFocusScale"
    )
    val glow by animateFloatAsState(
        targetValue = if (isHighlighted) 1f else 0f,
        animationSpec = tween(FocusAnimationMillis),
        label = "novaFocusGlow"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isHighlighted) NovaCyanBright else unfocusedBorderColor,
        animationSpec = tween(FocusAnimationMillis),
        label = "novaFocusBorder"
    )
    val containerColor by animateColorAsState(
        targetValue = if (isHighlighted) focusedContainerColor else unfocusedContainerColor,
        animationSpec = tween(FocusAnimationMillis),
        label = "novaFocusContainer"
    )

    this
        .alpha(if (enabled) 1f else 0.4f)
        .zIndex(if (isHighlighted) 1f else 0f)
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .drawBehind {
            if (glow > 0.01f) {
                val outline = shape.createOutline(size, layoutDirection, this)
                for (layer in 4 downTo 1) {
                    drawOutline(
                        outline = outline,
                        color = NovaCyan.copy(alpha = 0.10f * glow),
                        style = Stroke(width = (layer * 6).dp.toPx())
                    )
                }
            }
        }
        .clip(shape)
        .background(containerColor)
        .border(
            width = if (isHighlighted) 2.dp else 1.dp,
            color = borderColor,
            shape = shape
        )
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            role = Role.Button,
            onClick = onClick
        )
}
