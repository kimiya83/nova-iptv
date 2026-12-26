package com.novaiptv.app.ui.sports

import com.novaiptv.app.data.Channel
import com.novaiptv.app.data.PlaylistEdits
import com.novaiptv.app.player.PlayerBackend
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SportsManageLogicTest {

    private fun ch(name: String, url: String, group: String = "Sports") =
        Channel(name = name, url = url, group = group)

    @Test
    fun invertSelectionFlipsCheckedItems() {
        val all = listOf("a", "b", "c", "d")
        assertEquals(
            listOf("b", "d"),
            SportsManageLogic.invertSelection(all, listOf("c", "a"))
        )
    }

    @Test
    fun categoryAndChannelSelectionDeduplicatesAndFocusedCategoryWins() {
        val all = listOf(
            ch("Football 1", "f1"),
            ch("Football 2", "f2"),
            ch("NBA TV", "b1"),
            ch("Tennis TV", "t1")
        )
        val state = SportsManageState()

        // انتخاب هم‌زمان دسته فوتبال + کانال داخل آن + تنیس -> بدون تکرار
        val combined = SportsManageLogic.resolveTargetChannels(
            selectedOrderedUrls = listOf("f2", "t1", "f1"),
            selectedOrderedCategoryIds = listOf(SportsCategory.FOOTBALL.id),
            allSportsChannels = all,
            state = state,
            focusedCategory = null
        )
        assertEquals(listOf("f1", "f2", "t1"), combined.map { it.url })

        // داخل دسته فوتبال با انتخاب مشخص کانال -> فقط انتخاب کانال ملاک است
        val focused = SportsManageLogic.resolveTargetChannels(
            selectedOrderedUrls = listOf("f2"),
            selectedOrderedCategoryIds = listOf(SportsCategory.FOOTBALL.id, SportsCategory.BASKETBALL.id),
            allSportsChannels = all,
            state = state,
            focusedCategory = SportsCategory.FOOTBALL
        )
        assertEquals(listOf("f2"), focused.map { it.url })
    }

    @Test
    fun realMoveSupportsStartEndBeforeAfterWithoutDuplicates() {
        val all = listOf(
            ch("Football 1", "f1"),
            ch("Football 2", "f2"),
            ch("NBA 1", "b1"),
            ch("NBA 2", "b2"),
            ch("NBA 3", "b3")
        )
        val initial = SportsManageState()

        // انتقال واقعی f2 سپس f1 به ابتدای بسکتبال -> حذف از فوتبال، قرارگیری [f2, f1] در ابتدای بسکتبال
        val atStart = SportsManageLogic.moveChannelsToCategory(
            state = initial,
            allSportsChannels = all,
            movedUrlsInSelectionOrder = listOf("f2", "f1"),
            targetCategory = SportsCategory.BASKETBALL,
            placement = SportsMovePlacement.START
        )
        assertTrue(SportsCategoryClassifier.channelsForCategory(all, SportsCategory.FOOTBALL, atStart).isEmpty())
        assertEquals(
            listOf("f2", "f1", "b1", "b2", "b3"),
            SportsCategoryClassifier.channelsForCategory(all, SportsCategory.BASKETBALL, atStart).map { it.url }
        )

        // قرارگیری قبل از b2
        val beforeB2 = SportsManageLogic.moveChannelsToCategory(
            state = initial,
            allSportsChannels = all,
            movedUrlsInSelectionOrder = listOf("f1", "f2"),
            targetCategory = SportsCategory.BASKETBALL,
            placement = SportsMovePlacement.BEFORE,
            anchorUrl = "b2"
        )
        assertEquals(
            listOf("b1", "f1", "f2", "b2", "b3"),
            SportsCategoryClassifier.channelsForCategory(all, SportsCategory.BASKETBALL, beforeB2).map { it.url }
        )

        // قرارگیری بعد از b1
        val afterB1 = SportsManageLogic.moveChannelsToCategory(
            state = initial,
            allSportsChannels = all,
            movedUrlsInSelectionOrder = listOf("f2", "f1"),
            targetCategory = SportsCategory.BASKETBALL,
            placement = SportsMovePlacement.AFTER,
            anchorUrl = "b1"
        )
        assertEquals(
            listOf("b1", "f2", "f1", "b2", "b3"),
            SportsCategoryClassifier.channelsForCategory(all, SportsCategory.BASKETBALL, afterB1).map { it.url }
        )

        // انتهای دسته
        val atEnd = SportsManageLogic.moveChannelsToCategory(
            state = initial,
            allSportsChannels = all,
            movedUrlsInSelectionOrder = listOf("f2", "f1"),
            targetCategory = SportsCategory.BASKETBALL,
            placement = SportsMovePlacement.END
        )
        assertEquals(
            listOf("b1", "b2", "b3", "f2", "f1"),
            SportsCategoryClassifier.channelsForCategory(all, SportsCategory.BASKETBALL, atEnd).map { it.url }
        )
    }

    @Test
    fun manualReorderOverridesPreviousOrderAndSurvivesRefresh() {
        val initial = listOf(
            ch("Football 1", "f1"),
            ch("Football 2", "f2"),
            ch("Football 3", "f3")
        )
        val reordered = SportsManageLogic.reorderChannelsInCategory(
            state = SportsManageState(),
            allSportsChannels = initial,
            category = SportsCategory.FOOTBALL,
            selectedOrderedUrls = listOf("f3"),
            direction = SportsReorderDirection.TOP
        )

        // پس از Refresh و اضافه شدن کانال جدید f4، ترتیب دستی f3 همچنان بالاتر است
        val refreshed = listOf(
            ch("Football New", "f4"),
            ch("Football 1", "f1"),
            ch("Football 2", "f2"),
            ch("Football 3", "f3")
        )
        val result = SportsCategoryClassifier.channelsForCategory(refreshed, SportsCategory.FOOTBALL, reordered)
        assertEquals(listOf("f3", "f1", "f2", "f4"), result.map { it.url })
    }

    @Test
    fun removeFromCategoryDoesNotDeleteFromPlaylist() {
        val all = listOf(
            ch("Football 1", "f1"),
            ch("Football 2", "f2")
        )
        val state = SportsManageLogic.removeFromCategory(
            state = SportsManageState(),
            category = SportsCategory.FOOTBALL,
            urls = listOf("f1")
        )
        assertEquals(
            listOf("f2"),
            SportsCategoryClassifier.channelsForCategory(all, SportsCategory.FOOTBALL, state).map { it.url }
        )
        // در ALL همچنان موجود است
        assertEquals(
            listOf("f1", "f2"),
            SportsCategoryClassifier.channelsForCategory(all, SportsCategory.ALL, state).map { it.url }
        )
    }

    @Test
    fun enginePriorityChannelOverCategoryOverSportsDefaultOverAppDefault() {
        val footballCh = ch("Football 1", "f1")
        val footballCh2 = ch("Football 2", "f2")
        val nbaCh = ch("NBA TV", "b1")
        val tennisCh = ch("Tennis TV", "t1")

        val edits = PlaylistEdits(
            engineByUrl = mapOf("f1" to PlayerBackend.VLC_SW.name)
        )
        val sportsState = SportsManageState(
            engineByCategory = mapOf(SportsCategory.FOOTBALL.id to PlayerBackend.VLC_HW.name),
            defaultEngine = PlayerBackend.EXO.name
        )
        val appDefault = PlayerBackend.VLC_HW_TEXTURE

        assertEquals(PlayerBackend.VLC_SW, SportsManageLogic.resolveEffectiveEngine(footballCh, edits, sportsState, appDefault))
        assertEquals(PlayerBackend.VLC_HW, SportsManageLogic.resolveEffectiveEngine(footballCh2, edits, sportsState, appDefault))
        assertEquals(PlayerBackend.EXO, SportsManageLogic.resolveEffectiveEngine(nbaCh, edits, sportsState, appDefault))
        assertEquals(
            PlayerBackend.VLC_HW_TEXTURE,
            SportsManageLogic.resolveEffectiveEngine(tennisCh, edits, SportsManageState(), appDefault)
        )

        assertEquals(
            1,
            SportsManageLogic.countChannelEngineOverrides(
                listOf(SportsCategory.FOOTBALL),
                listOf(footballCh, footballCh2, nbaCh),
                sportsState,
                edits
            )
        )
        assertFalse(sportsState.engineByCategory.isEmpty())
    }
}
