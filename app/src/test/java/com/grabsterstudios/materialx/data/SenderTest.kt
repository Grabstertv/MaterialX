package com.grabsterstudios.materialx.data

import com.grabsterstudios.materialx.data.drafts.Draft
import com.grabsterstudios.materialx.data.drafts.DraftMedia
import com.grabsterstudios.materialx.data.drafts.DraftSegment
import com.grabsterstudios.materialx.data.drafts.DraftStore
import com.grabsterstudios.materialx.data.send.Poster
import com.grabsterstudios.materialx.data.send.SendState
import com.grabsterstudios.materialx.data.send.Sender
import com.grabsterstudios.materialx.model.Post
import com.grabsterstudios.materialx.model.TextStyleSpan
import com.grabsterstudios.materialx.model.User
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class SenderTest {
    @get:Rule val tmp = TemporaryFolder()

    /** Records what was posted; fails the post whose text is in [failOn]. */
    private class FakePoster(var failOn: Set<String> = emptySet(), var silentOn: Set<String> = emptySet()) : Poster {
        val created = mutableListOf<Triple<String, String?, String?>>()
        val uploads = mutableListOf<String>()
        override suspend fun upload(media: DraftMedia, onProgress: (Float?) -> Unit): String {
            onProgress(0.5f); uploads += media.path; return "m${uploads.size}"
        }
        override suspend fun create(text: String, styles: List<TextStyleSpan>, replyTo: String?, quoteUrl: String?, mediaIds: List<String>): Post? {
            if (text in failOn) throw IllegalStateException("No network")
            if (text in silentOn) return null
            created += Triple(text, replyTo, quoteUrl)
            return post("p${created.size}", text)
        }
    }

    private fun TestScope.sender(store: DraftStore, poster: Poster, undo: Long = 5_000) =
        Sender(store, poster, backgroundScope, { undo }, { testScheduler.currentTime })

    private fun draft(vararg texts: String, replyTo: String? = null, quote: String? = null) =
        Draft(id = "d", replyToId = replyTo, quoteUrl = quote, segments = texts.map { DraftSegment(it) })

    @Test fun waitsForTheUndoWindowThenSends() = runTest {
        val store = DraftStore(tmp.newFolder())
        val poster = FakePoster()
        val s = sender(store, poster)
        s.enqueue(draft("hello", quote = "https://x.com/a/status/1"))
        runCurrent()
        assertTrue(s.outgoing.value.single().state is SendState.Waiting)
        assertTrue(store["d"]!!.sending)
        advanceTimeBy(4_000); runCurrent()
        assertTrue(poster.created.isEmpty())
        advanceTimeBy(1_100); runCurrent()
        assertEquals(listOf(Triple("hello", null, "https://x.com/a/status/1")), poster.created)
        assertNull(store["d"])
        advanceTimeBy(10_000); runCurrent()
        assertTrue(s.outgoing.value.isEmpty())
    }

    @Test fun sendNowSkipsTheWait() = runTest {
        val poster = FakePoster()
        val s = sender(DraftStore(tmp.newFolder()), poster)
        s.enqueue(draft("hi")); runCurrent()
        s.sendNow("d"); runCurrent()
        assertEquals(1, poster.created.size)
    }

    @Test fun editTakesItBackBeforeAnythingGoesOut() = runTest {
        val store = DraftStore(tmp.newFolder())
        val poster = FakePoster()
        val s = sender(store, poster)
        s.enqueue(draft("hi")); runCurrent()
        val back = s.cancel("d")
        assertNotNull(back)
        advanceTimeBy(10_000); runCurrent()
        assertTrue(poster.created.isEmpty())
        assertEquals(false, store["d"]!!.sending)
        assertTrue(s.outgoing.value.isEmpty())
    }

    @Test fun threadsPostInOrderAndResumeAfterAFailure() = runTest {
        val store = DraftStore(tmp.newFolder())
        val poster = FakePoster(failOn = setOf("two"))
        val s = sender(store, poster, undo = 0)
        s.enqueue(draft("one", "two", "three", replyTo = "50"))
        runCurrent()
        assertEquals(listOf(Triple("one", "50", null)), poster.created)
        val failed = store["d"]!!
        assertEquals(1, failed.failure!!.posted)
        assertEquals("p1", failed.failure!!.lastPostedId)
        assertEquals("No network", failed.failure!!.message)
        assertEquals(false, failed.sending)
        assertTrue(s.outgoing.value.single().state is SendState.Failed)
        advanceTimeBy(10_000); runCurrent()

        poster.failOn = emptySet()
        s.enqueue(failed); runCurrent()
        assertEquals(
            listOf(Triple("one", "50", null), Triple("two", "p1", null), Triple("three", "p2", null)),
            poster.created,
        )
        assertNull(store["d"])
    }

    @Test fun noPostBackFromXIsAFailureNotASuccess() = runTest {
        val store = DraftStore(tmp.newFolder())
        val s = sender(store, FakePoster(silentOn = setOf("hi")), undo = 0)
        s.enqueue(draft("hi")); runCurrent()
        assertNotNull(store["d"]!!.failure)
        assertTrue(s.outgoing.value.single().state is SendState.Failed)
    }

    @Test fun mediaUploadsBeforeItsPost() = runTest {
        val poster = FakePoster()
        val s = sender(DraftStore(tmp.newFolder()), poster, undo = 0)
        s.enqueue(Draft(id = "d", segments = listOf(DraftSegment("pic", media = listOf(DraftMedia("/a.jpg", "image/jpeg"), DraftMedia("/b.mp4", "video/mp4"))))))
        runCurrent()
        assertEquals(listOf("/a.jpg", "/b.mp4"), poster.uploads)
        assertEquals(1, poster.created.size)
    }

    companion object {
        fun post(id: String, text: String) = Post(
            id = id, author = User(id = "1", name = "Me", handle = "me"), text = text, createdAt = "",
        )
    }
}
