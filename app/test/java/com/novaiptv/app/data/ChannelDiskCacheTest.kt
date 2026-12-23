package com.novaiptv.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChannelDiskCacheTest {

    private val channels = listOf(
        Channel(
            name = "شبکه ۱",
            url = "http://example.com/1",
            group = "خبر",
            variants = listOf(ChannelVariant("http://example.com/1", "HD", 2, "شبکه ۱ HD"))
        )
    )

    @Test
    fun roundTrip() {
        val data = ChannelDiskCache.encode("u", channels)
        assertEquals(channels, ChannelDiskCache.decode("u", data))
    }

    @Test
    fun otherUrlIsIgnored() {
        assertNull(ChannelDiskCache.decode("other", ChannelDiskCache.encode("u", channels)))
    }
}
