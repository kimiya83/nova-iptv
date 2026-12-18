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
import com.novaiptv.app.ui.home.HomeScreen
import com.novaiptv.app.ui.settings.SettingsScreen
import com.novaiptv.app.ui.theme.NovaIptvTheme
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val languageManager = remember { LanguageManager(applicationContext) }
            val currentLanguage = remember { languageManager.getCurrentLanguage() }
            val coroutineScope = rememberCoroutineScope()
            var showSettings by rememberSaveable { mutableStateOf(false) }

            BackHandler(enabled = showSettings) {
                showSettings = false
            }

            NovaIptvTheme {
                if (showSettings) {
                    SettingsScreen(
                        currentLanguage = currentLanguage,
                        onSelectLanguage = { languageCode ->
                            coroutineScope.launch {
                                languageManager.setLanguage(languageCode)
                            }
                        },
                        onBackClick = { showSettings = false }
                    )
                } else {
                    HomeScreen(
                        onSettingsClick = { showSettings = true },
                        onPowerClick = { finish() }
                    )
                }
            }
        }
    }
}
