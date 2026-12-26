package com.novaiptv.app.ui.sports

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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex

/**
 * هویت بصری اختصاصی بخش Sports — سبک Dark Premium Sports.
 * رنگ‌ها عمداً در این فایل محدود شده‌اند تا ظاهر سایر بخش‌های Nova IPTV تغییر نکند.
 */
internal object SportsPalette {
    val BgMatte = Color(0xFF040810)
    val BgNavy = Color(0xFF07111F)
    val BgSidebar = Color(0xFF060E1A)
    val Surface = Color(0xFF0C1829)
    val SurfaceElevated = Color(0xFF102036)
    val SurfaceFocused = Color(0xFF0F2A42)
    val Turquoise = Color(0xFF16D4E6)
    val TurquoiseSoft = Color(0xFF6FE8F4)
    val OceanBlue = Color(0xFF0E537D)
    val BorderSubtle = Color(0x1EFFFFFF)
    val BorderSelected = Color(0x6616D4E6)
    val LiveGreen = Color(0xFF22C55E)
    val LiveGreenBg = Color(0x2822C55E)
    val LiveGreenBorder = Color(0x6622C55E)
    val TextPrimary = Color(0xFFF4F8FC)
    val TextSecondary = Color(0xFFA2B6CA)
    val TextMuted = Color(0xFF6E869E)
    val Error = Color(0xFFFF6B6B)
    val FavoriteGold = Color(0xFFF2C94C)

    val ScreenGradient = Brush.verticalGradient(
        colors = listOf(BgNavy, BgMatte, BgMatte)
    )
    val HeroScrimStart = Color(0xE8040810)
    val HeroScrimMid = Color(0xAA07111F)
    val HeroScrimEnd = Color(0x3807111F)
    val CardBottomScrim = Brush.verticalGradient(
        colors = listOf(Color.Transparent, Color(0x55040810), Color(0xEE040810))
    )
}

/**
 * استایل فوکوس سبک و تلویزیونی مخصوص بخش Sports:
 * حاشیهٔ ظریف فیروزه‌ای و بزرگ‌نمایی ملایم بدون قاب ضخیم یا افکت سنگین GPU.
 */
internal fun Modifier.sportsFocusCard(
    interactionSource: MutableInteractionSource,
    shape: Shape,
    enabled: Boolean = true,
    selected: Boolean = false,
    unfocusedContainer: Color = SportsPalette.Surface,
    focusedContainer: Color = SportsPalette.SurfaceFocused,
    unfocusedBorder: Color = SportsPalette.BorderSubtle,
    focusedBorderWidth: Dp = 2.dp,
    scaleOnFocus: Float = 1.035f,
    onClick: () -> Unit
): Modifier = composed {
    val isFocused by interactionSource.collectIsFocusedAsState()
    val isPressed by interactionSource.collectIsPressedAsState()
    val active = isFocused || isPressed

    val scale by animateFloatAsState(
        targetValue = if (active) scaleOnFocus else 1f,
        animationSpec = tween(durationMillis = 130),
        label = "sportsScale"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            active -> SportsPalette.Turquoise
            selected -> SportsPalette.BorderSelected
            else -> unfocusedBorder
        },
        animationSpec = tween(durationMillis = 130),
        label = "sportsBorder"
    )
    val containerColor by animateColorAsState(
        targetValue = if (active) focusedContainer else unfocusedContainer,
        animationSpec = tween(durationMillis = 130),
        label = "sportsContainer"
    )

    this
        .alpha(if (enabled) 1f else 0.42f)
        .zIndex(if (active) 2f else 0f)
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clip(shape)
        .background(containerColor)
        .border(
            width = if (active) focusedBorderWidth else 1.dp,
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
