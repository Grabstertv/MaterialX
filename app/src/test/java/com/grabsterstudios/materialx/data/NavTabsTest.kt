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
}
