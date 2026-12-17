package com.novaiptv.app

import android.app.Application
import com.novaiptv.app.localization.LanguageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext

class NovaIptvApplication : Application() {

    lateinit var languageManager: LanguageManager
        private set

    override fun onCreate() {
        super.onCreate()
        languageManager = LanguageManager(this)

        val savedLanguage = runBlocking {
            withContext(Dispatchers.IO) {
                languageManager.getSavedLanguage()
            }
        }
        languageManager.applyLanguage(savedLanguage)
    }
}
