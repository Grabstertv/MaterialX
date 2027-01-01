package com.grabsterstudios.materialx.data

import com.grabsterstudios.materialx.ui.nav.Tab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class NavTabsTest {
    @Test fun defaultsLeaveGrokOut() {
        val tabs = SettingsRepository.parseTabs(null)
        assertEquals(Tab.DEFAULT_TABS, tabs)
        assertFalse(Tab.Grok in tabs)
    }

    @Test fun keepsOrderDropsUnknownAndDuplicates() {
        assertEquals(listOf(Tab.Search, Tab.Home, Tab.Communities), SettingsRepository.parseTabs("Search,Bogus,Home,Home,Communities"))
    }

    @Test fun tooFewFallsBackAndTooManyIsCapped() {
        assertEquals(Tab.DEFAULT_TABS, SettingsRepository.parseTabs("Home"))
        assertEquals(Tab.MAX_TABS, SettingsRepository.parseTabs(Tab.entries.joinToString(",") { it.name }).size)
    }

    @Test fun theBarNeverGetsASidebarPage() {
        assertEquals(listOf(Tab.Home, Tab.Grok), SettingsRepository.parseTabs("Home,Spaces,Premium,Grok"))
    }

    @Test fun theSidebarStartsWithTheBar() {
        assertEquals(Tab.entries.toSet(), Tab.SIDEBAR_ORDER.toSet())
        val items = SettingsRepository.parseSidebar(null, listOf(Tab.Search, Tab.Bookmarks))
        assertEquals(
            listOf(Tab.Search, Tab.Bookmarks, Tab.Home, Tab.Notifications, Tab.Chat, Tab.Profile, Tab.Lists, Tab.Communities, Tab.Spaces, Tab.Grok, Tab.Premium),
            items.map { it.tab },
        )
        assertEquals(true, items.all { it.on })
        // The bar's own pages are the pinned ones.
        assertEquals(listOf(Tab.Search, Tab.Bookmarks), items.filter { it.pinned }.map { it.tab })
    }

    @Test fun theSidebarKeepsItsOwnOrderAndWhatIsOff() {
        val items = SettingsRepository.parseSidebar("Lists,-Home,Bogus|Lists,Chat", Tab.DEFAULT_TABS)
        assertEquals(listOf(SidebarItem(Tab.Lists, pinned = true), SidebarItem(Tab.Home, false, true), SidebarItem(Tab.Chat)), items.take(3))
        // Pages it doesn't know yet go to the end, switched on, and none is missing.
        assertEquals(Tab.entries.size, items.size)
        assertEquals(true, items.drop(3).all { it.on && !it.pinned })
    }

    @Test fun whatIsSavedOfTheSidebarComesBack() {
        val items = Tab.SIDEBAR_ORDER.reversed().mapIndexed { i, t -> SidebarItem(t, on = i % 3 != 0, pinned = i < 4) }
        assertEquals(items, SettingsRepository.parseSidebar(SettingsRepository.sidebarText(items), Tab.DEFAULT_TABS))
        for (all in listOf(true, false)) {
            val same = items.map { it.copy(pinned = all) }
            assertEquals(same, SettingsRepository.parseSidebar(SettingsRepository.sidebarText(same), Tab.DEFAULT_TABS))
        }
    }

    @Test fun aSidebarWithTooLittleLeftStartsOver() {
        assertEquals(SettingsRepository.parseSidebar(null, Tab.DEFAULT_TABS), SettingsRepository.parseSidebar("-Home,Lists", Tab.DEFAULT_TABS))
    }
}
