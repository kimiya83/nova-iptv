package com.novaiptv.app.data

import com.novaiptv.app.data.epg.EpgData
import com.novaiptv.app.data.epg.EpgProgram
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class MatchFinderTest {

    @Test
    fun matchesEnglishAndPersianSeparators() {
        val k1 = MatchFinder.matchKey("Arsenal vs Chelsea")
        val k2 = MatchFinder.matchKey("Chelsea vs. Arsenal")
        val k3 = MatchFinder.matchKey("Premier League: Arsenal - Chelsea (Live)")
        val k4 = MatchFinder.matchKey("پرسپولیس برابر استقلال")
        val k5 = MatchFinder.matchKey("پرسپولیس مقابل استقلال")

        assertNotNull(k1)
        assertEquals(k1, k2)
        assertEquals(k1, k3)
        assertNotNull(k4)
        assertEquals(k4, k5)
    }

    @Test
    fun excludedUsesWordBoundary() {
        // «news» داخل «Newcastle» نباید باعث حذف بازی شود
        assertNotNull(MatchFinder.matchKey("Newcastle vs Arsenal"))
        assertNotNull(MatchFinder.matchKey("Newcastle United - Liverpool"))

        // کلمات کاملِ حذفی همچنان باید فیلتر شوند
        assertNull(MatchFinder.matchKey("Arsenal vs Chelsea Highlights"))
        assertNull(MatchFinder.matchKey("Arsenal vs Chelsea Highlight"))
        assertNull(MatchFinder.matchKey("Arsenal vs Chelsea Replay"))
        assertNull(MatchFinder.matchKey("Sports News: Arsenal vs Chelsea"))
        assertNull(MatchFinder.matchKey("اخبار ورزش: تیم الف - تیم ب"))
        assertNull(MatchFinder.matchKey("خلاصه بازی پرسپولیس برابر استقلال"))
    }

    @Test
    fun todayGroupsSameMatchAcrossMultipleChannels() {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val now = cal.timeInMillis
        val matchStart = now + 30 * 60_000L
        val matchStop = now + 150 * 60_000L

        val ch1 = Channel(name = "Sport 1", url = "http://h/1", tvgId = "sp1")
        val ch2 = Channel(name = "Sport 2", url = "http://h/2", tvgId = "sp2")
        val data = EpgData(
            programs = mapOf(
                "sp1" to listOf(EpgProgram(matchStart, matchStop, "Arsenal vs Chelsea")),
                "sp2" to listOf(EpgProgram(matchStart + 5 * 60_000L, matchStop, "Chelsea - Arsenal"))
            ),
            nameToId = emptyMap(),
            loadedAt = now
        )

        val matches = MatchFinder.today(data, listOf(ch1, ch2), now)
        assertEquals(1, matches.size)
        assertEquals(2, matches[0].channels.size)
        assertTrue(matches[0].channels.any { it.url == "http://h/1" })
        assertTrue(matches[0].channels.any { it.url == "http://h/2" })
    }
}
