package com.grabsterstudios.materialx.ui.common

import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import com.grabsterstudios.materialx.ui.nav.listOnScreen
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScrollRelayTest {
    private class Fake(val name: String, val at: Rect, val detail: Boolean = false)
    private val here = Rect(100f, 0f, 500f, 900f)
    private fun pick(vararg l: Fake) = listOnScreen(l.toList(), { it.at }, { it.detail })?.name

    @Test fun theFeedNotThePageBesideItNorTheNextTab() {
        val beside = Fake("post", Rect(500f, 0f, 900f, 900f), detail = true)
        assertEquals("feed", pick(Fake("feed", here), beside))
        assertEquals("feed", pick(Fake("feed", here), Fake("offscreen", Rect(500f, 0f, 500f, 900f))))
        assertEquals("post", pick(beside))
        assertNull(pick())
    }

    private fun target(into: MutableList<Float>) = ScrollTarget(ScrollableState { into += it; it }, detail = false)

    @Test fun aFlingStaysWithTheListItsDragPicked() = runBlocking {
        val a = mutableListOf<Float>(); val b = mutableListOf<Float>()
        var drags = 0
        var now = target(a).apply { onDrag = { drags++ } }
        val relay = ScrollRelay { now }
        relay.scroll(MutatePriority.UserInput) { scrollBy(10f) }
        now = target(b)
        relay.scroll(MutatePriority.Default) { scrollBy(5f) }
        assertEquals(listOf(10f, 5f), a)
        assertEquals(1, drags)
        relay.scroll(MutatePriority.UserInput) { scrollBy(3f) }
        assertEquals(listOf(3f), b)
    }

    @Test fun withoutAListNothingHappens() = runBlocking {
        val relay = ScrollRelay { null }
        relay.scroll(MutatePriority.UserInput) { error("nothing to scroll") }
        assertEquals(Offset.Zero, relay.onPreScroll(Offset(0f, 9f), NestedScrollSource.UserInput))
    }
}
