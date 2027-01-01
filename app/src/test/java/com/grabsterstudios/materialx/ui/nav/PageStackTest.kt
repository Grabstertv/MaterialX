package com.grabsterstudios.materialx.ui.nav

import androidx.navigation3.runtime.NavKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PageStackTest {
    private fun stack(vararg keys: NavKey) = mutableListOf(*keys)

    @Test fun settingsOpensWithItsFirstPageBeside() {
        val s = stack(HomeKey).apply { openPage(AppSettingsKey, twoPane = true) }
        assertEquals(listOf(HomeKey, AppSettingsKey, AppearanceKey), s)
        assertEquals(AppearanceKey, s.settingBeside(true))
    }

    @Test fun onAPhoneItOpensAlone() {
        val s = stack(HomeKey).apply { openPage(AppSettingsKey, twoPane = false); openPage(FeedSettingsKey, twoPane = false) }
        assertEquals(listOf(HomeKey, AppSettingsKey, FeedSettingsKey), s)
        assertNull(s.settingBeside(false))
        s.leavePage(twoPane = false)
        assertEquals(listOf(HomeKey, AppSettingsKey), s)
    }

    @Test fun pickingAnotherSettingSwapsIt() {
        val s = stack(HomeKey, AppSettingsKey, AppearanceKey)
        s.openPage(FeedSettingsKey, twoPane = true)
        assertEquals(listOf(HomeKey, AppSettingsKey, FeedSettingsKey), s)
        s.openPage(FeedSettingsKey, twoPane = true)
        assertEquals(listOf(HomeKey, AppSettingsKey, FeedSettingsKey), s)
    }

    @Test fun backLeavesSettingsInOneStep() {
        val s = stack(HomeKey, AppSettingsKey, FeedSettingsKey).apply { leavePage(twoPane = true) }
        assertEquals(listOf<NavKey>(HomeKey), s)
    }

    @Test fun aPageOpenedFromASettingGoesBackToIt() {
        val s = stack(HomeKey, AppSettingsKey, AccountsKey, ProfileKey("x"))
        assertNull(s.settingBeside(true))
        s.leavePage(twoPane = true)
        assertEquals(listOf(HomeKey, AppSettingsKey, AccountsKey), s)
    }

    @Test fun aSettingOpenedFromElsewhereStacksAndGoesBackThere() {
        val s = stack(HomeKey, PostKey("1", inList = true)).apply { openPage(ZeroSlopKey, twoPane = true) }
        assertEquals(3, s.size)
        s.leavePage(twoPane = true)
        assertEquals(2, s.size)
    }

    @Test fun postsFromAFeedSwap() {
        val s = stack(HomeKey, PostKey("1", inList = true)).apply { openPage(PostKey("2", inList = true), twoPane = true) }
        assertEquals(listOf(HomeKey, PostKey("2", inList = true)), s)
    }

    @Test fun repliesStack() {
        val s = stack(HomeKey, PostKey("1", inList = true)).apply { openPage(PostKey("2"), twoPane = true) }
        assertEquals(3, s.size)
    }

    @Test fun spacesSwap() {
        val s = stack(HomeKey, SpacesKey, SpaceKey("a")).apply { openPage(SpaceKey("b"), twoPane = true) }
        assertEquals(listOf(HomeKey, SpacesKey, SpaceKey("b")), s)
    }

    @Test fun theLastPageStays() {
        val s = stack(HomeKey).apply { leavePage(twoPane = true) }
        assertEquals(listOf<NavKey>(HomeKey), s)
    }
}
