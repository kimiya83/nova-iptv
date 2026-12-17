package com.novaiptv.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val NovaDarkColorScheme = darkColorScheme(
    primary = NovaCyan,
    onPrimary = NovaBackground,
    primaryContainer = NovaSurfaceFocused,
    onPrimaryContainer = NovaTextPrimary,
    secondary = NovaCyanDim,
    onSecondary = NovaBackground,
    background = NovaBackground,
    onBackground = NovaTextPrimary,
    surface = NovaSurface,
    onSurface = NovaTextPrimary,
    surfaceVariant = NovaBackgroundElevated,
    onSurfaceVariant = NovaTextSecondary,
    outline = NovaBorderSubtle,
    error = NovaError,
    onError = NovaBackground
)

@Composable
fun NovaIptvTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = NovaDarkColorScheme,
        typography = NovaTypography,
        content = content
    )
}
