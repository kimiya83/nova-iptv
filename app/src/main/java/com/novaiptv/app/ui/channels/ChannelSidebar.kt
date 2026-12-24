package com.novaiptv.app.ui.channels

import com.novaiptv.app.ui.theme.nova
import androidx.compose.material3.Button
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

@Composable
internal fun FloatingSidebar(
    isRtl: Boolean,
    liveFocus: FocusRequester,
    contentTarget: FocusRequester,
    onSideBack: (() -> Unit)?,
    onSearchClick: () -> Unit,
    onLiveClick: () -> Unit,
    onGuideClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onPowerClick: () -> Unit
) {
    val shape = RoundedCornerShape(26.dp)
    val items = listOf(
        Triple(Icons.Outlined.Search, false, onSearchClick),
        Triple(Icons.Outlined.Tv, true, onLiveClick),
        Triple(Icons.AutoMirrored.Outlined.FormatListBulleted, false, onGuideClick),
        Triple(Icons.Outlined.Settings, false, onSettingsClick),
        Triple(Icons.Outlined.PowerSettingsNew, false, onPowerClick)
    )

    Column(
        modifier = Modifier
            .width(66.dp)
            .fillMaxHeight()
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(nova(0xD9081B33), nova(0xD9040E1D))
                )
            )
            .border(1.2.dp, GlassBorder, shape)
            .padding(vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly
    ) {
        items.forEachIndexed { idx, (icon, isActive, onClick) ->
            SidebarIconItem(
                icon = icon,
                isActive = isActive,
                onClick = onClick,
                modifier = (if (idx == 1) Modifier.focusRequester(liveFocus) else Modifier)
                    .onPreviewKeyEvent { event ->
                        val towardContent = if (isRtl) Key.DirectionLeft else Key.DirectionRight
                        // If the target row is not composed (scrolled off, loading, empty list),
                        // requestFocus() throws; return false so default focus search handles the key.
                        val backSide = if (isRtl) Key.DirectionRight else Key.DirectionLeft
                        if (onSideBack != null && event.type == KeyEventType.KeyDown && event.key == backSide) {
                            onSideBack()
                            return@onPreviewKeyEvent true
                        }
                        event.type == KeyEventType.KeyDown && event.key == towardContent &&
                            runCatching { contentTarget.requestFocus() }.isSuccess
                    }
            )
        }
    }
}

@Composable
private fun SidebarIconItem(
    icon: ImageVector,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (isFocused) 1.15f else 1f, label = "sb_scale")

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        if (isActive || isFocused) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(4.dp)
                    .height(28.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(NeonCyan)
            )
        }
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isFocused || isActive) NeonCyan else NeonCyanSoft.copy(alpha = 0.78f),
            modifier = Modifier
                .size(28.dp)
                .scale(scale)
        )
    }
}
