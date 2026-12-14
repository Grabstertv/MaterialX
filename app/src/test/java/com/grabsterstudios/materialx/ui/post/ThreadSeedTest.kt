package com.grabsterstudios.materialx.ui.post

import com.grabsterstudios.materialx.model.Post
import com.grabsterstudios.materialx.model.User
import org.junit.Assert.assertEquals
import org.junit.Test

class ThreadSeedTest {
    private val u = User("1", "u", "U")
    private fun post(id: String, to: String?) = Post(id = id, author = u, text = "", createdAt = "", inReplyToId = to)

    @Test fun chainAboveAndBelowFollowReplyLinks() {
        val group = listOf(post("a", "F"), post("b", "a"), post("c", "b"), post("d", "c"), post("x", "a"))
        val (above, below) = chainAround(group, group[2])
        assertEquals(listOf("a", "b"), above.map { it.id })
        assertEquals(listOf("d"), below.map { it.id })
    }

    @Test fun firstReplyHasNothingAbove() {
        val group = listOf(post("a", "F"), post("b", "a"))
        val (above, below) = chainAround(group, group[0])
        assertEquals(emptyList<String>(), above.map { it.id })
        assertEquals(listOf("b"), below.map { it.id })
    }
}
