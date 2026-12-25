package com.novaiptv.app.ui.channels

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.novaiptv.app.R
import com.novaiptv.app.data.Channel
import com.novaiptv.app.data.ChannelErrorType
import com.novaiptv.app.data.playlist.Playlist
import com.novaiptv.app.ui.components.NovaPillButton
import com.novaiptv.app.ui.theme.NovaError
import com.novaiptv.app.ui.theme.NovaTextPrimary

internal sealed interface ChannelListUiState {
    data object Loading : ChannelListUiState
    data object NoPlaylist : ChannelListUiState
    data class Error(
        val playlist: Playlist,
        val type: ChannelErrorType,
        val httpCode: Int?
    ) : ChannelListUiState

    data class Loaded(
        val playlist: Playlist,
        val channels: List<Channel>,
        val groups: List<String>
    ) : ChannelListUiState
}

@Composable
internal fun ChannelListLoadingView(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxHeight(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            CircularProgressIndicator(color = NeonCyan, strokeWidth = 3.dp)
            Text(
                text = stringResource(R.string.channels_loading),
                style = MaterialTheme.typography.titleMedium,
                color = NovaTextPrimary
            )
        }
    }
}

@Composable
internal fun ChannelListNoPlaylistView(
    actionFocus: FocusRequester,
    onAddPlaylistClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxHeight(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.LiveTv,
                contentDescription = null,
                tint = NeonCyan,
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
                modifier = Modifier.focusRequester(actionFocus)
            )
        }
    }
}

@Composable
internal fun ChannelListErrorView(
    type: ChannelErrorType,
    httpCode: Int?,
    actionFocus: FocusRequester,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val localizedErrorMessage = when (type) {
        ChannelErrorType.NO_INTERNET_OR_DNS -> stringResource(R.string.error_no_internet_dns)
        ChannelErrorType.TIMEOUT -> stringResource(R.string.error_timeout)
        ChannelErrorType.HTTP_ERROR -> stringResource(R.string.error_http_code, httpCode ?: 0)
        ChannelErrorType.INVALID_FORMAT -> stringResource(R.string.error_invalid_playlist_format)
    }
    Box(
        modifier = modifier.fillMaxHeight(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.ErrorOutline,
                contentDescription = null,
                tint = NovaError,
                modifier = Modifier.size(54.dp)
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
                onClick = onRetry,
                modifier = Modifier.focusRequester(actionFocus)
            )
        }
    }
}
