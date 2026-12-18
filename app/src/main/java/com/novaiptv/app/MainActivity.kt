package com.novaiptv.app.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novaiptv.app.R
import com.novaiptv.app.localization.LocaleFormatter
import com.novaiptv.app.ui.components.NovaIconButton
import com.novaiptv.app.ui.components.NovaPillButton
import com.novaiptv.app.ui.components.NovaTile
import com.novaiptv.app.ui.theme.NovaBackground
import com.novaiptv.app.ui.theme.NovaBackgroundElevated
import com.novaiptv.app.ui.theme.NovaSuccess
import com.novaiptv.app.ui.theme.NovaTextPrimary
import com.novaiptv.app.ui.theme.NovaTextSecondary
import kotlinx.coroutines.delay
import java.util.Calendar
import java.util.Locale

// Temporary demo data until real account/playlist data is connected.
private const val DemoExpiryMillis = 1799366400000L // 08 Jan 2027
private const val DemoIp = "185.20.14.88"
private const val DemoMaskedIp = "185.20.xx.xx"
private const val DayMillis = 86_400_000L

@Composable
fun HomeScreen(
    onAddPlaylistClick: () -> Unit = {},
    onLiveClick: () -> Unit = {},
    onSettingsClick: () -> Unit = {},
    onPowerClick: () -> Unit,
    modifier: Modifier = Modifier,
    previewFirstTileFocused: Boolean = false
) {
    val context = LocalContext.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(15_000)
        }
    }

    val addPlaylistFocus = remember { FocusRequester() }
    val tileLiveFocus = remember { FocusRequester() }
    val tileSportsFocus = remember { FocusRequester() }
    val tileMoviesFocus = remember { FocusRequester() }
    val tileGuideFocus = remember { FocusRequester() }

    val navSearchFocus = remember { FocusRequester() }
    val navArchiveFocus = remember { FocusRequester() }
    val navListFocus = remember { FocusRequester() }
    val navHistoryFocus = remember { FocusRequester() }
    val navSettingsFocus = remember { FocusRequester() }
    val navPowerFocus = remember { FocusRequester() }
    val navFocuses = remember {
        listOf(
            navSearchFocus,
            navArchiveFocus,
            navListFocus,
            navHistoryFocus,
            navSettingsFocus,
            navPowerFocus
        )
    }

    LaunchedEffect(Unit) {
        runCatching { tileLiveFocus.requestFocus() }
    }

    val bgResId = remember(context) {
        context.resources.getIdentifier("home_bg", "drawable", context.packageName)
    }

    val calendar = Calendar.getInstance().apply { timeInMillis = now }
    val clockText = String.format(
        Locale.US,
        "%02d:%02d",
        calendar.get(Calendar.HOUR_OF_DAY),
        calendar.get(Calendar.MINUTE)
    )
    val dateText = LocaleFormatter.formatFullDate(context, now)
    val expiryText = LocaleFormatter.formatDate(context, DemoExpiryMillis)
    val daysLeft = ((DemoExpiryMillis - now) / DayMillis).toInt()

    val textShadow = Shadow(
        color = Color.Black.copy(alpha = 0.80f),
        offset = Offset(0f, 2f),
        blurRadius = 6f
    )

    BoxWithConstraints(
        modifier = modifier.fillMaxSize()
    ) {
        val scale = minOf(maxWidth / 960.dp, maxHeight / 540.dp).coerceAtLeast(0.4f)
        val colCenterSpacing = maxWidth * 0.235f
        val rowCenterSpacing = maxOf(maxHeight * 0.235f, 150.dp * scale)

        // Background layer
        if (bgResId != 0) {
            Image(
                painter = painterResource(id = bgResId),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.25f))
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                NovaBackground,
                                NovaBackgroundElevated,
                                NovaBackground
                            )
                        )
                    )
            )
        }

        // Top dark scrim
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.36f)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.72f),
                            Color.Black.copy(alpha = 0.28f),
                            Color.Transparent
                        )
                    )
                )
        )

        // Bottom dark scrim
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.36f)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.30f),
                            Color.Black.copy(alpha = 0.78f)
                        )
                    )
                )
        )

        // Foreground UI layer
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 36.dp * scale, vertical = 22.dp * scale)
        ) {
            // Top start: Add Playlist pill
            NovaPillButton(
                icon = Icons.Outlined.Add,
                text = stringResource(R.string.action_add_playlist),
                onClick = onAddPlaylistClick,
                iconSize = 22.dp * scale,
                textFontSize = (16f * scale).sp,
                horizontalPadding = 18.dp * scale,
                verticalPadding = 10.dp * scale,
                borderWidth = 2.5.dp * scale,
                glowSpread = 14.dp * scale,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .focusRequester(addPlaylistFocus)
                    .focusProperties {
                        up = addPlaylistFocus
                        down = tileLiveFocus
                        left = addPlaylistFocus
                        right = addPlaylistFocus
                    }
            )

            // Top end: clock, date, connection status, IP
            Column(
                modifier = Modifier.align(Alignment.TopEnd),
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = clockText,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = (56f * scale).sp,
                        lineHeight = (60f * scale).sp,
                        fontWeight = FontWeight.Bold,
                        textDirection = TextDirection.Ltr,
                        shadow = textShadow
                    ),
                    color = NovaTextPrimary
                )
                Text(
                    text = dateText,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = (17f * scale).sp,
                        lineHeight = (22f * scale).sp,
                        shadow = textShadow
                    ),
                    color = NovaTextPrimary
                )
                Spacer(modifier = Modifier.size(6.dp * scale))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp * scale)
                            .clip(CircleShape)
                            .background(NovaSuccess)
                    )
                    Spacer(modifier = Modifier.width(6.dp * scale))
                    Text(
                        text = stringResource(R.string.status_connected),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = (15f * scale).sp,
                            lineHeight = (20f * scale).sp,
                            shadow = textShadow
                        ),
                        color = NovaSuccess
                    )
                }
                Text(
                    text = stringResource(R.string.home_ip, DemoIp),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = (15f * scale).sp,
                        lineHeight = (20f * scale).sp,
                        textDirection = TextDirection.Ltr,
                        shadow = textShadow
                    ),
                    color = NovaTextSecondary
                )
            }

            // Center: 2x2 main tiles
            val tileIconSize = 72.dp * scale
            val tileBoxWidth = 136.dp * scale
            val tileBoxHeight = 108.dp * scale
            val tileCorner = 20.dp * scale
            val tileSpacing = 10.dp * scale
            val tileLabelSize = (20f * scale).sp
            val tileBorder = 3.dp * scale
            val tileGlow = 18.dp * scale

            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .width(colCenterSpacing)
                            .height(rowCenterSpacing),
                        contentAlignment = Alignment.Center
                    ) {
                        NovaTile(
                            icon = Icons.Outlined.LiveTv,
                            label = stringResource(R.string.tile_live_stream),
                            onClick = onLiveClick,
                            iconSize = tileIconSize,
                            boxWidth = tileBoxWidth,
                            boxHeight = tileBoxHeight,
                            cornerRadius = tileCorner,
                            iconLabelSpacing = tileSpacing,
                            labelFontSize = tileLabelSize,
                            borderWidth = tileBorder,
                            glowSpread = tileGlow,
                            previewFocused = previewFirstTileFocused,
                            modifier = Modifier
                                .focusRequester(tileLiveFocus)
                                .focusProperties {
                                    up = addPlaylistFocus
                                    down = tileMoviesFocus
                                    left = if (isRtl) tileSportsFocus else tileLiveFocus
                                    right = if (isRtl) tileLiveFocus else tileSportsFocus
                                }
                        )
                    }
                    Box(
                        modifier = Modifier
                            .width(colCenterSpacing)
                            .height(rowCenterSpacing),
                        contentAlignment = Alignment.Center
                    ) {
                        NovaTile(
                            icon = Icons.Outlined.EmojiEvents,
                            label = stringResource(R.string.tile_sports),
                            onClick = { },
                            iconSize = tileIconSize,
                            boxWidth = tileBoxWidth,
                            boxHeight = tileBoxHeight,
                            cornerRadius = tileCorner,
                            iconLabelSpacing = tileSpacing,
                            labelFontSize = tileLabelSize,
                            borderWidth = tileBorder,
                            glowSpread = tileGlow,
                            modifier = Modifier
                                .focusRequester(tileSportsFocus)
                                .focusProperties {
                                    up = addPlaylistFocus
                                    down = tileGuideFocus
                                    left = if (isRtl) tileSportsFocus else tileLiveFocus
                                    right = if (isRtl) tileLiveFocus else tileSportsFocus
                                }
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .width(colCenterSpacing)
                            .height(rowCenterSpacing),
                        contentAlignment = Alignment.Center
                    ) {
                        NovaTile(
                            icon = Icons.Outlined.Movie,
                            label = stringResource(R.string.tile_movies_series),
                            onClick = { },
                            iconSize = tileIconSize,
                            boxWidth = tileBoxWidth,
                            boxHeight = tileBoxHeight,
                            cornerRadius = tileCorner,
                            iconLabelSpacing = tileSpacing,
                            labelFontSize = tileLabelSize,
                            borderWidth = tileBorder,
                            glowSpread = tileGlow,
                            modifier = Modifier
                                .focusRequester(tileMoviesFocus)
                                .focusProperties {
                                    up = tileLiveFocus
                                    down = navArchiveFocus
                                    left = if (isRtl) tileGuideFocus else tileMoviesFocus
                                    right = if (isRtl) tileMoviesFocus else tileGuideFocus
                                }
                        )
                    }
                    Box(
                        modifier = Modifier
                            .width(colCenterSpacing)
                            .height(rowCenterSpacing),
                        contentAlignment = Alignment.Center
                    ) {
                        NovaTile(
                            icon = Icons.AutoMirrored.Outlined.FormatListBulleted,
                            label = stringResource(R.string.tile_tv_guide),
                            onClick = { },
                            iconSize = tileIconSize,
                            boxWidth = tileBoxWidth,
                            boxHeight = tileBoxHeight,
                            cornerRadius = tileCorner,
                            iconLabelSpacing = tileSpacing,
                            labelFontSize = tileLabelSize,
                            borderWidth = tileBorder,
                            glowSpread = tileGlow,
                            modifier = Modifier
                                .focusRequester(tileGuideFocus)
                                .focusProperties {
                                    up = tileSportsFocus
                                    down = navSettingsFocus
                                    left = if (isRtl) tileGuideFocus else tileMoviesFocus
                                    right = if (isRtl) tileMoviesFocus else tileGuideFocus
                                }
                        )
                    }
                }
            }

            // Bottom start: subscription info
            Column(modifier = Modifier.align(Alignment.BottomStart)) {
                Text(
                    text = stringResource(R.string.home_expiration, expiryText),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = (15f * scale).sp,
                        lineHeight = (20f * scale).sp,
                        fontWeight = FontWeight.SemiBold,
                        shadow = textShadow
                    ),
                    color = NovaTextPrimary
                )
                Text(
                    text = LocaleFormatter.formatDaysLeft(context, daysLeft),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = (14f * scale).sp,
                        lineHeight = (19f * scale).sp,
                        shadow = textShadow
                    ),
                    color = NovaTextSecondary
                )
                Text(
                    text = stringResource(R.string.home_ip, DemoMaskedIp),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = (14f * scale).sp,
                        lineHeight = (19f * scale).sp,
                        textDirection = TextDirection.Ltr,
                        shadow = textShadow
                    ),
                    color = NovaTextSecondary
                )
            }

            // Bottom center: navigation bar
            val navItems = listOf(
                Triple(Icons.Outlined.Search, R.string.nav_search) { },
                Triple(Icons.Outlined.Tv, R.string.nav_live) { },
                Triple(Icons.AutoMirrored.Outlined.FormatListBulleted, R.string.nav_list) { },
                Triple(Icons.Outlined.History, R.string.nav_history) { },
                Triple(Icons.Outlined.Settings, R.string.nav_settings, onSettingsClick),
                Triple(Icons.Outlined.PowerSettingsNew, R.string.nav_power, onPowerClick)
            )

            Row(
                modifier = Modifier.align(Alignment.BottomCenter),
                horizontalArrangement = Arrangement.spacedBy(10.dp * scale),
                verticalAlignment = Alignment.CenterVertically
            ) {
                navItems.forEachIndexed { index, (icon, labelRes, action) ->
                    val currentFocus = navFocuses[index]
                    val startNeighbor = if (index > 0) navFocuses[index - 1] else currentFocus
                    val endNeighbor = if (index < navFocuses.lastIndex) navFocuses[index + 1] else currentFocus
                    val nearestTile = if (index < 3) tileMoviesFocus else tileGuideFocus

                    NovaIconButton(
                        icon = icon,
                        label = stringResource(labelRes),
                        onClick = action,
                        iconSize = 40.dp * scale,
                        boxWidth = 66.dp * scale,
                        boxHeight = 54.dp * scale,
                        cornerRadius = 14.dp * scale,
                        iconLabelSpacing = 6.dp * scale,
                        labelFontSize = (18f * scale).sp,
                        borderWidth = 2.5.dp * scale,
                        glowSpread = 12.dp * scale,
                        modifier = Modifier
                            .focusRequester(currentFocus)
                            .focusProperties {
                                up = nearestTile
                                down = currentFocus
                                left = if (isRtl) endNeighbor else startNeighbor
                                right = if (isRtl) startNeighbor else endNeighbor
                            }
                    )
                }
            }
        }
    }
}

@Preview(
    name = "Home English",
    widthDp = 960,
    heightDp = 540,
    locale = "en",
    showBackground = true
)
@Composable
private fun HomeScreenEnPreview() {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        HomeScreen(
            onSettingsClick = {},
            onPowerClick = {},
            previewFirstTileFocused = true
        )
    }
}

@Preview(
    name = "Home Persian",
    widthDp = 960,
    heightDp = 540,
    locale = "fa",
    showBackground = true
)
@Composable
private fun HomeScreenFaPreview() {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        HomeScreen(
            onSettingsClick = {},
            onPowerClick = {},
            previewFirstTileFocused = true
        )
    }
}
