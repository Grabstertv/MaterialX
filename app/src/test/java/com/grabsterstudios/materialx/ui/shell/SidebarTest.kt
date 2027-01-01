package com.grabsterstudios.materialx.ui.shell

import com.grabsterstudios.materialx.data.SidebarItem
import com.grabsterstudios.materialx.ui.nav.Tab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SidebarTest {
    /** One outer part: two buttons of 56dp, each with 4dp of air. */
    private val part = 120f
    private fun room(height: Float, top: Float, bottom: Float) = height - 2 * part - top - maxOf(top, bottom)
    private fun height(fit: SidebarFit, pages: Int = 11) = (fit.stay + fit.rows) * 56f + if (fit.stay in 1..<pages) 17f else 0f

    @Test fun pinnedPagesStayAndTheRestFillsTheHeight() {
        assertEquals(SidebarFit(4, 5.5f), sidebarFit(room(954f, 40f, 24f), 4, 11)) // the big Fold
        assertEquals(SidebarFit(4, 4.5f), sidebarFit(room(859f, 24f, 24f), 4, 11)) // on its side
        assertEquals(SidebarFit(4, 1.5f), sidebarFit(room(704f, 32f, 24f), 4, 11)) // a 4:3 foldable
        assertEquals(SidebarFit(4, 7f), sidebarFit(room(1555f, 24f, 56f), 4, 11)) // a tablet upright: all of them
    }

    @Test fun theAirAtBothEndsIsNeverMuch() {
        for (height in 560..1700) for (pinned in 0..11) {
            val room = room(height.toFloat(), 24f, 24f)
            val fit = sidebarFit(room, pinned, 11)
            val air = (room - height(fit)) / 2
            assertTrue("$height $pinned: $air", air >= 16f - 0.01f)
            // Unless everything is in view already.
            if (fit.stay + fit.rows < 11f) assertTrue("$height $pinned: $air", air <= 16f + 28f + 0.01f)
        }
    }

    @Test fun halfAPagePeeksOutWhenThereIsMore() {
        for (height in 560..1700 step 7) for (pinned in 0..11) {
            val fit = sidebarFit(room(height.toFloat(), 24f, 24f), pinned, 11)
            if (fit.stay + fit.rows < 11f) assertEquals(0.5f, fit.rows % 1f, 0f)
        }
    }

    @Test fun pinnedPagesOnlyScrollWhenTheyDoNotFit() {
        val fold = room(954f, 40f, 24f)
        assertEquals(8, sidebarFit(fold, 8, 11).stay)
        assertEquals(8, sidebarFit(fold, 11, 11).stay)
        assertEquals(SidebarFit(3, 0f), sidebarFit(fold, 3, 3)) // all pinned and all fit: no line, no scrolling
        assertEquals(SidebarFit(0, 3f), sidebarFit(fold, 0, 3))
        // A low split screen still shows something to scroll.
        assertTrue(sidebarFit(room(480f, 40f, 56f), 4, 11).rows >= 0.5f)
    }

    @Test fun scrollingRestsOnAPageOrAtTheEnd() {
        // 5.5 rows of 100 for 7 pages: it rests at 0, 100 and 150 (the end).
        val rests = (0 until 7).map { i -> i * 100 - SnapToPages.position(550, 100, 0, 0, i, 7) }
        assertEquals(listOf(0, 100, 150, 150, 150, 150, 150), rests)
    }

    @Test fun theOpenPageComesIntoView() {
        assertEquals(0, sidebarFirst(at = 2, first = 0, rows = 5))
        assertEquals(3, sidebarFirst(at = 7, first = 0, rows = 5)) // just far enough down
        assertEquals(1, sidebarFirst(at = 1, first = 4, rows = 5)) // and back up
    }

    @Test fun phoneAndLargeScreenEachHaveTheirOwnPages() {
        val bar = listOf(Tab.Search, Tab.Home)
        val side = listOf(SidebarItem(Tab.Lists, pinned = true), SidebarItem(Tab.Home, on = false, pinned = true), SidebarItem(Tab.Premium))
        assertEquals(listOf(Tab.Lists, Tab.Premium), shellTabs(wide = true, bar, side))
        // One that's switched off isn't counted.
        assertEquals(1, pinnedTabs(side))
        // Folded on Lists or Premium: the bar doesn't have them, back goes to its first page.
        assertEquals(bar, shellTabs(wide = false, bar, side))
        // Before the settings are read.
        assertEquals(Tab.DEFAULT_TABS, shellTabs(wide = true, null, null))
        assertEquals(Tab.DEFAULT_TABS.size, pinnedTabs(null))
    }
}
