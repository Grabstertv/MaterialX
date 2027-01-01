package com.grabsterstudios.materialx.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SideColumnTest {
    @Test fun hiddenUntilAskedFor() = assertFalse(sideColumnShown(null))

    @Test fun yourOwnChoiceStays() {
        assertTrue(sideColumnShown(true))
        assertFalse(sideColumnShown(false))
    }
}
