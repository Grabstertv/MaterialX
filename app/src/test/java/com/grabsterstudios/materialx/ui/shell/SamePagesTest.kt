package com.grabsterstudios.materialx.ui.shell

import com.grabsterstudios.materialx.ui.nav.HomeKey
import com.grabsterstudios.materialx.ui.nav.PostKey
import org.junit.Assert.assertEquals
import org.junit.Test

class SamePagesTest {
    @Test fun aPostOpenedAgainFromItsReplyIsAPageOfItsOwn() {
        val first = PostKey("A")
        val reply = PostKey("B")
        val again = PostKey("A")
        val third = PostKey("A")
        val stack = listOf(HomeKey, first, reply, again, third)
        assertEquals(listOf(0, 0, 0, 1, 2), stack.map { samePagesBelow(stack, it) })
    }

    @Test fun lowerPagesKeepTheirIdentityWhenTheTopCloses() {
        val first = PostKey("A")
        val again = PostKey("A")
        assertEquals(0, samePagesBelow(listOf(HomeKey, first, again), first))
        assertEquals(0, samePagesBelow(listOf(HomeKey, first), first))
    }
}
