package com.novaiptv.app.localization

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.util.Locale

private val Context.languageDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "nova_iptv_preferences"
)

enum class AppLanguage(val tag: String) {
    ENGLISH("en"),
    PERSIAN("fa");

    val isRtl: Boolean
        get() = this == PERSIAN

    companion object {
        fun fromTag(tag: String?): AppLanguage {
            return entries.firstOrNull { it.tag.equals(tag, ignoreCase = true) } ?: ENGLISH
        }
    }
}

class LanguageManager(private val context: Context) {

    private val appContext = context.applicationContext

    val languageFlow: Flow<AppLanguage> = appContext.languageDataStore.data.map { prefs ->
        val savedTag = prefs[KEY_APP_LANGUAGE]
        if (savedTag != null) {
            AppLanguage.fromTag(savedTag)
        } else {
            resolveCurrentLanguage()
        }
    }

    fun restoreSavedLanguage() {
        val savedTag = runBlocking(Dispatchers.IO) {
            appContext.languageDataStore.data.first()[KEY_APP_LANGUAGE]
        }
        if (savedTag != null) {
            applyLocale(AppLanguage.fromTag(savedTag))
        }
    }

    suspend fun setLanguage(language: AppLanguage) {
        appContext.languageDataStore.edit { prefs ->
            prefs[KEY_APP_LANGUAGE] = language.tag
        }
        withContext(Dispatchers.Main.immediate) {
            applyLocale(language)
        }
    }

    fun getCurrentLanguage(): AppLanguage = resolveCurrentLanguage()

    private fun applyLocale(language: AppLanguage) {
        val currentTags = AppCompatDelegate.getApplicationLocales().toLanguageTags()
        if (!currentTags.equals(language.tag, ignoreCase = true)) {
            AppCompatDelegate.setApplicationLocales(
                LocaleListCompat.forLanguageTags(language.tag)
            )
        }
    }

    private fun resolveCurrentLanguage(): AppLanguage {
        val appLocales = AppCompatDelegate.getApplicationLocales()
        val activeLocale = if (!appLocales.isEmpty) {
            appLocales[0]
        } else {
            Locale.getDefault()
        }
        return AppLanguage.fromTag(activeLocale?.language)
    }

    companion object {
        private val KEY_APP_LANGUAGE = stringPreferencesKey("app_language")
    }
}
