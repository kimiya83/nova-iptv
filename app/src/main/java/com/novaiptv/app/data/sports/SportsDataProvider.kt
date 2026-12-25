package com.novaiptv.app.data.sports

import com.novaiptv.app.data.SportsProvidersPrefs

/** Provider-neutral match model. Provider identifiers are retained for deduplication/auditing. */
data class SportsMatch(
    val providerId: String,
    val providerMatchId: String,
    val sport: String,
    val competition: String,
    val homeTeam: String,
    val awayTeam: String,
    val kickoffUtcMillis: Long?,
    val homeScore: Int? = null,
    val awayScore: Int? = null,
    val status: String = "scheduled"
)

data class SportsResult<T>(val data: T, val providerId: String)

/** Contract implemented by independent network adapters; never depends on VLC or Media3. */
interface SportsDataProvider {
    val id: SportsProvidersPrefs.Provider
    suspend fun fetchMatches(sport: String): Result<List<SportsMatch>>
}

/** Stable cross-provider key used to merge duplicate fixtures without trusting provider IDs. */
object SportsMatchIdentity {
    fun key(match: SportsMatch): String {
        fun norm(value: String) = value.lowercase().replace(Regex("[^\\p{L}\\p{N}]"), "")
        val teams = listOf(norm(match.homeTeam), norm(match.awayTeam)).sorted()
        val day = match.kickoffUtcMillis?.let { it / 86_400_000L } ?: -1L
        return "${norm(match.sport)}|${norm(match.competition)}|${teams[0]}|${teams[1]}|$day"
    }

    fun merge(matches: List<SportsMatch>): List<SportsMatch> =
        matches.groupBy(::key).values.map { group ->
            // Prefer a live/score-bearing result, then preserve first provider's stable record.
            group.firstOrNull { it.status.equals("live", true) && (it.homeScore != null || it.awayScore != null) }
                ?: group.firstOrNull { it.homeScore != null || it.awayScore != null }
                ?: group.first()
        }.sortedBy { it.kickoffUtcMillis ?: Long.MAX_VALUE }
}
