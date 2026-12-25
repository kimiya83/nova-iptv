package com.novaiptv.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit

@Composable
fun FocusableCard(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    focusRequester: FocusRequester,
    upFocus: FocusRequester,
    downFocus: FocusRequester,
    leftFocus: FocusRequester,
    rightFocus: FocusRequester,
    iconSize: Dp,
    boxWidth: Dp,
    boxHeight: Dp,
    cornerRadius: Dp,
    iconLabelSpacing: Dp,
    labelFontSize: TextUnit,
    borderWidth: Dp,
    glowSpread: Dp,
    previewFocused: Boolean = false
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val tileScale by animateFloatAsState(
        targetValue = if (isFocused || previewFocused) 1.05f else 1f,
        animationSpec = tween(180),
        label = "focusableCardScale"
    )

    NovaTile(
        icon = icon,
        label = label,
        onClick = onClick,
        interactionSource = interactionSource,
        iconSize = iconSize,
        boxWidth = boxWidth,
        boxHeight = boxHeight,
        cornerRadius = cornerRadius,
        iconLabelSpacing = iconLabelSpacing,
        labelFontSize = labelFontSize,
        borderWidth = borderWidth,
        glowSpread = glowSpread,
        previewFocused = previewFocused,
        modifier = Modifier
            .graphicsLayer {
                scaleX = tileScale
                scaleY = tileScale
            }
            .focusRequester(focusRequester)
            .focusProperties {
                up = upFocus
                down = downFocus
                left = leftFocus
                right = rightFocus
            }
    )
}
