package com.novaiptv.app.ui.sports

import com.novaiptv.app.data.Channel
import com.novaiptv.app.data.ChannelVariant
import com.novaiptv.app.data.user.SavedChannel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SportsCategoryClassifierTest {

    @Test
    fun classifiesEnglishAndPersianSportsCategories() {
        assertEquals(
            SportsCategory.FOOTBALL,
            SportsCategoryClassifier.classify(Channel("beIN Sports Premier League", "u1", group = "Sports"))
        )
        assertEquals(
            SportsCategory.FOOTBALL,
            SportsCategoryClassifier.classify(Channel("فوتبال ۱", "u2", group = "ورزش"))
        )
        assertEquals(
            SportsCategory.BASKETBALL,
            SportsCategoryClassifier.classify(Channel("NBA TV HD", "u3", group = "Sports"))
        )
        assertEquals(
            SportsCategory.TENNIS,
            SportsCategoryClassifier.classify(Channel("تنیس زنده ATP", "u4", group = "ورزش"))
        )
        assertEquals(
            SportsCategory.OTHER,
            SportsCategoryClassifier.classify(Channel("UFC Fight Pass", "u5", group = "Combat"))
        )
    }

    @Test
    fun extractsQualityBadgeFromVariantsOrName() {
        val merged = Channel(
            name = "beIN Sports 1",
            url = "u1",
            variants = listOf(
                ChannelVariant("u1", "FHD", 3, "beIN Sports 1 FHD"),
                ChannelVariant("u2", "HD", 2, "beIN Sports 1 HD")
            )
        )
        assertEquals("FHD", SportsCategoryClassifier.qualityBadgeFor(merged))
        assertEquals("4K", SportsCategoryClassifier.qualityBadgeFor(Channel("Sky Sports 4K", "u3")))
        assertEquals("HD", SportsCategoryClassifier.qualityBadgeFor(Channel("Eurosport HD", "u4")))
        assertEquals("SD", SportsCategoryClassifier.qualityBadgeFor(Channel("Sport 1 SD", "u5")))
        assertNull(SportsCategoryClassifier.qualityBadgeFor(Channel("Varzesh", "u6")))
    }

    @Test
    fun matchesFavoritesAndHistoryWithoutDuplicates() {
        val sports = listOf(
            Channel("beIN 1", "u1", variants = listOf(ChannelVariant("u1_hd", "HD", 2, "beIN 1 HD"))),
            Channel("ESPN", "u2")
        )
        val saved = listOf(
            SavedChannel("p1", "beIN 1 HD", "u1_hd"),
            SavedChannel("p1", "beIN 1", "u1"),
            SavedChannel("p2", "ESPN", "u2")
        )
        val matched = SportsCategoryClassifier.filterMatchingSaved(saved, sports, "p1")
        assertEquals(listOf("u1"), matched.map { it.url })
    }
}
