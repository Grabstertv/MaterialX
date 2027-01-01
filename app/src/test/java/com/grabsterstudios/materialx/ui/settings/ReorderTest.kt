package com.grabsterstudios.materialx.ui.settings

import com.grabsterstudios.materialx.data.SidebarItem
import com.grabsterstudios.materialx.ui.nav.Tab
import org.junit.Assert.assertEquals
import org.junit.Test

class ReorderTest {
    private val rows = Tab.SIDEBAR_ORDER
    private val even = { _: List<Tab>, i: Int -> i * 100f }

    @Test fun aRowTakesThePlaceItIsClosestTo() {
        assertEquals(2, nearestRow(rows, 2, 49f, even))
        assertEquals(3, nearestRow(rows, 2, 51f, even))
        assertEquals(1, nearestRow(rows, 2, -51f, even))
        // Far past either end it stays in the list.
        assertEquals(0, nearestRow(rows, 2, -900f, even))
        assertEquals(rows.lastIndex, nearestRow(rows, 2, 9000f, even))
    }

    @Test fun aPageCanGoAcrossTheLine() {
        val before = listOf(Tab.Home, Tab.Search, null, Tab.Lists)
        val top = { order: List<Tab?>, i: Int -> rowTop(order, i, 100f, 60f) }
        assertEquals(listOf(0f, 100f, 200f, 260f), before.indices.map { top(before, it) })
        // Search down past the line, Lists up past it: half a place is enough.
        assertEquals(1, nearestRow(before, 1, 49f, top))
        assertEquals(2, nearestRow(before, 1, 51f, top))
        assertEquals(2, nearestRow(before, 3, -31f, top))
        // And it stays there: the line is now on its other side.
        val after = listOf(Tab.Home, null, Tab.Search, Tab.Lists)
        assertEquals(2, nearestRow(after, 2, 51f - 60f, top))
    }

    @Test fun pagesAboveTheLineArePinned() {
        assertEquals(
            listOf(SidebarItem(Tab.Home, pinned = true), SidebarItem(Tab.Chat, on = false), SidebarItem(Tab.Lists)),
            sidebarItems(listOf(Tab.Home, null, Tab.Chat, Tab.Lists), listOf(Tab.Chat)),
        )
        assertEquals(true, sidebarItems(listOf(null, Tab.Home, Tab.Chat), emptyList()).none { it.pinned })
    }
}
