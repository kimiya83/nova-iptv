package com.novaiptv.app.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class BulkReorderTest {

    @Test
    fun moveUpPreservesSelectionOrder() {
        val list = listOf("a", "b", "c", "d", "e")
        assertEquals(
            listOf("a", "c", "d", "b", "e"),
            reorderSelectedItems(list, listOf("c", "d"), BulkMoveDirection.UP)
        )
        assertEquals(
            listOf("a", "d", "c", "b", "e"),
            reorderSelectedItems(list, listOf("d", "c"), BulkMoveDirection.UP)
        )
    }

    @Test
    fun moveDownPreservesSelectionOrder() {
        val list = listOf("a", "b", "c", "d", "e")
        assertEquals(
            listOf("a", "d", "b", "c", "e"),
            reorderSelectedItems(list, listOf("b", "c"), BulkMoveDirection.DOWN)
        )
    }

    @Test
    fun moveTopAndBottomGroupSelectedItemsInCheckOrder() {
        val list = listOf("a", "b", "c", "d", "e")
        assertEquals(
            listOf("d", "b", "a", "c", "e"),
            reorderSelectedItems(list, listOf("d", "b"), BulkMoveDirection.TOP)
        )
        assertEquals(
            listOf("a", "c", "e", "d", "b"),
            reorderSelectedItems(list, listOf("d", "b"), BulkMoveDirection.BOTTOM)
        )
    }
}
