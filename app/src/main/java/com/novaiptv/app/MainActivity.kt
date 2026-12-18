package com.novaiptv.app

import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novaiptv.app.localization.LanguageManager
import com.novaiptv.app.player.PlaySource
import com.novaiptv.app.player.VlcEngine
import com.novaiptv.app.ui.addplaylist.AddPlaylistScreen
import com.novaiptv.app.ui.channels.ChannelListScreen
import com.novaiptv.app.ui.home.HomeScreen
import com.novaiptv.app.ui.player.PlayerScreen
import com.novaiptv.app.ui.settings.SettingsScreen
import com.novaiptv.app.ui.theme.NovaIptvTheme
import kotlinx.coroutines.launch

private enum class Screen {
    HOME,
    SETTINGS,
    ADD_PLAYLIST,
    CHANNELS,
    PLAYER
}

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val crashPrefs = applicationContext.getSharedPreferences("crash_report", MODE_PRIVATE)
        setContent {
            val languageManager = remember { LanguageManager(applicationContext) }
            val currentLanguage = remember { languageManager.getCurrentLanguage() }
            val coroutineScope = rememberCoroutineScope()
            var currentScreen by rememberSaveable { mutableStateOf(Screen.HOME) }
            var addPlaylistReturnScreen by rememberSaveable { mutableStateOf(Screen.HOME) }
            var selectedChannelTitle by rememberSaveable { mutableStateOf("") }
            var selectedChannelUrl by rememberSaveable { mutableStateOf("") }
            var crashText by remember { mutableStateOf(crashPrefs.getString("last", null)) }

            BackHandler(enabled = currentScreen != Screen.HOME) {
                currentScreen = when (currentScreen) {
                    Screen.PLAYER -> Screen.CHANNELS
                    Screen.ADD_PLAYLIST -> addPlaylistReturnScreen
                    Screen.CHANNELS,
                    Screen.SETTINGS,
                    Screen.HOME -> Screen.HOME
                }
            }

            NovaIptvTheme {
                val crash = crashText
                if (crash != null) {
                    CrashScreen(
                        text = crash,
                        onDismiss = {
                            crashPrefs.edit().remove("last").apply()
                            crashText = null
                        }
                    )
                } else {
                    when (currentScreen) {
                        Screen.HOME -> {
                            HomeScreen(
                                onAddPlaylistClick = {
                                    addPlaylistReturnScreen = Screen.HOME
                                    currentScreen = Screen.ADD_PLAYLIST
                                },
                                onLiveClick = { currentScreen = Screen.CHANNELS },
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
                                onBackClick = { currentScreen = addPlaylistReturnScreen },
                                onPlaylistSaved = { currentScreen = addPlaylistReturnScreen }
                            )
                        }
                        Screen.CHANNELS -> {
                            ChannelListScreen(
                                onBackClick = { currentScreen = Screen.HOME },
                                onAddPlaylistClick = {
                                    addPlaylistReturnScreen = Screen.CHANNELS
                                    currentScreen = Screen.ADD_PLAYLIST
                                },
                                onChannelClick = { channel ->
                                    selectedChannelTitle = channel.name
                                    selectedChannelUrl = channel.url
                                    currentScreen = Screen.PLAYER
                                }
                            )
                        }
                        Screen.PLAYER -> {
                            if (selectedChannelUrl.isNotEmpty()) {
                                PlayerScreen(
                                    title = selectedChannelTitle,
                                    sources = listOf(
                                        PlaySource(selectedChannelUrl, selectedChannelTitle)
                                    )
                                )
                            } else {
                                currentScreen = Screen.CHANNELS
                            }
                        }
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

@Composable
private fun CrashScreen(text: String, onDismiss: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF101418))
            .safeDrawingPadding()
            .padding(16.dp)
    ) {
        Text(
            text = "CRASH REPORT - screenshot this",
            color = Color(0xFFFF6B6B),
            fontSize = 16.sp
        )
        Button(onClick = onDismiss, modifier = Modifier.padding(vertical = 8.dp)) {
            Text("Continue")
        }
        SelectionContainer {
            Text(
                text = text.take(3500),
                color = Color.White,
                fontSize = 11.sp,
                modifier = Modifier.verticalScroll(rememberScrollState())
            )
        }
    }
}
