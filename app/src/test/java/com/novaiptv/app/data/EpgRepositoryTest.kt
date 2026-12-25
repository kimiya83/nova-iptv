package com.novaiptv.app.data

import com.novaiptv.app.data.epg.EpgRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EpgRepositoryTest {

    @Test
    fun detectsNonXmlContentTypes() {
        assertTrue(EpgRepository.isNonXmlContentType("application/json"))
        assertTrue(EpgRepository.isNonXmlContentType("application/json; charset=utf-8"))
        assertTrue(EpgRepository.isNonXmlContentType("text/html; charset=utf-8"))
        assertTrue(EpgRepository.isNonXmlContentType("application/javascript"))

        assertFalse(EpgRepository.isNonXmlContentType("application/xml"))
        assertFalse(EpgRepository.isNonXmlContentType("text/xml; charset=utf-8"))
        assertFalse(EpgRepository.isNonXmlContentType("application/octet-stream"))
        assertFalse(EpgRepository.isNonXmlContentType(null))
    }

    @Test
    fun detectsJsonFirstByte() {
        assertTrue(EpgRepository.isJsonFirstByte('{'.code))
        assertTrue(EpgRepository.isJsonFirstByte('['.code))
        assertFalse(EpgRepository.isJsonFirstByte('<'.code))
        assertFalse(EpgRepository.isJsonFirstByte(-1))
    }

    @Test
    fun computeChannelsHashDetectsContentChangesWithSameSize() {
        val listA = listOf(
            Channel(name = "Channel 1", url = "http://h/1", tvgId = "ch1"),
            Channel(name = "Channel 2", url = "http://h/2", tvgId = "ch2")
        )
        val listASame = listOf(
            Channel(name = "Channel 1", url = "http://h/1", tvgId = "CH1 "),
            Channel(name = "Channel 2", url = "http://h/2", tvgId = "ch2")
        )
        val listB = listOf(
            Channel(name = "Channel 1", url = "http://h/1", tvgId = "ch1"),
            Channel(name = "Channel 3", url = "http://h/3", tvgId = "ch3")
        )

        assertEquals(EpgRepository.computeChannelsHash(listA), EpgRepository.computeChannelsHash(listASame))
        assertNotEquals(EpgRepository.computeChannelsHash(listA), EpgRepository.computeChannelsHash(listB))
        assertEquals(16, EpgRepository.computeChannelsHash(listA).length)
    }
}
