package com.example.iptv

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.iptv.locale.LanguageManager
import com.example.iptv.navigation.AppNavGraph
import com.example.iptv.ui.theme.IptvTvTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val initialLang = LanguageManager.getSavedLanguage(this)

        setContent {
            var currentLanguage by remember { mutableStateOf(initialLang) }

            IptvTvTheme {
                AppNavGraph(
                    currentLanguage = currentLanguage,
                    onToggleLanguage = {
                        val nextLang = if (currentLanguage == "fa") "en" else "fa"
                        currentLanguage = nextLang
                        LanguageManager.saveLanguage(this, nextLang)
                    }
                )
            }
        }
    }
}
