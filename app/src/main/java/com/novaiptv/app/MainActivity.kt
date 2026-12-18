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
import com.novaiptv.app.ui.addplaylist.AddPlaylistScreen
import com.novaiptv.app.ui.home.HomeScreen
import com.novaiptv.app.ui.settings.SettingsScreen
import com.novaiptv.app.ui.theme.NovaIptvTheme
import kotlinx.coroutines.launch

private enum class Screen {
    HOME,
    SETTINGS,
    ADD_PLAYLIST
}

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
                }
            }
        }
    }
}
