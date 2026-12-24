package com.grabsterstudios.materialx.ui

import com.grabsterstudios.materialx.ui.profile.followedByLine
import org.junit.Assert.assertEquals
import org.junit.Test

class FollowedByTest {
    @Test fun namesTwoAndCountsTheRest() {
        assertEquals("Followed by Ann", followedByLine(listOf("Ann"), 1))
        assertEquals("Followed by Ann and Bo", followedByLine(listOf("Ann", "Bo"), 2))
        assertEquals("Followed by Ann, Bo and 1 other", followedByLine(listOf("Ann", "Bo", "Cy"), 3))
        assertEquals("Followed by Ann, Bo and 12 others", followedByLine(listOf("Ann", "Bo", "Cy"), 14))
    }
}
