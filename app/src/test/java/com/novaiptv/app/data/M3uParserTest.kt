package com.novaiptv.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class M3uParserTest {

    @Test
    fun parsesBasicChannel() {
        val text = """
            #EXTM3U
            #EXTINF:-1 tvg-id="a" tvg-logo="http://x/l.png" group-title="News",Channel One
            http://host/1.ts
        """.trimIndent()
        val result = M3uParser.parse(text)
        assertEquals(1, result.size)
        assertEquals(
            Channel("Channel One", "http://host/1.ts", "http://x/l.png", "News", "a"),
            result[0]
        )
    }

    @Test
    fun commaInsideQuotesDoesNotSplitName() {
        val text = "#EXTINF:-1 group-title=\"A, B\",Name\nhttp://h/1"
        val result = M3uParser.parse(text)
        assertEquals("A, B", result[0].group)
        assertEquals("Name", result[0].name)
    }

    @Test
    fun keepsCommaInChannelName() {
        val result = M3uParser.parse("#EXTINF:-1 group-title=\"News\",News, Sport HD\nhttp://h/1")
        assertEquals("News, Sport HD", result[0].name)
    }

    @Test
    fun handlesBomAndExtGrp() {
        val text = "\uFEFF#EXTM3U\n#EXTINF:-1,Two\n#EXTGRP:Movies\nhttp://h/2"
        val result = M3uParser.parse(text)
        assertEquals(1, result.size)
        assertEquals("Movies", result[0].group)
    }

    @Test
    fun blankInputGivesEmptyList() {
        assertTrue(M3uParser.parse("   ").isEmpty())
    }

    @Test
    fun urlWithoutExtInfIsIgnored() {
        assertTrue(M3uParser.parse("#EXTM3U\nhttp://h/1").isEmpty())
    }
}
