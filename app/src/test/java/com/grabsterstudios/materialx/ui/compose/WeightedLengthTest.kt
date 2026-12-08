package com.grabsterstudios.materialx.ui.compose

import org.junit.Assert.assertEquals
import org.junit.Test

class WeightedLengthTest {
    @Test fun latinCountsOne() = assertEquals(5, weightedLength("hello"))
    @Test fun linksCountTwentyThree() = assertEquals(23 + 6, weightedLength("look: https://example.com/a/very/long/path?x=1"))
    @Test fun cjkAndEmojiCountTwo() {
        assertEquals(4, weightedLength("日本"))
        assertEquals(2, weightedLength("😀"))
    }
}
