package com.novaiptv.app.ui.playlists

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import com.novaiptv.app.data.playlist.Playlist
import com.novaiptv.app.data.playlist.PlaylistRepository
import com.novaiptv.app.data.playlist.PlaylistType
import com.novaiptv.app.ui.theme.NovaIptvTheme

private val PreviewPlaylists = listOf(
    Playlist(
        id = "1",
        name = "Living Room IPTV",
        type = PlaylistType.XTREAM,
        serverUrl = "http://live.example.com:8080",
        username = "user1",
        password = "secret"
    ),
    Playlist(
        id = "2",
        name = "Sports Channels M3U",
        type = PlaylistType.M3U,
        m3uUrl = "https://sports.cdn.net/playlist.m3u?token=xyz"
    ),
    Playlist(
        id = "3",
        name = "Backup Server",
        type = PlaylistType.XTREAM,
        serverUrl = "https://backup.stream.org",
        username = "user3",
        password = "secret"
    )
)

@Preview(
    name = "Playlists - English (LTR)",
    locale = "en",
    widthDp = 960,
    heightDp = 540,
    showBackground = true
)
@Composable
private fun PlaylistsScreenEnPreview() {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        NovaIptvTheme {
            PlaylistsScreenContent(
                playlists = PreviewPlaylists,
                activeId = "1",
                hostOf = PlaylistRepository::hostOf,
                onBackClick = {},
                onAddClick = {},
                onSelectActive = {},
                onEditClick = {},
                onDeleteConfirm = {}
            )
        }
    }
}

@Preview(
    name = "Playlists - Persian (RTL)",
    locale = "fa",
    widthDp = 960,
    heightDp = 540,
    showBackground = true
)
@Composable
private fun PlaylistsScreenFaPreview() {
    val faPlaylists = listOf(
        PreviewPlaylists[0].copy(name = "لیست خانه"),
        PreviewPlaylists[1].copy(name = "شبکه‌های ورزشی"),
        PreviewPlaylists[2].copy(name = "سرور پشتیبان")
    )
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        NovaIptvTheme {
            PlaylistsScreenContent(
                playlists = faPlaylists,
                activeId = "1",
                hostOf = PlaylistRepository::hostOf,
                onBackClick = {},
                onAddClick = {},
                onSelectActive = {},
                onEditClick = {},
                onDeleteConfirm = {}
            )
        }
    }
}

@Preview(
    name = "Playlists Empty - English (LTR)",
    locale = "en",
    widthDp = 960,
    heightDp = 540,
    showBackground = true
)
@Composable
private fun PlaylistsEmptyEnPreview() {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        NovaIptvTheme {
            PlaylistsScreenContent(
                playlists = emptyList(),
                activeId = null,
                hostOf = PlaylistRepository::hostOf,
                onBackClick = {},
                onAddClick = {},
                onSelectActive = {},
                onEditClick = {},
                onDeleteConfirm = {}
            )
        }
    }
}

@Preview(
    name = "Playlists Empty - Persian (RTL)",
    locale = "fa",
    widthDp = 960,
    heightDp = 540,
    showBackground = true
)
@Composable
private fun PlaylistsEmptyFaPreview() {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        NovaIptvTheme {
            PlaylistsScreenContent(
                playlists = emptyList(),
                activeId = null,
                hostOf = PlaylistRepository::hostOf,
                onBackClick = {},
                onAddClick = {},
                onSelectActive = {},
                onEditClick = {},
                onDeleteConfirm = {}
            )
        }
    }
}
