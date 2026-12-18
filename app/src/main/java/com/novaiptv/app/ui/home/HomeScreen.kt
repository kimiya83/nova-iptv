package com.novaiptv.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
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

// Temporary demo data until real account/playlist data is connected.
private const val DemoExpiryMillis = 1799366400000L // 08 Jan 2027
private const val DemoIp = "185.20.14.88"
private const val DemoMaskedIp = "185.20.xx.xx"
private const val DayMillis = 86_400_000L

@Composable
fun HomeScreen(
    onSettingsClick: () -> Unit = {},
    onPowerClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(15_000)
        }
    }

    val firstTileFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { firstTileFocus.requestFocus() }
    }

    val calendar = Calendar.getInstance().apply { timeInMillis = now }
    val clockText = twoDigits(context, calendar.get(Calendar.HOUR_OF_DAY)) +
        ":" + twoDigits(context, calendar.get(Calendar.MINUTE))
    val dateText = LocaleFormatter.formatDate(context, now)
    val expiryText = LocaleFormatter.formatDate(context, DemoExpiryMillis)
    val daysLeft = ((DemoExpiryMillis - now) / DayMillis).toInt()

    Box(
        modifier = modifier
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
            .safeDrawingPadding()
            .padding(horizontal = 48.dp, vertical = 28.dp)
    ) {
        // Top start: Add Playlist
        NovaPillButton(
            icon = Icons.Outlined.Add,
            text = stringResource(R.string.action_add_playlist),
            onClick = { },
            modifier = Modifier.align(Alignment.TopStart)
        )

        // Top end: clock, date, connection status, IP
        Column(
            modifier = Modifier.align(Alignment.TopEnd),
            horizontalAlignment = Alignment.End
        ) {
            Text(
                text = clockText,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = 44.sp,
                    lineHeight = 52.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = NovaTextPrimary
            )
            Text(
                text = dateText,
                style = MaterialTheme.typography.bodyLarge,
                color = NovaTextPrimary
            )
            Spacer(modifier = Modifier.size(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(NovaSuccess)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.status_connected),
                    style = MaterialTheme.typography.bodyMedium,
                    color = NovaSuccess
                )
            }
            Text(
                text = stringResource(R.string.home_ip, DemoIp),
                style = MaterialTheme.typography.bodyMedium,
                color = NovaTextSecondary
            )
        }

        // Center: 2x2 main tiles
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(28.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(96.dp)) {
                NovaTile(
                    icon = Icons.Outlined.LiveTv,
                    label = stringResource(R.string.tile_live_stream),
                    onClick = { },
                    modifier = Modifier.focusRequester(firstTileFocus)
                )
                NovaTile(
                    icon = Icons.Outlined.EmojiEvents,
                    label = stringResource(R.string.tile_sports),
                    onClick = { }
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(96.dp)) {
                NovaTile(
                    icon = Icons.Outlined.Movie,
                    label = stringResource(R.string.tile_movies_series),
                    onClick = { }
                )
                NovaTile(
                    icon = Icons.AutoMirrored.Outlined.FormatListBulleted,
                    label = stringResource(R.string.tile_tv_guide),
                    onClick = { }
                )
            }
        }

        // Bottom start: subscription info
        Column(modifier = Modifier.align(Alignment.BottomStart)) {
            Text(
                text = stringResource(R.string.home_expiration, expiryText),
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = NovaTextPrimary
            )
            Text(
                text = LocaleFormatter.formatDaysLeft(context, daysLeft),
                style = MaterialTheme.typography.bodyMedium,
                color = NovaTextSecondary
            )
            Text(
                text = stringResource(R.string.home_ip, DemoMaskedIp),
                style = MaterialTheme.typography.bodyMedium,
                color = NovaTextSecondary
            )
        }

        // Bottom center: navigation bar
        Row(
            modifier = Modifier.align(Alignment.BottomCenter),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NovaIconButton(
                icon = Icons.Outlined.Search,
                label = stringResource(R.string.nav_search),
                onClick = { }
            )
            NovaIconButton(
                icon = Icons.Outlined.Tv,
                label = stringResource(R.string.nav_live),
                onClick = { }
            )
            NovaIconButton(
                icon = Icons.AutoMirrored.Outlined.FormatListBulleted,
                label = stringResource(R.string.nav_list),
                onClick = { }
            )
            NovaIconButton(
                icon = Icons.Outlined.History,
                label = stringResource(R.string.nav_history),
                onClick = { }
            )
            NovaIconButton(
                icon = Icons.Outlined.Settings,
                label = stringResource(R.string.nav_settings),
                onClick = onSettingsClick
            )
            NovaIconButton(
                icon = Icons.Outlined.PowerSettingsNew,
                label = stringResource(R.string.nav_power),
                onClick = onPowerClick
            )
        }
    }
}

private fun twoDigits(context: android.content.Context, value: Int): String {
    return if (value < 10) {
        LocaleFormatter.formatNumber(context, 0) + LocaleFormatter.formatNumber(context, value)
    } else {
        LocaleFormatter.formatNumber(context, value)
    }
}
