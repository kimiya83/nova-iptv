package com.novaiptv.app.localization

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.Locale

private val Context.languageDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "nova_iptv_language_preferences"
)

class LanguageManager(private val context: Context) {

    val languageFlow: Flow<String> = context.languageDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            normalizeLanguage(preferences[KEY_APP_LANGUAGE])
        }

    suspend fun getSavedLanguage(): String {
        return languageFlow.first()
    }

    suspend fun setLanguage(languageCode: String) {
        val normalized = normalizeLanguage(languageCode)
        context.languageDataStore.edit { preferences ->
            preferences[KEY_APP_LANGUAGE] = normalized
        }
        withContext(Dispatchers.Main.immediate) {
            applyLanguage(normalized)
        }
    }

    suspend fun restoreSavedLanguage(): String {
        val savedLanguage = withContext(Dispatchers.IO) {
            getSavedLanguage()
        }
        withContext(Dispatchers.Main.immediate) {
            applyLanguage(savedLanguage)
        }
        return savedLanguage
    }

    fun applyLanguage(languageCode: String) {
        val normalized = normalizeLanguage(languageCode)
        val targetLocale = Locale.forLanguageTag(normalized)
        Locale.setDefault(targetLocale)

        val currentTags = AppCompatDelegate.getApplicationLocales().toLanguageTags()
        if (currentTags != normalized) {
            AppCompatDelegate.setApplicationLocales(
                LocaleListCompat.forLanguageTags(normalized)
            )
        }
    }

    fun getCurrentLanguage(): String {
        val appLocale = AppCompatDelegate.getApplicationLocales()[0]
        val language = appLocale?.language ?: Locale.getDefault().language
        return normalizeLanguage(language)
    }

    fun isRtl(languageCode: String = getCurrentLanguage()): Boolean {
        return normalizeLanguage(languageCode) == LANGUAGE_PERSIAN
    }

    companion object {
        const val LANGUAGE_ENGLISH = "en"
        const val LANGUAGE_PERSIAN = "fa"

        val SUPPORTED_LANGUAGES: List<String> = listOf(
            LANGUAGE_ENGLISH,
            LANGUAGE_PERSIAN
        )

        private val KEY_APP_LANGUAGE = stringPreferencesKey("app_language")

        fun normalizeLanguage(languageCode: String?): String {
            return when (
                languageCode
                    ?.lowercase(Locale.ROOT)
                    ?.substringBefore("-")
                    ?.substringBefore("_")
            ) {
                LANGUAGE_PERSIAN -> LANGUAGE_PERSIAN
                else -> LANGUAGE_ENGLISH
            }
        }
    }
}
