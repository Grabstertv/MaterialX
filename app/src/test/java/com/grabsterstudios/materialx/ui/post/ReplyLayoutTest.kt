package com.grabsterstudios.materialx.ui.post

import com.grabsterstudios.materialx.model.Post
import com.grabsterstudios.materialx.model.User
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReplyLayoutTest {
    private val op = User("1", "op", "Op")
    private val ann = User("2", "ann", "Ann")
    private val bob = User("3", "bob", "Bob")
    private fun post(id: String, by: User, to: String?, toHandle: String?) =
        Post(id = id, author = by, text = "", createdAt = "", inReplyToId = to, inReplyToHandle = toHandle)

    private val focal = post("F", op, null, null)

    @Test fun straightChainStaysFlatAndConnected() {
        val group = listOf(post("a", ann, "F", "op"), post("b", op, "a", "ann"), post("c", ann, "b", "op"))
        val placed = placeReplies(group, focal)
        assertEquals(listOf(0, 0, 0), placed.map { it.depth })
        assertEquals(listOf(false, true, true), placed.map { it.connectedAbove })
        assertTrue(placed.all { it.replyingTo == null })
        assertEquals(listOf(false, true, false), placed.map { it.byAuthor })
    }

    @Test fun authorAnsweringAnEarlierReplyIsIndentedAndLabelled() {
        // ann replies to the post, bob replies to ann, then the author answers ann (not bob, who is right above).
        val group = listOf(post("a", ann, "F", "op"), post("b", bob, "a", "ann"), post("c", op, "a", "ann"))
        val placed = placeReplies(group, focal)
        assertEquals(1, placed[2].depth)
        assertFalse(placed[2].connectedAbove)
        assertEquals("ann", placed[2].replyingTo)
        assertTrue(placed[2].byAuthor)
    }

    @Test fun depthIsCapped() {
        val group = listOf(
            post("a", ann, "F", "op"), post("x", bob, "F", "op"), post("b", bob, "a", "ann"),
            post("y", ann, "x", "bob"), post("c", op, "b", "bob"), post("z", ann, "c", "op"),
            post("w", bob, "b", "bob"), post("v", ann, "w", "bob"), post("u", bob, "c", "op"),
        )
        assertTrue(placeReplies(group, focal).all { it.depth <= MAX_DEPTH })
    }

    @Test fun answerSentAsItsOwnEntryJoinsTheGroupAbove() {
        val a = post("a", ann, "F", "op")
        val b = post("b", op, "a", "ann")
        val c = post("c", bob, "F", "op")
        val joined = joinAnswers(listOf("g1" to listOf(a), "g2" to listOf(b), "g3" to listOf(c)))
        assertEquals(listOf("g1", "g3"), joined.map { it.first })
        assertEquals(listOf("a", "b"), joined[0].second.map { it.id })
        // Joined, the answer is connected to what it answers (no "Replying to" needed).
        assertTrue(placeReplies(joined[0].second, focal)[1].connectedAbove)
    }

    @Test fun parentOutsideTheGroupStillSaysWhoItAnswers() {
        val placed = placeReplies(listOf(post("a", ann, "elsewhere", "bob")), focal)
        assertEquals(0, placed[0].depth)
        assertEquals("bob", placed[0].replyingTo)
        assertNull(placeReplies(listOf(post("a", ann, "F", "op")), focal)[0].replyingTo)
    }
}
