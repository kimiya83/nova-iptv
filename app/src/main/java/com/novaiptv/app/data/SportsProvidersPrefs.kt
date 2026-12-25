package com.novaiptv.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Persisted configuration for the Sports multi-provider layer. */
object SportsProvidersPrefs {
    private const val PREFS = "sports_providers"
    private const val KEY_MODE = "mode"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_SPORTS = "sports"
    private const val KEY_LEAGUES = "leagues"
    private const val KEY_REFRESH = "refresh_seconds"

    enum class Mode(val id: String) { AUTOMATIC("automatic"), ALL_PROVIDERS("all"), MANUAL("manual") }

    enum class Provider(val id: String, val title: String, val requiresKey: Boolean, val implemented: Boolean) {
        SPORT_SCORE("sportscore", "SportScore", false, true),
        OPEN_LIGA_DB("openligadb", "OpenLigaDB", false, true),
        API_FOOTBALL("api_football", "API-Football", true, false),
        THE_SPORTS_DB("thesportsdb", "TheSportsDB", true, false)
    }

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun mode(context: Context): Mode = Mode.values().firstOrNull { it.id == prefs(context).getString(KEY_MODE, Mode.AUTOMATIC.id) } ?: Mode.AUTOMATIC
    fun setMode(context: Context, mode: Mode) { prefs(context).edit().putString(KEY_MODE, mode.id).apply() }

    fun enabledProviders(context: Context): Set<Provider> {
        val raw = prefs(context).getStringSet(KEY_ENABLED, null)
        return if (raw == null) setOf(Provider.SPORT_SCORE, Provider.OPEN_LIGA_DB)
        else Provider.values().filter { it.id in raw }.toSet()
    }

    fun setProviderEnabled(context: Context, provider: Provider, enabled: Boolean) {
        val next = enabledProviders(context).toMutableSet()
        if (enabled) next.add(provider) else next.remove(provider)
        prefs(context).edit().putStringSet(KEY_ENABLED, next.map { it.id }.toSet()).apply()
    }

    fun selectedSports(context: Context): Set<String> = readSet(context, KEY_SPORTS) ?: setOf("football", "basketball", "cricket", "tennis")
    fun setSelectedSports(context: Context, values: Set<String>) = writeSet(context, KEY_SPORTS, values)
    fun selectedLeagues(context: Context): Set<String> = readSet(context, KEY_LEAGUES) ?: emptySet()
    fun setSelectedLeagues(context: Context, values: Set<String>) = writeSet(context, KEY_LEAGUES, values)
    fun refreshSeconds(context: Context): Int = prefs(context).getInt(KEY_REFRESH, 90).coerceIn(30, 600)
    fun setRefreshSeconds(context: Context, value: Int) { prefs(context).edit().putInt(KEY_REFRESH, value.coerceIn(30, 600)).apply() }

    private fun readSet(context: Context, key: String): Set<String>? {
        val raw = prefs(context).getString(key, null) ?: return null
        return runCatching { val a = JSONArray(raw); (0 until a.length()).map { a.getString(it) }.toSet() }.getOrNull()
    }
    private fun writeSet(context: Context, key: String, values: Set<String>) {
        val array = JSONArray(); values.sorted().forEach(array::put)
        prefs(context).edit().putString(key, array.toString()).apply()
    }
}
