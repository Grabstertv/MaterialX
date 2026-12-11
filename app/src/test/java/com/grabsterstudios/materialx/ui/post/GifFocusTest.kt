package com.grabsterstudios.materialx.ui.post

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GifFocusTest {
    private val a = "a"
    private val b = "b"

    @Test fun noneOnScreen() = assertNull(pickFocus(emptyMap(), a, 100f))

    @Test fun nearestWinsWhenNothingPlays() = assertEquals(b, pickFocus(mapOf(a to 300f, b to 40f), null, 100f))

    @Test fun playingOneKeepsFocusWhenAboutAsNear() = assertEquals(a, pickFocus(mapOf(a to 120f, b to 60f), a, 100f))

    @Test fun clearlyNearerOneTakesOver() = assertEquals(b, pickFocus(mapOf(a to 400f, b to 60f), a, 100f))

    @Test fun focusMovesOnWhenPlayingOneLeaves() = assertEquals(b, pickFocus(mapOf(b to 500f), a, 100f))
}
