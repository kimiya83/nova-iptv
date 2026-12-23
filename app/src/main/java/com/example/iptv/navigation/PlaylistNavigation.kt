package com.example.iptv.navigation

import androidx.compose.runtime.Composable
import com.example.iptv.data.M3uParser
import com.example.iptv.data.XtreamClient
import com.example.iptv.ui.playlists.PlaylistInputMode
import com.example.iptv.ui.playlists.PlaylistsScreen
import com.example.iptv.player.MediaItemDescriptor
import java.net.URLEncoder

@Composable
fun PlaylistNavigation(state: AppNavState, onBack: () -> Unit) {
    PlaylistsScreen(
        mode = state.playlistMode,
        onModeChange = { state.playlistMode = it },
        input = state.sourceInput,
        onInputChange = { state.sourceInput = it },
        serverUrl = state.xtreamServer,
        onServerUrlChange = { state.xtreamServer = it },
        username = state.xtreamUser,
        onUsernameChange = { state.xtreamUser = it },
        password = state.xtreamPass,
        onPasswordChange = { state.xtreamPass = it },
        statusMessage = state.statusMessage,
        isLoading = state.isLoading,
        onLoadAndSave = {
            if (state.isLoading) return@PlaylistsScreen
            if (state.playlistMode == PlaylistInputMode.M3U) {
                val input = state.sourceInput.trim()
                if (input.isEmpty()) {
                    state.statusMessage = "Enter M3U text or URL"
                    return@PlaylistsScreen
                }
                if (input.startsWith("#EXTM3U") || input.contains("#EXTINF:")) {
                    val meta = M3uParser.parseWithMeta(input)
                    state.applyPlaylist("RAW_M3U", meta.items, meta.epgUrl)
                } else {
                    state.isLoading = true
                    state.statusMessage = "Downloading M3U..."
                    state.launchTask {
                        val result = M3uParser.fetchFromUrlWithMeta(input)
                        state.isLoading = false
                        result.onSuccess { meta ->
                            state.applyPlaylist(input, meta.items, meta.epgUrl)
                        }.onFailure {
                            state.statusMessage = it.message ?: "Fetch failed"
                        }
                    }
                }
            } else {
                val server = state.xtreamServer.trim().trimEnd('/')
                val user = state.xtreamUser.trim()
                val pass = state.xtreamPass
                state.isLoading = true
                state.statusMessage = "Loading Xtream..."
                state.launchTask {
                    val result = XtreamClient.fetchAll(XtreamClient.Credentials(server, user, pass))
                    state.isLoading = false
                    result.onSuccess { parsed ->
                        val epgUrl = "$server/xmltv.php?username=${URLEncoder.encode(user, "UTF-8")}" +
                            "&password=${URLEncoder.encode(pass, "UTF-8")}"
                        state.applyPlaylist("XTREAM:$server", parsed, epgUrl)
                    }.onFailure {
                        state.statusMessage = it.message ?: "Xtream failed"
                    }
                }
            }
        },
        onLoadSample = {
            val sample = """
                #EXTM3U
                #EXTINF:-1 group-title="Live TV",Mux Test HLS
                https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8
                #EXTINF:-1 group-title="Sports",Sports Arena HLS
                https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8
                #EXTINF:-1 group-title="Movies",Big Buck Bunny VOD
                https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4
            """.trimIndent()
            state.sourceInput = sample
            state.playlistMode = PlaylistInputMode.M3U
            val meta = M3uParser.parseWithMeta(sample)
            state.applyPlaylist("SAMPLE", meta.items, "")
        },
        onBack = onBack
    )
}

/** Saves a freshly loaded playlist. An empty result never replaces the existing one. */
private fun AppNavState.applyPlaylist(source: String, loaded: List<MediaItemDescriptor>, epgUrl: String) {
    if (loaded.isEmpty()) {
        statusMessage = "No items found. The previous playlist was kept."
        return
    }
    repository.savePlaylist(source, loaded, epgUrl)
    items = loaded
    statusMessage = "${loaded.size} items saved"
    loadGuide(epgUrl) { result ->
        result.onSuccess { statusMessage = "${loaded.size} items · guide $it" }
            .onFailure { statusMessage = "${loaded.size} items · guide failed" }
    }
}
