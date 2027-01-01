package com.grabsterstudios.materialx.ui.compose

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ComposerWindowTest {
    @Test fun fullScreenOnTheCoverScreenAndInLowWindows() {
        assertNull(composerWindow(411f, 960f, 40f, 24f, 0f))
        assertNull(composerWindow(960f, 411f, 24f, 24f, 0f))
        assertNotNull(composerWindow(600f, 480f, 24f, 24f, 0f))
    }

    @Test fun floatsCentredOnTheUnfoldedScreen() {
        val r = composerWindow(860f, 888f, 44f, 24f, 0f)!!
        assertEquals(640f, r.width, 0.1f)
        assertEquals(860f - r.right, r.left, 0.1f)
        assertTrue(r.height <= 888f * 0.85f + 0.1f)
        assertTrue(r.top > 44f && r.bottom < 888f - 24f)
    }

    @Test fun theKeyboardOnlyMovesItsLowerEdge() {
        val without = composerWindow(860f, 888f, 44f, 24f, 0f)!!
        val with = composerWindow(860f, 888f, 44f, 24f, 380f)!!
        assertEquals(without.top, with.top, 0f)
        assertEquals(888f - 380f - 16f, with.bottom, 0.1f)
    }

    @Test fun staysTallEnoughToWriteInUnderAHugeKeyboard() {
        val r = composerWindow(860f, 600f, 40f, 24f, 340f)!!
        assertEquals(40f, r.top, 0f)
        assertTrue(r.bottom <= 600f - 340f)
    }

    @Test fun keepsAMarginOnNarrowWideScreens() = assertEquals(16f, composerWindow(600f, 900f, 24f, 24f, 0f)!!.left, 0.1f)
}
