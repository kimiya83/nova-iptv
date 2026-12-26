package com.novaiptv.app.data.sports

import org.junit.Assert.assertEquals
import org.junit.Test

class SportsMatchIdentityTest {
    @Test
    fun mergesSameFixtureFromDifferentProviders() {
        val first = SportsMatch("sportscore", "a1", "football", "Bundesliga", "Bayern Munich", "Dortmund", 1_800_000_000_000L)
        val second = SportsMatch("openligadb", "b2", "football", "Bundesliga", "Dortmund", "Bayern Munich", 1_800_000_000_000L, 2, 1, "finished")
        val merged = SportsMatchIdentity.merge(listOf(first, second))
        assertEquals(1, merged.size)
        assertEquals("openligadb", merged.single().providerId)
        assertEquals(2, merged.single().homeScore)
    }

    @Test
    fun keepsDifferentMatchDaysSeparate() {
        val first = SportsMatch("one", "1", "football", "Bundesliga", "Bayern", "Dortmund", 1_800_000_000_000L)
        val second = first.copy(providerId = "two", providerMatchId = "2", kickoffUtcMillis = 1_800_086_400_000L)
        assertEquals(2, SportsMatchIdentity.merge(listOf(first, second)).size)
    }
}
