package com.novaiptv.app.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class BulkReorderTest {

    @Test
    fun moveUpPreservesRelativeOrder() {
        val list = listOf("a", "b", "c", "d", "e")
        assertEquals(
            listOf("a", "c", "d", "b", "e"),
            reorderSelectedItems(list, setOf("c", "d"), BulkMoveDirection.UP)
        )
    }

    @Test
    fun moveDownPreservesRelativeOrder() {
        val list = listOf("a", "b", "c", "d", "e")
        assertEquals(
            listOf("a", "d", "b", "c", "e"),
            reorderSelectedItems(list, setOf("b", "c"), BulkMoveDirection.DOWN)
        )
    }

    @Test
    fun moveTopAndBottomGroupSelectedItems() {
        val list = listOf("a", "b", "c", "d", "e")
        assertEquals(
            listOf("b", "d", "a", "c", "e"),
            reorderSelectedItems(list, setOf("b", "d"), BulkMoveDirection.TOP)
        )
        assertEquals(
            listOf("a", "c", "e", "b", "d"),
            reorderSelectedItems(list, setOf("b", "d"), BulkMoveDirection.BOTTOM)
        )
    }
}
