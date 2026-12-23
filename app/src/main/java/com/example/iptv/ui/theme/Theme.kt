package com.example.iptv.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object TvPalette {
    val Background = Color(0xFF0B0F17)
    val BackgroundAccent = Color(0xFF111827)
    val Surface = Color(0xFF141B29)
    val SurfaceFocused = Color(0xFF1A2538)
    val FocusAccent = Color(0xFF38BDF8)
    val FocusGlow = Color(0x3338BDF8)
    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFF94A3B8)
    val BorderIdle = Color(0xFF1E293B)
    val BorderFocus = Color(0xFF38BDF8)
    val Danger = Color(0xFFEF4444)
}

private val TvDarkColorScheme = darkColorScheme(
    primary = TvPalette.FocusAccent,
    onPrimary = Color(0xFF06131A),
    secondary = TvPalette.Surface,
    onSecondary = TvPalette.TextPrimary,
    background = TvPalette.Background,
    onBackground = TvPalette.TextPrimary,
    surface = TvPalette.Surface,
    onSurface = TvPalette.TextPrimary,
    surfaceVariant = TvPalette.SurfaceFocused,
    onSurfaceVariant = TvPalette.TextSecondary,
    outline = TvPalette.BorderIdle,
    error = TvPalette.Danger
)

private val TvTypography = Typography(
    headlineLarge = TextStyle(
        fontSize = 32.sp,
        fontWeight = FontWeight.Bold,
        color = TvPalette.TextPrimary,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontSize = 24.sp,
        fontWeight = FontWeight.SemiBold,
        color = TvPalette.TextPrimary
    ),
    titleMedium = TextStyle(
        fontSize = 18.sp,
        fontWeight = FontWeight.SemiBold,
        color = TvPalette.TextPrimary
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        fontWeight = FontWeight.Normal,
        color = TvPalette.TextSecondary
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        color = TvPalette.TextSecondary
    )
)

@Composable
fun IptvTvTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = TvDarkColorScheme,
        typography = TvTypography,
        content = content
    )
}
