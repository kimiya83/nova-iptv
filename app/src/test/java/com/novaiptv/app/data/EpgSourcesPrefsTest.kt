package com.novaiptv.app.data

import com.novaiptv.app.data.epg.EpgSourcesPrefs
import org.junit.Assert.assertEquals
import org.junit.Test

class EpgSourcesPrefsTest {

    @Test
    fun parseInputSplitsFiltersAndDeduplicates() {
        val raw = """
            https://epg1.example.com/guide.xml,
            http://epg2.example.com/tv.xml.gz
            ftp://invalid.example.com/epg.xml
            not-a-url; https://epg1.example.com/guide.xml   https://epg3.example.com/a.xml
        """.trimIndent()

        assertEquals(
            listOf(
                "https://epg1.example.com/guide.xml",
                "http://epg2.example.com/tv.xml.gz",
                "https://epg3.example.com/a.xml"
            ),
            EpgSourcesPrefs.parseInput(raw)
        )
    }

    @Test
    fun parseInputReturnsEmptyForBlankOrInvalidText() {
        assertEquals(emptyList<String>(), EpgSourcesPrefs.parseInput("   \n\t, "))
        assertEquals(emptyList<String>(), EpgSourcesPrefs.parseInput("example.com/epg.xml"))
    }
}
