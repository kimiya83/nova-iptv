package com.novaiptv.app.data

import com.novaiptv.app.data.epg.XmltvParser
import org.junit.Assert.assertEquals
import org.junit.Test

class XmltvParserTest {

    @Test
    fun parsesUtcTimestamp() {
        // 1970-01-01 00:00:00 UTC = 0 ms
        assertEquals(0L, XmltvParser.parseXmltvTime("19700101000000 +0000"))
        assertEquals(3_600_000L, XmltvParser.parseXmltvTime("19700101010000"))
    }

    @Test
    fun parsesPositiveAndNegativeOffsets() {
        // 2026-12-20 08:00:00 +0330 == 2026-12-20 04:30:00 UTC
        val utcRef = XmltvParser.parseXmltvTime("20261220043000 +0000")
        assertEquals(utcRef, XmltvParser.parseXmltvTime("20261220080000 +0330"))

        // 2026-12-19 23:30:00 -0500 == 2026-12-20 04:30:00 UTC
        assertEquals(utcRef, XmltvParser.parseXmltvTime("20261219233000 -0500"))
    }

    @Test
    fun parsesLeapYearAndDateOnly() {
        val feb28 = XmltvParser.parseXmltvTime("20240228000000 +0000")
        val feb29 = XmltvParser.parseXmltvTime("20240229000000 +0000")
        val mar01 = XmltvParser.parseXmltvTime("20240301000000 +0000")
        val dayMs = 86_400_000L

        assertEquals(dayMs, feb29 - feb28)
        assertEquals(dayMs, mar01 - feb29)
        // تاریخ تنها بدون ساعت
        assertEquals(mar01, XmltvParser.parseXmltvTime("20240301"))
    }

    @Test
    fun rejectsInvalidOrEmptyStrings() {
        assertEquals(0L, XmltvParser.parseXmltvTime(null))
        assertEquals(0L, XmltvParser.parseXmltvTime(""))
        assertEquals(0L, XmltvParser.parseXmltvTime("202612"))
        assertEquals(0L, XmltvParser.parseXmltvTime("19691231235959 +0000"))
        assertEquals(0L, XmltvParser.parseXmltvTime("20261301000000 +0000"))
        assertEquals(0L, XmltvParser.parseXmltvTime("20261200000000 +0000"))
    }
}
