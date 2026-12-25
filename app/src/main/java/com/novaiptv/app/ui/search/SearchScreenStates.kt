package com.novaiptv.app.ui.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.novaiptv.app.R
import com.novaiptv.app.data.Channel
import com.novaiptv.app.data.ChannelErrorType
import com.novaiptv.app.ui.components.NovaPillButton
import com.novaiptv.app.ui.theme.NovaError
import com.novaiptv.app.ui.theme.NovaIptvTheme
import com.novaiptv.app.ui.theme.NovaTextPrimary

@Composable
internal fun SearchLoadingState() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            CircularProgressIndicator(
                color = SearchNeonCyanAccent,
                strokeWidth = 3.dp
            )
            Text(
                text = stringResource(R.string.channels_loading),
                style = MaterialTheme.typography.titleMedium,
                color = NovaTextPrimary
            )
        }
    }
}

@Composable
internal fun SearchNoPlaylistState(
    actionFocus: FocusRequester,
    backFocus: FocusRequester,
    onAddPlaylistClick: () -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.LiveTv,
                contentDescription = null,
                tint = SearchNeonCyanAccent,
                modifier = Modifier.size(56.dp)
            )
            Text(
                text = stringResource(R.string.channels_empty_no_playlist),
                style = MaterialTheme.typography.titleLarge,
                color = NovaTextPrimary,
                textAlign = TextAlign.Center
            )
            NovaPillButton(
                icon = Icons.Outlined.Add,
                text = stringResource(R.string.action_add_playlist),
                onClick = onAddPlaylistClick,
                modifier = Modifier
                    .focusRequester(actionFocus)
                    .focusProperties {
                        up = backFocus
                        down = actionFocus
                    }
            )
        }
    }
}

@Composable
internal fun SearchErrorState(
    type: ChannelErrorType,
    httpCode: Int?,
    actionFocus: FocusRequester,
    backFocus: FocusRequester,
    onRetryClick: () -> Unit
) {
    val localizedErrorMessage = when (type) {
        ChannelErrorType.NO_INTERNET_OR_DNS -> stringResource(R.string.error_no_internet_dns)
        ChannelErrorType.TIMEOUT -> stringResource(R.string.error_timeout)
        ChannelErrorType.HTTP_ERROR -> stringResource(R.string.error_http_code, httpCode ?: 0)
        ChannelErrorType.INVALID_FORMAT -> stringResource(R.string.error_invalid_playlist_format)
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.ErrorOutline,
                contentDescription = null,
                tint = NovaError,
                modifier = Modifier.size(56.dp)
            )
            Text(
                text = localizedErrorMessage,
                style = MaterialTheme.typography.titleLarge,
                color = NovaTextPrimary,
                textAlign = TextAlign.Center
            )
            NovaPillButton(
                icon = Icons.Outlined.Refresh,
                text = stringResource(R.string.action_retry),
                onClick = onRetryClick,
                modifier = Modifier
                    .focusRequester(actionFocus)
                    .focusProperties {
                        up = backFocus
                        down = actionFocus
                    }
            )
        }
    }
}

@Preview(
    name = "Search English",
    widthDp = 960,
    heightDp = 540,
    locale = "en",
    showBackground = true
)
@Composable
private fun SearchScreenEnPreview() {
    val sampleChannels = listOf(
        Channel(name = "BBC World News", url = "http://example.com/1", group = "News"),
        Channel(name = "BeIN Sports 1 HD", url = "http://example.com/2", group = "Sports"),
        Channel(name = "Nova Cinema", url = "http://example.com/3", group = "Movies")
    )
    NovaIptvTheme {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            SearchScreenContent(
                uiState = SearchUiState.Loaded(
                    playlistId = "p1",
                    playlistName = "Main IPTV",
                    channels = sampleChannels
                ),
                query = "Sports",
                results = listOf(sampleChannels[1]),
                favoriteUrls = setOf("http://example.com/2"),
                onQueryChange = {},
                onBackClick = {},
                onAddPlaylistClick = {},
                onRetryClick = {},
                onChannelClick = {},
                onToggleFavorite = {}
            )
        }
    }
}

@Preview(
    name = "Search Persian",
    widthDp = 960,
    heightDp = 540,
    locale = "fa",
    showBackground = true
)
@Composable
private fun SearchScreenFaPreview() {
    val sampleChannels = listOf(
        Channel(name = "ورزش ۳ اچ‌دی", url = "http://example.com/1", group = "ورزشی"),
        Channel(name = "شبکه نسیم", url = "http://example.com/2", group = "سرگرمی")
    )
    NovaIptvTheme {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            SearchScreenContent(
                uiState = SearchUiState.Loaded(
                    playlistId = "p1",
                    playlistName = "لیست اصلی",
                    channels = sampleChannels
                ),
                query = "ورزش",
                results = listOf(sampleChannels[0]),
                favoriteUrls = setOf("http://example.com/1"),
                onQueryChange = {},
                onBackClick = {},
                onAddPlaylistClick = {},
                onRetryClick = {},
                onChannelClick = {},
                onToggleFavorite = {}
            )
        }
    }
}
