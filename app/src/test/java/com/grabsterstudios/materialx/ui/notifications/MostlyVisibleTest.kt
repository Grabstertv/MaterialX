package com.grabsterstudios.materialx.ui.notifications

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MostlyVisibleTest {
    @Test fun halfOfItCounts() {
        assertTrue(mostlyVisible(0, 100, 0, 1000))
        assertTrue(mostlyVisible(-50, 100, 0, 1000))
        assertFalse(mostlyVisible(-51, 100, 0, 1000))
        assertTrue(mostlyVisible(950, 100, 0, 1000))
        assertFalse(mostlyVisible(1000, 100, 0, 1000))
    }

    @Test fun tallerThanTheScreen() {
        assertTrue(mostlyVisible(-2000, 4000, 0, 1000))
        assertTrue(mostlyVisible(500, 4000, 0, 1000))
        assertFalse(mostlyVisible(600, 4000, 0, 1000))
    }
}
