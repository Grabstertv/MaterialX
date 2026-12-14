package com.grabsterstudios.materialx.ui

import com.grabsterstudios.materialx.ui.web.XPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class XPaletteTest {
    private val roles = XPalette.Roles(
        surface = 0xFF101010.toInt(), surfaceContainerLow = 0xFF151515.toInt(), surfaceContainer = 0xFF1A1A1A.toInt(),
        surfaceContainerHigh = 0xFF202020.toInt(), onSurface = 0xFFEEEEEE.toInt(), onSurfaceVariant = 0xFFCCCCCC.toInt(),
        outlineVariant = 0xFF444444.toInt(), primary = 0xFFAACCFF.toInt(), primaryContainer = 0xFF003366.toInt(),
    )

    @Test fun darkMapsXsLightsOutPalette() {
        val e = XPalette.entries(roles, dark = true).associateBy { it.from }
        assertEquals(roles.surface, e.getValue("0,0,0").bg)
        assertTrue(e.getValue("0,0,0").solidOnly) // shadows and scrims keep their black
        assertEquals(roles.onSurface, e.getValue("231,233,234").fg)
        assertEquals(roles.onSurfaceVariant, e.getValue("113,118,123").fg)
        assertEquals(roles.outlineVariant, e.getValue("47,51,54").fg)
        // Blue: links take primary, buttons a container their white label reads on.
        assertEquals(roles.primary, e.getValue("29,155,240").fg)
        assertEquals(roles.primaryContainer, e.getValue("29,155,240").bg)
    }

    @Test fun lightMapsXsDefaultPalette() {
        val e = XPalette.entries(roles, dark = false).associateBy { it.from }
        assertEquals(roles.surface, e.getValue("255,255,255").bg)
        assertEquals(roles.onSurface, e.getValue("15,20,25").fg)
        assertEquals(roles.onSurfaceVariant, e.getValue("83,100,113").fg)
        assertEquals(roles.outlineVariant, e.getValue("239,243,244").fg)
        assertEquals(roles.primary, e.getValue("29,155,240").bg)
        assertFalse("47,51,54" in e)
    }

    @Test fun jsonCarriesBothTonesPerColour() {
        val json = XPalette.json(XPalette.entries(roles, dark = true))
        assertTrue(json, json.contains("\"231,233,234\":[\"238,238,238\",\"238,238,238\",false]"))
        assertTrue(json, json.contains("\"29,155,240\":[\"170,204,255\",\"0,51,102\",false]"))
    }

    @Test fun eachSourceColourOnce() {
        listOf(true, false).forEach { dark ->
            val from = XPalette.entries(roles, dark).map { it.from }
            assertEquals(from.size, from.toSet().size)
        }
    }
}
