package com.grabsterstudios.materialx.data

import com.grabsterstudios.materialx.model.Post
import com.grabsterstudios.materialx.model.TimelineItem
import com.grabsterstudios.materialx.model.User
import com.grabsterstudios.materialx.network.XRepository.HomeFeed
import com.grabsterstudios.materialx.ui.home.mostlyVisible
import com.grabsterstudios.materialx.ui.home.postIds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** What X is told you've seen (issue #32). */
@OptIn(ExperimentalCoroutinesApi::class)
class SeenPostsTest {
    @get:Rule val tmp = TemporaryFolder()
    private val dir get() = tmp.root.resolve("seen")

    private fun TestScope.store() = SeenPosts(dir, this, StandardTestDispatcher(testScheduler))
    private fun TestScope.settle() { advanceTimeBy(5_000); runCurrent() }

    @Test fun eachFeedIsToldOnce() = runTest {
        val s = store()
        s.saw("me", listOf("1", "2")); runCurrent()
        assertEquals(listOf("1", "2"), s.waiting("me", HomeFeed.ForYou))
        s.saw("me", listOf("3")); runCurrent() // while the request is on its way
        s.told("me", HomeFeed.ForYou, listOf("1", "2"))
        assertEquals(listOf("3"), s.waiting("me", HomeFeed.ForYou))
        assertEquals(listOf("1", "2", "3"), s.waiting("me", HomeFeed.Following))
        assertEquals(emptyList<String>(), s.waiting("other", HomeFeed.ForYou))
    }

    @Test fun keptBetweenRunsAndGoneAfterSignOut() = runTest {
        val first = store()
        first.saw("me", listOf("1", "2")); settle()
        first.told("me", HomeFeed.Following, listOf("1")); settle()
        val second = store()
        assertEquals(listOf("1", "2"), second.waiting("me", HomeFeed.ForYou))
        assertEquals(listOf("2"), second.waiting("me", HomeFeed.Following))
        second.saw("me", listOf("9")); runCurrent()
        second.deleteAccount("me"); settle()
        assertFalse(dir.resolve("me.json").exists())
        assertEquals(emptyList<String>(), store().waiting("me", HomeFeed.ForYou))
    }

    @Test fun theOldestGoFirstWhenThereAreTooMany() = runTest {
        val s = store()
        s.saw("me", (1..1500).map { "$it" }); s.saw("me", listOf("1", "new")); runCurrent()
        val waiting = s.waiting("me", HomeFeed.ForYou)
        assertEquals(1500, waiting.size)
        assertEquals(listOf("1", "new"), waiting.takeLast(2)) // seen again: newest
        assertFalse("2" in waiting)
    }

    @Test fun aBrokenFileStartsEmpty() = runTest {
        dir.mkdirs(); dir.resolve("me.json").writeText("{oops")
        assertEquals(emptyList<String>(), store().waiting("me", HomeFeed.ForYou))
    }

    @Test fun halfOnScreenCounts() {
        assertTrue(mostlyVisible(offset = 0, size = 400, start = 0, end = 2000))
        assertTrue(mostlyVisible(offset = -200, size = 400, start = 0, end = 2000))
        assertFalse(mostlyVisible(offset = -201, size = 400, start = 0, end = 2000))
        assertFalse(mostlyVisible(offset = 1900, size = 400, start = 0, end = 2000))
        assertTrue(mostlyVisible(offset = -3000, size = 9000, start = 0, end = 2000)) // taller than the screen
        assertFalse(mostlyVisible(offset = 2000, size = 400, start = 0, end = 2000))
    }

    @Test fun aRepostCountsForThePostItShows() {
        fun post(id: String, of: Post? = null) = Post(id = id, author = User(id = "a", handle = "a", name = "a"), text = "", createdAt = "", repostOf = of)
        val items = listOf(
            TimelineItem.PostItem("k1", post("1", post("0"))), TimelineItem.Thread("k2", listOf(post("2"), post("3"))), TimelineItem.PostItem("k3", post("4")),
        )
        assertEquals(listOf("1", "0", "2", "3"), postIds(items, setOf("k1", "k2")))
    }
}
