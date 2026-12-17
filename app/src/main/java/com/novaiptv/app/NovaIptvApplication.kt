package com.novaiptv.app

import android.app.Application
import com.novaiptv.app.localization.LanguageManager

class NovaIptvApplication : Application() {

    lateinit var languageManager: LanguageManager
        private set

    override fun onCreate() {
        super.onCreate()
        languageManager = LanguageManager(this)
        languageManager.restoreSavedLanguage()
    }
}
