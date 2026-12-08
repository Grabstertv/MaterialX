package com.grabsterstudios.materialx.ui.compose

import com.grabsterstudios.materialx.model.TextStyleSpan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FormattingTest {
    private fun b(a: Int, z: Int) = TextStyleSpan(a, z, bold = true)

    @Test fun typingBeforeShiftsSpan() =
        assertEquals(listOf(b(8, 12)), Formatting.shift(listOf(b(6, 10)), "hello world!", "hi, hello world!".substring(1).let { "xx" + "hello world!" }))

    @Test fun deletingInsideShrinksSpan() =
        assertEquals(listOf(b(0, 3)), Formatting.shift(listOf(b(0, 5)), "hello", "heo"))

    @Test fun typingAtEndDoesNotExtend() =
        assertEquals(listOf(b(0, 5)), Formatting.shift(listOf(b(0, 5)), "hello", "hello!"))

    @Test fun toggleOnThenOff() {
        val on = Formatting.toggle(emptyList(), 2, 6, Format.Bold)
        assertTrue(Formatting.covers(on, 2, 6, Format.Bold))
        val off = Formatting.toggle(on, 3, 5, Format.Bold)
        assertEquals(listOf(b(2, 3), b(5, 6)), off)
        assertFalse(Formatting.covers(off, 2, 6, Format.Bold))
    }

    @Test fun mergesTouching() = assertEquals(listOf(b(0, 6)), Formatting.normalize(listOf(b(0, 3), b(3, 6))))

    @Test fun trimmedBody() = assertEquals(listOf(b(0, 4)), Formatting.forBody(listOf(b(2, 6)), "  bold rest  "))
}
