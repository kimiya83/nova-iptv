package com.novaiptv.app.data.sports

import com.novaiptv.app.data.NovaHttpClient
import com.novaiptv.app.data.SportsProvidersPrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/** SportScore's public widget API. Its free tier requires visible attribution in the UI. */
class SportScoreProvider : SportsDataProvider {
    override val id = SportsProvidersPrefs.Provider.SPORT_SCORE

    override suspend fun fetchMatches(sport: String): Result<List<SportsMatch>> = withContext(Dispatchers.IO) {
        runCatching {
            require(sport in setOf("football", "basketball", "cricket", "tennis")) { "Unsupported SportScore sport: $sport" }
            val url = "https://sportscore.com/api/widget/matches/?sport=$sport&limit=100"
            val request = Request.Builder().url(url).header("Accept", "application/json").build()
            val body = NovaHttpClient.shared.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("SportScore HTTP ${response.code}")
                response.body?.string() ?: error("SportScore returned an empty response")
            }
            parseSportScore(body, sport)
        }
    }

    private fun parseSportScore(raw: String, sport: String): List<SportsMatch> {
        val trimmed = raw.trimStart()
        val array = if (trimmed.startsWith("[")) JSONArray(raw) else {
            val root = JSONObject(raw)
            val nested = root.optJSONObject("data")
            when {
                root.opt("matches") is JSONArray -> root.getJSONArray("matches")
                root.opt("data") is JSONArray -> root.getJSONArray("data")
                root.opt("results") is JSONArray -> root.getJSONArray("results")
                nested != null && nested.opt("matches") is JSONArray -> nested.getJSONArray("matches")
                nested != null && nested.opt("results") is JSONArray -> nested.getJSONArray("results")
                else -> JSONArray()
            }
        }
        return (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            val home = item.stringAt("home", "home_team", "homeTeam", "team1")
            val away = item.stringAt("away", "away_team", "awayTeam", "team2")
            if (home.isBlank() || away.isBlank()) return@mapNotNull null
            SportsMatch(
                providerId = id.id,
                providerMatchId = item.stringAt("id", "match_id", "slug"),
                sport = sport,
                competition = item.stringAt("competition", "league", "tournament", "league_name"),
                homeTeam = home,
                awayTeam = away,
                kickoffUtcMillis = parseDate(item.stringAt("date", "datetime", "start_time", "kickoff")),
                homeScore = item.intAt("home_score", "homeScore", "score_home"),
                awayScore = item.intAt("away_score", "awayScore", "score_away"),
                status = item.stringAt("status", "state").ifBlank { "scheduled" }
            )
        }
    }
}

/** OpenLigaDB adapter: currently Bundesliga (bl1), football only. */
class OpenLigaDbProvider : SportsDataProvider {
    override val id = SportsProvidersPrefs.Provider.OPEN_LIGA_DB

    override suspend fun fetchMatches(sport: String): Result<List<SportsMatch>> = withContext(Dispatchers.IO) {
        runCatching {
            require(sport == "football") { "OpenLigaDB adapter currently supports football only" }
            val request = Request.Builder().url("https://api.openligadb.de/getmatchdata/bl1")
                .header("Accept", "application/json").build()
            val body = NovaHttpClient.shared.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("OpenLigaDB HTTP ${response.code}")
                response.body?.string() ?: error("OpenLigaDB returned an empty response")
            }
            val array = JSONArray(body)
            (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                val home = item.optJSONObject("Team1")?.optString("TeamName").orEmpty()
                val away = item.optJSONObject("Team2")?.optString("TeamName").orEmpty()
                if (home.isBlank() || away.isBlank()) return@mapNotNull null
                val resultList = item.optJSONArray("MatchResults")
                val result = if (resultList != null && resultList.length() > 0) {
                    resultList.optJSONObject(resultList.length() - 1)
                } else null
                SportsMatch(
                    providerId = id.id,
                    providerMatchId = item.optString("MatchID"),
                    sport = "football",
                    competition = item.optJSONObject("LeagueName")?.optString("LeagueName")
                        ?: item.optString("LeagueName", "Bundesliga"),
                    homeTeam = home,
                    awayTeam = away,
                    kickoffUtcMillis = parseDate(item.optString("MatchDateTimeUTC")),
                    homeScore = result?.let { it.optInt("PointsTeam1").takeUnless { _ -> it.isNull("PointsTeam1") } },
                    awayScore = result?.let { it.optInt("PointsTeam2").takeUnless { _ -> it.isNull("PointsTeam2") } },
                    status = if (item.optBoolean("MatchIsFinished")) "finished" else "scheduled"
                )
            }
        }
    }
}

private fun JSONObject.stringAt(vararg keys: String): String {
    for (key in keys) {
        val value = opt(key)
        val text = when (value) {
            is JSONObject -> value.optString("name", value.optString("title", value.optString("team_name", "")))
            is String -> value
            else -> ""
        }
        if (text.isNotBlank() && text != "null") return text
    }
    return ""
}

private fun JSONObject.intAt(vararg keys: String): Int? {
    for (key in keys) if (!isNull(key)) {
        val value = opt(key)
        if (value is Number) return value.toInt()
        value?.toString()?.toIntOrNull()?.let { return it }
    }
    return null
}

private fun parseDate(value: String): Long? {
    if (value.isBlank()) return null
    val formats = listOf("yyyy-MM-dd'T'HH:mm:ss.SSSX", "yyyy-MM-dd'T'HH:mm:ssX", "yyyy-MM-dd HH:mm:ss")
    for (format in formats) runCatching {
        val parser = SimpleDateFormat(format, Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        parser.parse(value)?.time
    }.getOrNull()?.let { return it }
    return value.toLongOrNull()
}
