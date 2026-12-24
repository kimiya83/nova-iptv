package com.novaiptv.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

private val NovaColorScheme get() = darkColorScheme(
    primary = NovaCyan,
    onPrimary = NovaBackground,
    primaryContainer = NovaCyanDim,
    onPrimaryContainer = NovaTextPrimary,
    secondary = NovaCyanBright,
    onSecondary = NovaBackground,
    background = NovaBackground,
    onBackground = NovaTextPrimary,
    surface = NovaSurface,
    onSurface = NovaTextPrimary,
    surfaceVariant = NovaSurfacePill,
    onSurfaceVariant = NovaTextSecondary,
    outline = NovaBorder,
    outlineVariant = NovaBorderSubtle,
    error = NovaError
)

@Composable
fun NovaIptvTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = NovaColorScheme,
        typography = NovaTypography,
        content = {
            val density = LocalDensity.current
            val scale = if (NovaPalette.largeText) 1.12f else 1f
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, density.fontScale * scale),
                content = content
            )
        }
    )
}
