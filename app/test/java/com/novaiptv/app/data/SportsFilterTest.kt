package com.novaiptv.app.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SportsFilterTest {

    private fun ch(name: String, group: String = "") = Channel(name, "http://h/1", group = group)

    @Test
    fun detectsSportsChannels() {
        assertTrue(SportsFilter.isSports(ch("beIN Sports 1")))
        assertTrue(SportsFilter.isSports(ch("Sky Sports News")))
        assertTrue(SportsFilter.isSports(ch("ورزش ۳")))
        assertTrue(SportsFilter.isSports(ch("Channel 5", group = "Football")))
    }

    @Test
    fun ignoresNonSportsChannels() {
        assertFalse(SportsFilter.isSports(ch("beIN Movies")))
        assertFalse(SportsFilter.isSports(ch("CNN", group = "News")))
        assertFalse(SportsFilter.isSports(ch("")))
    }
}
