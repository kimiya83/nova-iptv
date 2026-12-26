package com.novaiptv.app.data.sports

import android.content.Context
import com.novaiptv.app.data.SportsProvidersPrefs

/** Orchestrates provider fallback, fan-out and duplicate merging away from the player layer. */
class SportsDataRepository(context: Context) {
    private val appContext = context.applicationContext
    private val providers: List<SportsDataProvider> = listOf(SportScoreProvider(), OpenLigaDbProvider())
    private val cache = HashMap<String, Pair<Long, List<SportsMatch>>>()

    suspend fun matches(sport: String, forceRefresh: Boolean = false): Result<List<SportsMatch>> {
        val key = sport.lowercase()
        val ttl = SportsProvidersPrefs.refreshSeconds(appContext) * 1_000L
        synchronized(cache) {
            val entry = cache[key]
            if (!forceRefresh && entry != null && System.currentTimeMillis() - entry.first < ttl) {
                return Result.success(entry.second)
            }
        }
        val mode = SportsProvidersPrefs.mode(appContext)
        val enabled = SportsProvidersPrefs.enabledProviders(appContext)
        val selected = if (mode == SportsProvidersPrefs.Mode.ALL_PROVIDERS) providers
            else providers.filter { it.id in enabled }
        if (selected.isEmpty()) return Result.success(emptyList())

        val collected = ArrayList<SportsMatch>()
        val errors = ArrayList<Throwable>()
        for (provider in selected) {
            val result = provider.fetchMatches(key)
            result.onSuccess { collected.addAll(it) }.onFailure { errors.add(it) }
            // Automatic mode stops at the first provider that returns usable data.
            if (mode == SportsProvidersPrefs.Mode.AUTOMATIC && collected.isNotEmpty()) break
        }
        if (collected.isEmpty() && errors.isNotEmpty()) return Result.failure(errors.first())
        val selectedLeagues = SportsProvidersPrefs.selectedLeagues(appContext)
        val leagueFiltered = if (key != "football" || selectedLeagues.isEmpty()) collected else {
            val aliases = mapOf(
                "eng.1" to listOf("premier league", "england"),
                "esp.1" to listOf("la liga", "laliga", "spain"),
                "ger.1" to listOf("bundesliga", "germany"),
                "ita.1" to listOf("serie a", "italy"),
                "fra.1" to listOf("ligue 1", "france"),
                "uefa.champions" to listOf("champions league", "uefa")
            )
            collected.filter { match ->
                val name = match.competition.lowercase()
                selectedLeagues.any { id -> aliases[id].orEmpty().any(name::contains) }
            }
        }
        val merged = SportsMatchIdentity.merge(leagueFiltered)
        synchronized(cache) { cache[key] = System.currentTimeMillis() to merged }
        return Result.success(merged)
    }

    fun clearCache() = synchronized(cache) { cache.clear() }
}
