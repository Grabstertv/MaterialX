package com.grabsterstudios.materialx.ui.nav

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MorphSetTest {
    private val paths = mapOf("B" to listOf("P", "A", "C"), "D" to listOf("P", "A", "C", "B"))
    private fun morph(stack: List<androidx.navigation3.runtime.NavKey>, popped: androidx.navigation3.runtime.NavKey? = null) =
        morphFor(stack, popped) { paths[it] }

    @Test fun topPostMorphsBeforeAnyBackGesture() {
        // The bug: after B was popped the set still named B while you swiped back from A.
        val m = morph(listOf(HomeKey, PostKey("A")))
        assertEquals(setOf("A"), m.ids)
        assertEquals(setOf("A"), m.closing)
    }

    @Test fun replyOpenedFromItsPageLinksThePath() {
        val m = morph(listOf(HomeKey, PostKey("A"), PostKey("B")))
        assertEquals(setOf("B", "A"), m.ids)
        assertEquals(setOf("P", "C"), m.moving)
        assertEquals(setOf("B"), m.closing)
    }

    @Test fun poppingAReplyMorphsBackIntoItsRow() {
        val m = morph(listOf(HomeKey, PostKey("A")), popped = PostKey("B"))
        assertEquals(setOf("B", "A"), m.ids)
        assertEquals(setOf("P", "C"), m.moving)
        // A back gesture from A can start while B is still the last pop: A may close too.
        assertEquals(setOf("B", "A"), m.closing)
    }

    @Test fun withNothingPoppedTheTopIsReadyForFeed() {
        val m = morph(listOf(HomeKey, PostKey("A")))
        assertTrue(m.moving.isEmpty())
        assertEquals(setOf("A"), m.closing)
    }

    @Test fun depthChipJumpLinksToThePathPost() {
        val m = morph(listOf(HomeKey, PostKey("A")), popped = PostKey("D"))
        assertEquals(setOf("D", "A"), m.ids)
        assertEquals(setOf("P", "C", "B"), m.moving)
    }

    @Test fun replyOpenedFromElsewhereHasNoLinks() {
        val m = morph(listOf(HomeKey, PostKey("B")))
        assertEquals(setOf("B"), m.ids)
        assertTrue(m.moving.isEmpty())
    }

    @Test fun profileOnTopMorphsNothing() {
        val m = morph(listOf(HomeKey, PostKey("A"), ProfileKey("x")))
        assertTrue(m.ids.isEmpty())
    }

    @Test fun postRunCountsTrailingPostPages() {
        assertEquals(3 to 1, postRun(listOf(HomeKey, PostKey("A"), PostKey("B"), PostKey("C"))))
        assertEquals(1 to 3, postRun(listOf(HomeKey, PostKey("A"), ProfileKey("x"), PostKey("C"))))
    }
}
