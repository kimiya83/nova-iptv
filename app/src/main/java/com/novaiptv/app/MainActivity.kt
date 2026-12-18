package com.novaiptv.app

import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.novaiptv.app.localization.LanguageManager
import com.novaiptv.app.player.PlaySource
import com.novaiptv.app.player.VlcEngine
import com.novaiptv.app.ui.addplaylist.AddPlaylistScreen
import com.novaiptv.app.ui.home.HomeScreen
import com.novaiptv.app.ui.player.PlayerScreen
import com.novaiptv.app.ui.settings.SettingsScreen
import com.novaiptv.app.ui.theme.NovaIptvTheme
import kotlinx.coroutines.launch

private enum class Screen {
    HOME,
    SETTINGS,
    ADD_PLAYLIST,
    PLAYER
}

// استریم‌های تست موقت. بعد از ساخت لایه‌ی Xtream/M3U حذف می‌شن.
private val testSources = listOf(
    PlaySource("https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8", "HD"),
    PlaySource("https://bitdash-a.akamaihd.net/content/sintel/hls/playlist.m3u8", "SD")
)

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val languageManager = remember { LanguageManager(applicationContext) }
            val currentLanguage = remember { languageManager.getCurrentLanguage() }
            val coroutineScope = rememberCoroutineScope()
            var currentScreen by rememberSaveable { mutableStateOf(Screen.HOME) }

            BackHandler(enabled = currentScreen != Screen.HOME) {
                currentScreen = Screen.HOME
            }

            NovaIptvTheme {
                when (currentScreen) {
                    Screen.HOME -> {
                        HomeScreen(
                            onAddPlaylistClick = { currentScreen = Screen.ADD_PLAYLIST },
                            onLiveClick = { currentScreen = Screen.PLAYER },
                            onSettingsClick = { currentScreen = Screen.SETTINGS },
                            onPowerClick = { finish() }
                        )
                    }
                    Screen.SETTINGS -> {
                        SettingsScreen(
                            currentLanguage = currentLanguage,
                            onSelectLanguage = { languageCode ->
                                coroutineScope.launch {
                                    languageManager.setLanguage(languageCode)
                                }
                            },
                            onBackClick = { currentScreen = Screen.HOME }
                        )
                    }
                    Screen.ADD_PLAYLIST -> {
                        AddPlaylistScreen(
                            onBackClick = { currentScreen = Screen.HOME },
                            onPlaylistSaved = { currentScreen = Screen.HOME }
                        )
                    }
                    Screen.PLAYER -> {
                        PlayerScreen(
                            title = "تست",
                            sources = testSources
                        )
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing) VlcEngine.release()
    }
}
