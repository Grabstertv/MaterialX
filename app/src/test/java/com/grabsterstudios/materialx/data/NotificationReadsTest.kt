package com.grabsterstudios.materialx.data

import com.grabsterstudios.materialx.model.Post
import com.grabsterstudios.materialx.model.TimelineItem
import com.grabsterstudios.materialx.model.User
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationReadsTest {
    private fun like(id: Int, new: Boolean = true, at: String = "$id") =
        TimelineItem.Notification("n$id", "heart_icon", "liked", emptyList(), timestamp = at, xUnread = new, link = "https://x.com/i/status/$id")
    private fun reply(id: Int, new: Boolean = true) =
        TimelineItem.PostItem("p$id", Post("$id", User("1", "a", "A"), "hi", ""), xUnread = new)

    /** X: a count, a page, and what it was told. */
    private class Fake : ReadSource {
        var count = 0
        var items = listOf<TimelineItem>()
        var fails = false
        val told = mutableListOf<String>()
        var fetched = 0
        val read = MutableStateFlow<Set<String>>(emptySet())
        val local = MutableStateFlow<Set<String>>(emptySet())
        override suspend fun count() = count
        override suspend fun newest(): Pair<List<TimelineItem>, String?> { fetched++; return items to "top$count" }
        override suspend fun seenOnX(cursor: String) { if (fails) error("offline"); told += cursor; count = 0 }
        override suspend fun saveRead(keys: Set<String>, keep: Set<String>) { read.value += keys }
        override suspend fun clearLocal() { local.value = emptySet() }
    }
    private fun reads(x: Fake) = NotificationReads(x, CoroutineScope(Dispatchers.Unconfined), MutableStateFlow(0), x.read, x.local)

    @Test fun countsRowsNotXsNumber() = runBlocking {
        // X says 5, but the filters leave three of them.
        val x = Fake().apply { count = 5; items = listOf(like(1), like(2), reply(3), like(4, new = false)) }
        val r = reads(x)
        r.check()
        assertEquals(3, r.count.value)
        r.seen(listOf(like(1)))
        assertEquals(2, r.count.value)
        assertTrue(x.told.isEmpty())
        r.seen(listOf(like(2), reply(3)))
        assertEquals(0, r.count.value)
        assertEquals(listOf("top5"), x.told)
    }

    @Test fun oldOnesAreNeverCounted() = runBlocking {
        val x = Fake().apply { count = 1; items = listOf(like(1), like(2, new = false)) }
        val r = reads(x)
        r.check()
        r.seen(listOf(like(2, new = false)))
        assertEquals(1, r.count.value)
        assertTrue(x.read.value.isEmpty())
    }

    @Test fun onlyFetchesWhenTheNumberChanges() = runBlocking {
        val x = Fake().apply { count = 2; items = listOf(like(1), like(2), like(3, new = false)) }
        val r = reads(x)
        r.check(); r.check()
        assertEquals(1, x.fetched)
        x.count = 3; x.items = listOf(like(9)) + x.items
        r.check()
        assertEquals(2, x.fetched)
        assertEquals(3, r.count.value)
        assertTrue(r.newerThan(listOf(like(1), like(2))))
        assertFalse(r.newerThan(x.items))
    }

    @Test fun offlineIsTriedAgain() = runBlocking {
        val x = Fake().apply { count = 1; items = listOf(like(1), like(2, new = false)); fails = true }
        val r = reads(x)
        r.check()
        r.seen(listOf(like(1)))
        assertEquals(0, r.count.value)
        assertTrue(x.told.isEmpty())
        x.fails = false
        r.check()
        assertEquals(1, x.told.size)
    }

    @Test fun markAllClearsEverything() = runBlocking {
        val x = Fake().apply { count = 2; items = listOf(like(1), like(2)); local.value = setOf("heart_icon|old") }
        val r = reads(x)
        r.check()
        assertEquals(3, r.count.value)
        assertTrue(r.markAll("top"))
        assertEquals(0, r.count.value)
        x.fails = true
        assertFalse(r.markAll("later"))
    }

    @Test fun openedPostIsRead() = runBlocking {
        val x = Fake().apply { count = 2; items = listOf(reply(3), like(1), like(2, new = false)) }
        val r = reads(x)
        r.check()
        r.openedPost("77")
        assertEquals(2, r.count.value)
        r.openedPost("3")
        assertEquals(1, r.count.value)
    }

    @Test fun resetForgetsTheOtherAccount() = runBlocking {
        val x = Fake().apply { count = 2; items = listOf(like(1), like(2)) }
        val r = reads(x)
        r.check(); r.reset()
        assertEquals(0, r.count.value)
    }

    @Test fun sameThingLaterIsNew() {
        assertNotEquals(like(1, at = "1").readKey(), like(1, at = "2").readKey())
        assertEquals(like(1).readKey(), like(1).copy(key = "renumbered").readKey())
    }

    @Test fun numbers() {
        fun rows(server: Int, complete: Boolean, vararg i: TimelineItem) = UnreadRows(server, i.associateBy { it.readKey()!! }, complete, "t")
        // Nothing loaded yet: X's number.
        assertEquals(7, unreadCount(7, null, emptySet(), emptySet()))
        // X says none: only those marked by hand.
        assertEquals(1, unreadCount(0, rows(2, true, like(1), like(2)), emptySet(), setOf("a")))
        // More came in since loading.
        assertEquals(4, unreadCount(4, rows(2, true, like(1), like(2)), emptySet(), emptySet()))
        // More than one page of new ones: X's number, minus those read here.
        assertEquals(29, unreadCount(30, rows(30, false, like(1), like(2)), setOf(like(1).readKey()!!), emptySet()))
        // New and also marked by hand: once.
        assertEquals(1, unreadCount(1, rows(1, true, like(1)), emptySet(), setOf(like(1).unreadKey)))
    }
}
