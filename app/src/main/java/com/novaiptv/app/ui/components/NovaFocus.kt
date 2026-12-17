package com.novaiptv.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawOutline
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.novaiptv.app.ui.theme.NovaCyan
import com.novaiptv.app.ui.theme.NovaCyanBright
import com.novaiptv.app.ui.theme.NovaSurfaceFocused

private const val FocusedScale = 1.08f
private const val AnimationMillis = 160

/**
 * TV focus style shared by every focusable Nova item:
 * cyan border + soft glow + scale-up (1.08). Supports D-pad focus and touch click.
 * Unfocused items are transparent by default (like the home screen design).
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

    val scale by animateFloatAsState(
        targetValue = if (isFocused) FocusedScale else 1f,
        animationSpec = tween(AnimationMillis),
        label = "novaFocusScale"
    )
    val glow by animateFloatAsState(
        targetValue = if (isFocused) 1f else 0f,
        animationSpec = tween(AnimationMillis),
        label = "novaFocusGlow"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isFocused) NovaCyanBright else unfocusedBorderColor,
        animationSpec = tween(AnimationMillis),
        label = "novaFocusBorder"
    )
    val containerColor by animateColorAsState(
        targetValue = if (isFocused) focusedContainerColor else unfocusedContainerColor,
        animationSpec = tween(AnimationMillis),
        label = "novaFocusContainer"
    )

    this
        .alpha(if (enabled) 1f else 0.4f)
        .zIndex(if (isFocused) 1f else 0f)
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
            width = if (isFocused) 2.dp else 1.dp,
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
