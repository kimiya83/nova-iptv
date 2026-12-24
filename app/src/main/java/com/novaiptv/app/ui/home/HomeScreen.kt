package com.novaiptv.app.ui.home

import com.novaiptv.app.ui.theme.nova
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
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
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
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

// Temporary demo account/network values until account & playlist backend is connected.
private const val DemoExpiryMillis = 1799366400000L // 18 Dey 1405 / 08 Jan 2027
private const val DemoDaysLeft = 23
private const val DemoIp = "185.20.14.88"
private const val DemoMaskedIp = "185.20.xx.xx"
private val NovaDisconnectedColor get() = nova(0xFFFF5252)

@Composable
fun HomeScreen(
    onAddPlaylistClick: () -> Unit = {},
    onLiveClick: () -> Unit = {},
    onSettingsClick: () -> Unit = {},
    onPowerClick: () -> Unit,
    modifier: Modifier = Modifier,
    previewFirstTileFocused: Boolean = false,
    onSportClick: () -> Unit = {},
    onMoviesClick: () -> Unit = {},
    onGuideClick: () -> Unit = {},
    onSearchClick: () -> Unit = {},
    onArchiveClick: () -> Unit = {},
    onPlaylistsClick: () -> Unit = {},
    onHistoryClick: () -> Unit = {},
    lastChannelName: String? = null,
    onContinueClick: () -> Unit = {}
) {
    val context = LocalContext.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    // Update clock right on minute boundaries.
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            val current = System.currentTimeMillis()
            now = current
            val millisIntoMinute = current % 60_000L
            delay((60_000L - millisIntoMinute).coerceAtLeast(1_000L))
        }
    }

    val isConnected = rememberNetworkConnectedState(context)

    val addPlaylistFocus = remember { FocusRequester() }
    val continueFocus = remember { FocusRequester() }
    val hasContinue = !lastChannelName.isNullOrBlank()
    val topFocus = if (hasContinue) continueFocus else addPlaylistFocus
    val continueName = remember(lastChannelName) {
        val n = lastChannelName.orEmpty()
        if (n.length > 18) n.take(18) + "…" else n
    }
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

    val calendar = remember(now) {
        Calendar.getInstance().apply { timeInMillis = now }
    }
    val hour = calendar.get(Calendar.HOUR_OF_DAY)
    val minute = calendar.get(Calendar.MINUTE)
    val clockText = buildString {
        append(LocaleFormatter.formatNumber(context, hour / 10))
        append(LocaleFormatter.formatNumber(context, hour % 10))
        append(':')
        append(LocaleFormatter.formatNumber(context, minute / 10))
        append(LocaleFormatter.formatNumber(context, minute % 10))
    }
    val dateText = LocaleFormatter.formatFullDate(context, now)
    val expiryText = LocaleFormatter.formatDate(context, DemoExpiryMillis)
    val daysLeftText = LocaleFormatter.formatDaysLeft(context, DemoDaysLeft)

    val textShadow = Shadow(
        color = Color.Black.copy(alpha = 0.80f),
        offset = Offset(0f, 2f),
        blurRadius = 6f
    )

    BoxWithConstraints(
        modifier = modifier.fillMaxSize()
    ) {
        val scale = minOf(maxWidth / 960.dp, maxHeight / 540.dp).coerceAtLeast(0.4f)
        val colCenterSpacing = maxWidth * 0.24f
        val rowCenterSpacing = maxOf(maxHeight * 0.24f, 150.dp * scale)

        // Background layer: home_bg (res/drawable-nodpi) if present, otherwise dark blue-black gradient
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
                    .background(Color.Black.copy(alpha = 0.35f))
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                nova(0xFF040811),
                                NovaBackgroundElevated,
                                NovaBackground
                            )
                        )
                    )
            )
        }

        // Top dark scrim for readability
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

        // Bottom dark scrim for readability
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
            // Top Start (Top Right in RTL, Top Left in LTR): Clock, Date, Connection Status, Device IP
            Column(
                modifier = Modifier.align(Alignment.TopStart),
                horizontalAlignment = Alignment.Start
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
                    val statusColor = if (isConnected) NovaSuccess else NovaDisconnectedColor
                    val statusLabel = stringResource(
                        if (isConnected) R.string.status_connected else R.string.status_disconnected
                    )
                    Box(
                        modifier = Modifier
                            .size(8.dp * scale)
                            .clip(CircleShape)
                            .background(statusColor)
                    )
                    Spacer(modifier = Modifier.width(6.dp * scale))
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = (15f * scale).sp,
                            lineHeight = (20f * scale).sp,
                            shadow = textShadow
                        ),
                        color = statusColor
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

            // Top End (Top Left in RTL, Top Right in LTR): Add Playlist + Continue last channel
            Column(
                modifier = Modifier.align(Alignment.TopEnd),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(8.dp * scale)
            ) {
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
                        .focusRequester(addPlaylistFocus)
                        .focusProperties {
                            up = addPlaylistFocus
                            down = if (hasContinue) {
                                continueFocus
                            } else if (isRtl) {
                                tileSportsFocus
                            } else {
                                tileLiveFocus
                            }
                            left = addPlaylistFocus
                            right = addPlaylistFocus
                        }
                )
                if (hasContinue) {
                    NovaPillButton(
                        icon = Icons.Outlined.PlayArrow,
                        text = stringResource(R.string.home_continue, continueName),
                        onClick = onContinueClick,
                        iconSize = 22.dp * scale,
                        textFontSize = (16f * scale).sp,
                        horizontalPadding = 18.dp * scale,
                        verticalPadding = 10.dp * scale,
                        borderWidth = 2.5.dp * scale,
                        glowSpread = 14.dp * scale,
                        modifier = Modifier
                            .focusRequester(continueFocus)
                            .focusProperties {
                                up = addPlaylistFocus
                                down = if (isRtl) tileSportsFocus else tileLiveFocus
                                left = continueFocus
                                right = continueFocus
                            }
                    )
                }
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
                        FocusableNovaTile(
                            icon = Icons.Outlined.LiveTv,
                            label = stringResource(R.string.tile_live_stream),
                            onClick = onLiveClick,
                            focusRequester = tileLiveFocus,
                            upFocus = topFocus,
                            downFocus = tileMoviesFocus,
                            leftFocus = if (isRtl) tileSportsFocus else tileLiveFocus,
                            rightFocus = if (isRtl) tileLiveFocus else tileSportsFocus,
                            iconSize = tileIconSize,
                            boxWidth = tileBoxWidth,
                            boxHeight = tileBoxHeight,
                            cornerRadius = tileCorner,
                            iconLabelSpacing = tileSpacing,
                            labelFontSize = tileLabelSize,
                            borderWidth = tileBorder,
                            glowSpread = tileGlow,
                            previewFocused = previewFirstTileFocused
                        )
                    }
                    Box(
                        modifier = Modifier
                            .width(colCenterSpacing)
                            .height(rowCenterSpacing),
                        contentAlignment = Alignment.Center
                    ) {
                        FocusableNovaTile(
                            icon = Icons.Outlined.EmojiEvents,
                            label = stringResource(R.string.tile_sports),
                            onClick = onSportClick,
                            focusRequester = tileSportsFocus,
                            upFocus = topFocus,
                            downFocus = tileGuideFocus,
                            leftFocus = if (isRtl) tileSportsFocus else tileLiveFocus,
                            rightFocus = if (isRtl) tileLiveFocus else tileSportsFocus,
                            iconSize = tileIconSize,
                            boxWidth = tileBoxWidth,
                            boxHeight = tileBoxHeight,
                            cornerRadius = tileCorner,
                            iconLabelSpacing = tileSpacing,
                            labelFontSize = tileLabelSize,
                            borderWidth = tileBorder,
                            glowSpread = tileGlow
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
                        FocusableNovaTile(
                            icon = Icons.Outlined.Movie,
                            label = stringResource(R.string.tile_movies_series),
                            onClick = onMoviesClick,
                            focusRequester = tileMoviesFocus,
                            upFocus = tileLiveFocus,
                            downFocus = if (isRtl) navSettingsFocus else navArchiveFocus,
                            leftFocus = if (isRtl) tileGuideFocus else tileMoviesFocus,
                            rightFocus = if (isRtl) tileMoviesFocus else tileGuideFocus,
                            iconSize = tileIconSize,
                            boxWidth = tileBoxWidth,
                            boxHeight = tileBoxHeight,
                            cornerRadius = tileCorner,
                            iconLabelSpacing = tileSpacing,
                            labelFontSize = tileLabelSize,
                            borderWidth = tileBorder,
                            glowSpread = tileGlow
                        )
                    }
                    Box(
                        modifier = Modifier
                            .width(colCenterSpacing)
                            .height(rowCenterSpacing),
                        contentAlignment = Alignment.Center
                    ) {
                        FocusableNovaTile(
                            icon = Icons.AutoMirrored.Outlined.FormatListBulleted,
                            label = stringResource(R.string.tile_tv_guide),
                            onClick = onGuideClick,
                            focusRequester = tileGuideFocus,
                            upFocus = tileSportsFocus,
                            downFocus = if (isRtl) navArchiveFocus else navSettingsFocus,
                            leftFocus = if (isRtl) tileGuideFocus else tileMoviesFocus,
                            rightFocus = if (isRtl) tileMoviesFocus else tileGuideFocus,
                            iconSize = tileIconSize,
                            boxWidth = tileBoxWidth,
                            boxHeight = tileBoxHeight,
                            cornerRadius = tileCorner,
                            iconLabelSpacing = tileSpacing,
                            labelFontSize = tileLabelSize,
                            borderWidth = tileBorder,
                            glowSpread = tileGlow
                        )
                    }
                }
            }

            // Bottom End (Bottom Left in RTL, Bottom Right in LTR): Subscription info
            Column(
                modifier = Modifier.align(Alignment.BottomEnd),
                horizontalAlignment = Alignment.End
            ) {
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
                    text = daysLeftText,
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

            // Bottom Center: 6 small navigation icon buttons (Search, Archive, Lists, History, Settings, Power)
            val navItems = listOf(
                Triple(Icons.Outlined.Search, R.string.nav_search, onSearchClick),
                Triple(Icons.Outlined.Archive, R.string.nav_live, onArchiveClick),
                Triple(Icons.Outlined.Description, R.string.nav_list, onPlaylistsClick),
                Triple(Icons.Outlined.History, R.string.nav_history, onHistoryClick),
                Triple(Icons.Outlined.Settings, R.string.nav_settings, onSettingsClick),
                Triple(Icons.AutoMirrored.Outlined.Logout, R.string.nav_power, onPowerClick)
            )

            val navItemWidth = 72.dp * scale

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(
                    modifier = Modifier.align(Alignment.BottomCenter),
                    horizontalArrangement = Arrangement.spacedBy(10.dp * scale),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    navItems.forEachIndexed { index, (icon, labelRes, action) ->
                        val currentFocus = navFocuses[index]
                        val leftNeighbor = if (index > 0) navFocuses[index - 1] else currentFocus
                        val rightNeighbor = if (index < navFocuses.lastIndex) navFocuses[index + 1] else currentFocus
                        val nearestTile = if (index < 3) {
                            if (isRtl) tileGuideFocus else tileMoviesFocus
                        } else {
                            if (isRtl) tileMoviesFocus else tileGuideFocus
                        }

                        NovaIconButton(
                            icon = icon,
                            label = stringResource(labelRes),
                            onClick = action,
                            iconSize = 36.dp * scale,
                            boxWidth = 64.dp * scale,
                            boxHeight = 52.dp * scale,
                            cornerRadius = 14.dp * scale,
                            iconLabelSpacing = 6.dp * scale,
                            labelFontSize = (16f * scale).sp,
                            borderWidth = 2.5.dp * scale,
                            glowSpread = 12.dp * scale,
                            modifier = Modifier
                                // عرض یکسان برای هر ۶ دکمه تا ردیف نسبت به مرکز صفحه متقارن بماند
                                .width(navItemWidth)
                                .focusRequester(currentFocus)
                                .focusProperties {
                                    up = nearestTile
                                    down = currentFocus
                                    left = leftNeighbor
                                    right = rightNeighbor
                                }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FocusableNovaTile(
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
        label = "homeTileScale"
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

@Composable
private fun rememberNetworkConnectedState(context: Context): Boolean {
    val connectivityManager = remember(context) {
        runCatching {
            context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        }.getOrNull()
    }

    var isConnected by remember(connectivityManager) {
        mutableStateOf(checkNetworkConnected(connectivityManager))
    }

    DisposableEffect(connectivityManager) {
        if (connectivityManager == null) {
            onDispose { }
        } else {
            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    isConnected = checkNetworkConnected(connectivityManager)
                }

                override fun onLost(network: Network) {
                    isConnected = checkNetworkConnected(connectivityManager)
                }

                override fun onCapabilitiesChanged(
                    network: Network,
                    networkCapabilities: NetworkCapabilities
                ) {
                    isConnected = checkNetworkConnected(connectivityManager)
                }

                override fun onUnavailable() {
                    isConnected = false
                }
            }
            val registered = runCatching {
                connectivityManager.registerDefaultNetworkCallback(callback)
                true
            }.getOrDefault(false)

            onDispose {
                if (registered) {
                    runCatching { connectivityManager.unregisterNetworkCallback(callback) }
                }
            }
        }
    }

    return isConnected
}

private fun checkNetworkConnected(connectivityManager: ConnectivityManager?): Boolean {
    if (connectivityManager == null) return false
    return runCatching {
        val activeNetwork = connectivityManager.activeNetwork ?: return@runCatching false
        val capabilities = connectivityManager.getNetworkCapabilities(activeNetwork)
            ?: return@runCatching false
        capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }.getOrDefault(true)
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
