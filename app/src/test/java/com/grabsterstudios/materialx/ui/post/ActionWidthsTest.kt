package com.grabsterstudios.materialx.ui.post

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ActionWidthsTest {
    private fun fills(total: Float, w: List<Float>) = assertEquals(total, w.sum() + 4f * (w.size - 1), 0.01f)

    @Test fun allTheSameWhenTheyFit() {
        val w = actionWidths(334f, 4f, listOf(58f, 60f, 62f, 40f, 40f))
        assertEquals(1, w.map { it.toInt() }.distinct().size)
        fills(334f, w)
    }

    @Test fun othersGiveRoomToALongNumber() {
        val w = actionWidths(316f, 4f, listOf(50f, 80f, 62f, 40f, 40f))
        assertEquals(80f, w[1], 0.01f)
        assertEquals(62f, w[2], 0.01f)
        assertEquals(w[3], w[4], 0.01f)
        assertEquals(w[0], w[4], 0.01f)
        fills(316f, w)
    }

    @Test fun tooNarrowShrinksThemAlike() {
        val w = actionWidths(216f, 4f, listOf(80f, 80f, 80f, 40f, 40f))
        assertEquals(50f, w[3], 25f)
        assertTrue(w[0] > w[4])
        fills(216f, w)
    }

    @Test fun aTightRowGivesUpSpareRoomFirst() {
        val least = listOf(52f, 46f, 54f)
        val w = actionWidths(176f, 4f, listOf(65f, 57f, 67f), least)
        fills(176f, w)
        w.zip(least).forEach { (got, min) -> assertTrue(got >= min) }
    }

    /** Room for the three numbers in a reply lined up with its text, on a column [dp] wide (D102). */
    private fun replyRoom(dp: Float, depth: Int = 0) = dp - 16f - 64f - 16f - 16f * depth - 2 * 44f

    /** The least a button with a number this wide (dp) can do with; 0: no number. */
    private fun least(vararg numbers: Float) = numbers.map { if (it == 0f) 32f else it * 0.8f + 33f }

    @Test fun numbersLineUpWithTheText() {
        assertTrue(actionsFit(replyRoom(360f), 4f, least(24f, 16f, 27f))) // 130 · 49 · 5.2K
        assertTrue(actionsFit(replyRoom(411f), 4f, least(33f, 33f, 33f))) // three like 324K
        assertTrue(actionsFit(replyRoom(411f, depth = 3), 4f, least(24f, 24f, 27f)))
        assertTrue(actionsFit(replyRoom(360f, depth = 3), 4f, least(8f, 0f, 8f)))
    }

    @Test fun longNumbersInANarrowBranchDoNot() {
        assertEquals(false, actionsFit(replyRoom(360f, depth = 3), 4f, least(24f, 24f, 24f)))
    }

    @Test fun nothing() = assertTrue(actionWidths(100f, 4f, emptyList()).isEmpty())
}
