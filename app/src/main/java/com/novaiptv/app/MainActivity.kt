package com.novaiptv.app

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import com.novaiptv.app.ui.home.HomeScreen
import com.novaiptv.app.ui.theme.NovaIptvTheme

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NovaIptvTheme {
                HomeScreen(onPowerClick = { finish() })
            }
        }
    }
}
