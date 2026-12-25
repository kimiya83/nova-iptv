package com.novaiptv.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.novaiptv.app.ui.theme.NovaBackgroundElevated
import com.novaiptv.app.ui.theme.NovaTextPrimary
import com.novaiptv.app.ui.theme.NovaTextSecondary
import com.novaiptv.app.ui.theme.nova

private val NeonCyanAccent get() = nova(0xFF00D2EC)

@Composable
fun TvActionButton(
    text: String,
    isPrimary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(50)

    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.04f else 1f,
        label = "tv_action_scale"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isFocused -> NeonCyanAccent
            isPrimary -> NeonCyanAccent.copy(alpha = 0.65f)
            else -> NovaTextSecondary.copy(alpha = 0.35f)
        },
        label = "tv_action_border"
    )
    val containerColor by animateColorAsState(
        targetValue = when {
            isPrimary && isFocused -> NeonCyanAccent.copy(alpha = 0.28f)
            isPrimary -> NeonCyanAccent.copy(alpha = 0.16f)
            isFocused -> NovaBackgroundElevated
            else -> NovaBackgroundElevated.copy(alpha = 0.55f)
        },
        label = "tv_action_container"
    )

    Box(
        modifier = modifier
            .scale(scale)
            .shadow(
                elevation = if (isFocused) 14.dp else 0.dp,
                shape = shape,
                ambientColor = NeonCyanAccent,
                spotColor = NeonCyanAccent
            )
            .clip(shape)
            .background(color = containerColor, shape = shape)
            .border(
                width = if (isFocused) 2.5.dp else 1.5.dp,
                color = borderColor,
                shape = shape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 28.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.SemiBold
            ),
            color = if (isPrimary && isFocused) NeonCyanAccent else NovaTextPrimary
        )
    }
}
