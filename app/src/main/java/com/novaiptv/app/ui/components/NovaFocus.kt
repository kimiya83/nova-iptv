package com.novaiptv.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.novaiptv.app.ui.theme.NovaBorderSubtle
import com.novaiptv.app.ui.theme.NovaCyan
import com.novaiptv.app.ui.theme.NovaGlowCyan
import com.novaiptv.app.ui.theme.NovaSurface
import com.novaiptv.app.ui.theme.NovaSurfaceFocused
import kotlin.math.max

private const val FOCUS_ANIM_DURATION_MS = 150
private const val FOCUS_SCALE = 1.08f

@Composable
fun Modifier.novaFocusSurface(
    interactionSource: MutableInteractionSource,
    shape: Shape,
    onClick: () -> Unit,
    enabled: Boolean = true,
    unfocusedContainerColor: Color = NovaSurface,
    focusedContainerColor: Color = NovaSurfaceFocused,
    focusedBorderWidth: Dp = 2.dp,
    unfocusedBorderWidth: Dp = 1.dp,
    focusScale: Float = FOCUS_SCALE
): Modifier {
    val isFocused by interactionSource.collectIsFocusedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isFocused) focusScale else 1f,
        animationSpec = tween(durationMillis = FOCUS_ANIM_DURATION_MS),
        label = "novaFocusScale"
    )
    val glowAlpha by animateFloatAsState(
        targetValue = if (isFocused) 1f else 0f,
        animationSpec = tween(durationMillis = FOCUS_ANIM_DURATION_MS),
        label = "novaFocusGlow"
    )
    val containerColor by animateColorAsState(
        targetValue = if (isFocused) focusedContainerColor else unfocusedContainerColor,
        animationSpec = tween(durationMillis = FOCUS_ANIM_DURATION_MS),
        label = "novaFocusContainer"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isFocused) NovaCyan else NovaBorderSubtle,
        animationSpec = tween(durationMillis = FOCUS_ANIM_DURATION_MS),
        label = "novaFocusBorder"
    )

    val borderWidth = if (isFocused) focusedBorderWidth else unfocusedBorderWidth

    return this
        .zIndex(if (isFocused) 1f else 0f)
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .drawBehind {
            if (glowAlpha > 0.01f) {
                val outline = shape.createOutline(size, layoutDirection, this)
                val baseCornerRadius = when (outline) {
                    is Outline.Rounded -> outline.roundRect.topLeftCornerRadius
                    else -> CornerRadius.Zero
                }
                val glowLayers = listOf(
                    4.dp.toPx() to 0.28f,
                    8.dp.toPx() to 0.16f,
                    14.dp.toPx() to 0.08f,
                    20.dp.toPx() to 0.04f
                )
                glowLayers.forEach { (spread, alpha) ->
                    val halfSpread = spread / 2f
                    drawRoundRect(
                        color = NovaGlowCyan.copy(alpha = alpha * glowAlpha),
                        topLeft = Offset(-halfSpread, -halfSpread),
                        size = Size(size.width + spread, size.height + spread),
                        cornerRadius = CornerRadius(
                            baseCornerRadius.x + halfSpread,
                            baseCornerRadius.y + halfSpread
                        ),
                        style = Stroke(width = spread)
                    )
                }
            }
        }
        .background(color = containerColor, shape = shape)
        .drawBehind {
            if (glowAlpha > 0.01f) {
                val outline = shape.createOutline(size, layoutDirection, this)
                val baseCornerRadius = when (outline) {
                    is Outline.Rounded -> outline.roundRect.topLeftCornerRadius
                    else -> CornerRadius.Zero
                }
                drawRoundRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            NovaGlowCyan.copy(alpha = 0.16f * glowAlpha),
                            Color.Transparent
                        ),
                        center = center,
                        radius = max(size.width, size.height) * 0.65f
                    ),
                    cornerRadius = baseCornerRadius
                )
            }
        }
        .border(width = borderWidth, color = borderColor, shape = shape)
        .clip(shape)
        .clickable(
            interactionSource = interactionSource,
            indication = ripple(color = NovaCyan.copy(alpha = 0.25f)),
            enabled = enabled,
            role = Role.Button,
            onClick = onClick
        )
}
