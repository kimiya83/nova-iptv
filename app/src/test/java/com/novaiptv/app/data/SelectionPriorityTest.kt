package com.novaiptv.app.data

import com.novaiptv.app.player.PlayerBackend
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SelectionPriorityTest {

    private fun ch(name: String, url: String, group: String) =
        Channel(name = name, url = url, group = group)

    @Test
    fun checkOrderIsPreservedWhenTogglingAndRechecking() {
        var selected = emptyList<String>()
        selected = SelectionPriority.toggleOrdered(selected, "A")
        selected = SelectionPriority.toggleOrdered(selected, "B")
        selected = SelectionPriority.toggleOrdered(selected, "C")
        assertEquals(listOf("A", "B", "C"), selected)

        // برداشتن و دوباره تیک‌زدن B آن را به انتهای اولویت می‌برد و اولویت A و C را عوض نمی‌کند
        selected = SelectionPriority.toggleOrdered(selected, "B")
        selected = SelectionPriority.toggleOrdered(selected, "B")
        assertEquals(listOf("A", "C", "B"), selected)
    }

    @Test
    fun moveToDestinationKeepsExactCheckOrderAtTop() {
        val existing = listOf("X", "Y", "Z")
        val moved = listOf("A", "B", "C")
        assertEquals(
            listOf("A", "B", "C", "X", "Y", "Z"),
            SelectionPriority.mergeIntoDestination(existing, moved, placeAtTop = true)
        )

        // حرکت بعدی کاربر روی یک مورد (A به بالا) بر ترتیب قبلی غلبه می‌کند
        val afterManual = SelectionPriority.reorderBySelectionOrder(
            allKeys = listOf("C", "B", "A", "X"),
            selectedOrderedKeys = listOf("A"),
            direction = PriorityMoveDirection.TOP
        )
        assertEquals(listOf("A", "C", "B", "X"), afterManual)
    }

    @Test
    fun selectAllPreservesPriorChecksFirst() {
        val current = listOf("C", "A")
        val all = listOf("A", "B", "C", "D")
        assertEquals(
            listOf("C", "A", "B", "D"),
            SelectionPriority.selectAllPreservingOrder(current, all)
        )
    }

    @Test
    fun categoryAndChannelSelectionDeduplicatesWithoutDuplicates() {
        val all = listOf(
            ch("S1", "u1", "Sports"),
            ch("S2", "u2", "Sports"),
            ch("N1", "u3", "News"),
            ch("M1", "u4", "Movies")
        )
        val expanded = SelectionPriority.expandSelectedChannels(
            selectedOrderedUrls = listOf("u2", "u4", "u1"),
            selectedOrderedGroups = listOf("Sports"),
            allChannels = all,
            focusedGroup = null
        )
        assertEquals(listOf("u1", "u2", "u4"), expanded.map { it.url })
    }

    @Test
    fun focusedCategoryChannelSelectionGovernsInsideCategory() {
        val all = listOf(
            ch("S1", "u1", "Sports"),
            ch("S2", "u2", "Sports"),
            ch("N1", "u3", "News")
        )
        val expanded = SelectionPriority.expandSelectedChannels(
            selectedOrderedUrls = listOf("u2"),
            selectedOrderedGroups = listOf("Sports", "News"),
            allChannels = all,
            focusedGroup = "Sports"
        )
        assertEquals(listOf("u2"), expanded.map { it.url })
    }

    @Test
    fun playlistEditsPlacesManuallyOrderedChannelsBeforeNewPlaylistChannels() {
        val refreshed = listOf(
            ch("New1", "new1", "Sports"),
            ch("Old1", "old1", "Sports"),
            ch("Old2", "old2", "Sports"),
            ch("New2", "new2", "Sports")
        )
        val edits = PlaylistEdits(
            channelOrder = mapOf("Sports" to listOf("old2", "old1"))
        )
        val result = edits.applyTo(refreshed).map { it.url }
        assertEquals(listOf("old2", "old1", "new1", "new2"), result)
    }

    @Test
    fun enginePriorityEnforcesChannelOverCategoryOverDefault() {
        val edits = PlaylistEdits(
            engineByGroup = mapOf("Sports" to PlayerBackend.VLC_SW.name),
            engineByUrl = mapOf("u1" to PlayerBackend.EXO.name)
        )
        assertEquals(
            PlayerBackend.EXO,
            SelectionPriority.resolveEffectiveEngine("u1", "Sports", edits, PlayerBackend.VLC_HW)
        )
        assertEquals(
            PlayerBackend.VLC_SW,
            SelectionPriority.resolveEffectiveEngine("u2", "Sports", edits, PlayerBackend.VLC_HW)
        )
        assertEquals(
            PlayerBackend.VLC_HW,
            SelectionPriority.resolveEffectiveEngine("u3", "News", edits, PlayerBackend.VLC_HW)
        )
    }

    @Test
    fun categoryEngineChangeProtectsChannelOverridesUnlessConfirmed() {
        val all = listOf(
            ch("S1", "u1", "Sports"),
            ch("S2", "u2", "Sports"),
            ch("N1", "u3", "News")
        )
        val initial = PlaylistEdits(
            engineByUrl = mapOf("u1" to PlayerBackend.VLC_HW.name)
        )
        assertEquals(1, SelectionPriority.countChannelEngineOverrides(listOf("Sports"), all, initial))

        // بدون تأیید بازنویسی: تنظیم اختصاصی کانال دست‌نخورده می‌ماند
        val kept = SelectionPriority.applyCategoryEngine(
            edits = initial,
            groups = listOf("Sports"),
            allChannels = all,
            picked = PlayerBackend.VLC_SW,
            overwriteChannelOverrides = false
        )
        assertEquals(PlayerBackend.VLC_SW.name, kept.engineByGroup["Sports"])
        assertEquals(PlayerBackend.VLC_HW.name, kept.engineByUrl["u1"])
        assertNull(kept.engineByUrl["u2"])

        // با تأیید بازنویسی: همه کانال‌های دسته به موتور جدید تغییر می‌کنند
        val replaced = SelectionPriority.applyCategoryEngine(
            edits = initial,
            groups = listOf("Sports"),
            allChannels = all,
            picked = PlayerBackend.VLC_SW,
            overwriteChannelOverrides = true
        )
        assertEquals(PlayerBackend.VLC_SW.name, replaced.engineByGroup["Sports"])
        assertEquals(PlayerBackend.VLC_SW.name, replaced.engineByUrl["u1"])
        assertEquals(PlayerBackend.VLC_SW.name, replaced.engineByUrl["u2"])
        assertNull(replaced.engineByUrl["u3"])
    }
}
