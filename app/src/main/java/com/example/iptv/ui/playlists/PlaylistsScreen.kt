package com.example.iptv.ui.playlists

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.iptv.R
import com.example.iptv.ui.components.TvActionButton
import com.example.iptv.ui.theme.TvPalette

enum class PlaylistInputMode {
    M3U,
    XTREAM
}

@Composable
fun PlaylistsScreen(
    mode: PlaylistInputMode,
    onModeChange: (PlaylistInputMode) -> Unit,
    input: String,
    onInputChange: (String) -> Unit,
    serverUrl: String,
    onServerUrlChange: (String) -> Unit,
    username: String,
    onUsernameChange: (String) -> Unit,
    password: String,
    onPasswordChange: (String) -> Unit,
    statusMessage: String,
    isLoading: Boolean,
    onLoadAndSave: () -> Unit,
    onLoadSample: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val loadFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { loadFocus.requestFocus() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 56.dp, vertical = 36.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Text(stringResource(R.string.playlist_manager), style = MaterialTheme.typography.headlineLarge)

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TvActionButton(
                text = stringResource(R.string.mode_m3u),
                onClick = { onModeChange(PlaylistInputMode.M3U) },
                focusRequester = if (mode == PlaylistInputMode.M3U) loadFocus else null
            )
            TvActionButton(
                text = stringResource(R.string.mode_xtream),
                onClick = { onModeChange(PlaylistInputMode.XTREAM) }
            )
        }

        if (mode == PlaylistInputMode.M3U) {
            Text(stringResource(R.string.playlist_hint), style = MaterialTheme.typography.bodyMedium)
            OutlinedTextField(
                value = input,
                onValueChange = onInputChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp),
                maxLines = 8
            )
        } else {
            Text(stringResource(R.string.xtream_hint), style = MaterialTheme.typography.bodyMedium)
            OutlinedTextField(
                value = serverUrl,
                onValueChange = onServerUrlChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text(stringResource(R.string.field_server_url)) }
            )
            OutlinedTextField(
                value = username,
                onValueChange = onUsernameChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text(stringResource(R.string.field_username)) }
            )
            OutlinedTextField(
                value = password,
                onValueChange = onPasswordChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text(stringResource(R.string.field_password)) }
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            TvActionButton(
                text = if (isLoading) "..." else stringResource(R.string.load_playlist),
                onClick = { if (!isLoading) onLoadAndSave() },
                focusRequester = if (mode == PlaylistInputMode.XTREAM) loadFocus else null
            )
            if (mode == PlaylistInputMode.M3U) {
                TvActionButton(
                    text = stringResource(R.string.load_sample),
                    onClick = onLoadSample
                )
            }
        }

        if (statusMessage.isNotEmpty()) {
            Text(statusMessage, style = MaterialTheme.typography.titleMedium, color = TvPalette.FocusAccent)
        }
    }
}
