package com.novaiptv.app.data

import com.novaiptv.app.data.epg.EpgData
import com.novaiptv.app.data.epg.EpgProgram
import com.novaiptv.app.data.epg.namesLooselyMatch
import com.novaiptv.app.data.epg.normalizeChannelName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EpgModelsTest {

    @Test
    fun normalizeChannelNameStripsQualitySuffixesAndSymbols() {
        assertEquals("beinsports1", normalizeChannelName("beIN Sports 1 FHD"))
        assertEquals("beinsports1", normalizeChannelName("beIN Sports 1 HD HEVC"))
        assertEquals("skynnews", normalizeChannelName("Sky & News 4K"))
        assertEquals("varzesh3", normalizeChannelName("Varzesh 3 HD"))
    }

    @Test
    fun namesLooselyMatchChecksEqualityAndLength() {
        assertTrue(namesLooselyMatch("beinsports1", "beinsports1"))
        assertTrue(namesLooselyMatch("beinsports", "beinsports1"))
        assertFalse(namesLooselyMatch("bbc", "bbc1"))
        assertFalse(namesLooselyMatch("", "bbc1"))
    }

    @Test
    fun forChannelPicksBestFuzzyMatchByScore() {
        val longProgram = listOf(EpgProgram(1000L, 2000L, "Wrong Long Match"))
        val bestProgram = listOf(EpgProgram(1000L, 2000L, "Best Match"))
        val data = EpgData(
            programs = mapOf(
                "long_id" to longProgram,
                "best_id" to bestProgram
            ),
            // باید «beinsports1» به‌دلیل اختلاف طول کمتر از «beinsports1extrahdplus» انتخاب شود
            nameToId = linkedMapOf(
                "beinsports1extrahdplus" to "long_id",
                "beinsports1" to "best_id"
            ),
            loadedAt = 500L
        )

        val channel = Channel(name = "beIN Sports 1", url = "http://h/1")
        val resolved = data.forChannel(channel)
        assertEquals("Best Match", resolved?.firstOrNull()?.title)
    }

    @Test
    fun forChannelPrefersPrefixMatchOverMidSubstring() {
        val midProgram = listOf(EpgProgram(1000L, 2000L, "Mid Match"))
        val prefixProgram = listOf(EpgProgram(1000L, 2000L, "Prefix Match"))
        val data = EpgData(
            programs = mapOf(
                "mid_id" to midProgram,
                "prefix_id" to prefixProgram
            ),
            nameToId = linkedMapOf(
                "xxsportstv" to "mid_id",
                "sportstvextra" to "prefix_id"
            ),
            loadedAt = 500L
        )

        val channel = Channel(name = "Sports TV", url = "http://h/2")
        assertEquals("Prefix Match", data.forChannel(channel)?.firstOrNull()?.title)
    }

    @Test
    fun nowNextHandlesBoundaryConditions() {
        val p1 = EpgProgram(1000L, 2000L, "Show 1")
        val p2 = EpgProgram(2000L, 3000L, "Show 2")
        val ch = Channel(name = "Test", url = "http://h/1", tvgId = "test")
        val data = EpgData(
            programs = mapOf("test" to listOf(p1, p2)),
            nameToId = emptyMap(),
            loadedAt = 0L
        )

        // قبل از شروع اولین برنامه
        val before = data.nowNext(ch, 500L)
        assertNull(before.now)
        assertEquals(p1, before.next)

        // دقیقاً روی شروع برنامه اول
        val atStart = data.nowNext(ch, 1000L)
        assertEquals(p1, atStart.now)
        assertEquals(p2, atStart.next)

        // دقیقاً روی مرز بین دو برنامه
        val boundary = data.nowNext(ch, 2000L)
        assertEquals(p2, boundary.now)
        assertNull(boundary.next)

        // بعد از پایان آخرین برنامه
        val after = data.nowNext(ch, 3500L)
        assertNull(after.now)
        assertNull(after.next)
    }
}
