package com.grabsterstudios.materialx.data

import com.grabsterstudios.materialx.data.drafts.Draft
import com.grabsterstudios.materialx.data.drafts.DraftMedia
import com.grabsterstudios.materialx.data.drafts.DraftPoll
import com.grabsterstudios.materialx.data.drafts.DraftSchedule
import com.grabsterstudios.materialx.model.ReplyControl
import com.grabsterstudios.materialx.data.drafts.DraftSegment
import com.grabsterstudios.materialx.data.drafts.DraftStore
import com.grabsterstudios.materialx.data.send.Poster
import com.grabsterstudios.materialx.data.send.SendState
import com.grabsterstudios.materialx.data.send.Sender
import com.grabsterstudios.materialx.model.Post
import com.grabsterstudios.materialx.model.TextStyleSpan
import com.grabsterstudios.materialx.model.User
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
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
        val cards = mutableListOf<List<String>>()
        val controls = mutableListOf<Pair<String, ReplyControl>>()
        val cardOf = mutableMapOf<String, String?>()
        val scheduled = mutableListOf<Triple<String, List<String>, Long>>()
        val replaced = mutableListOf<String?>()
        val edits = mutableListOf<Pair<String, List<String>>>()
        override suspend fun upload(media: DraftMedia, onProgress: (Float?) -> Unit): String {
            onProgress(0.5f); uploads += media.path; return "m${uploads.size}"
        }
        override suspend fun pollCard(poll: DraftPoll): String { cards += poll.filled; return "card://${cards.size}" }
        override suspend fun create(
            text: String, styles: List<TextStyleSpan>, replyTo: String?, quoteUrl: String?, mediaIds: List<String>,
            cardUri: String?, replyControl: ReplyControl, editOf: String?,
        ): Post? {
            if (editOf != null) edits += editOf to mediaIds
            if (text in failOn) throw IllegalStateException("No network")
            if (text in silentOn) return null
            created += Triple(text, replyTo, quoteUrl)
            controls += text to replyControl
            cardOf[text] = cardUri
            return post("p${created.size}", text)
        }
        override suspend fun schedule(text: String, mediaIds: List<String>, at: Long, replaces: String?): String {
            if (text in failOn) throw IllegalStateException("No network")
            scheduled += Triple(text, mediaIds, at); replaced += replaces
            return replaces ?: "s${scheduled.size}"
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

    @Test fun anEditReplacesThePostAndKeepsItsPhotos() = runTest {
        val store = DraftStore(tmp.newFolder())
        val poster = FakePoster()
        val s = sender(store, poster, undo = 0)
        s.enqueue(draft("fixed").copy(editOf = "9", keepMedia = listOf("m-old")))
        advanceTimeBy(10); runCurrent()
        // Text removed, photo left: still sent.
        s.enqueue(draft("").copy(id = "e2", editOf = "10", keepMedia = listOf("m2")))
        advanceTimeBy(10); runCurrent()
        assertEquals(listOf("9" to listOf("m-old"), "10" to listOf("m2")), poster.edits)
        assertNull(store["d"])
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

    @Test fun pollsAndReplyLimitsGoWithThePost() = runTest {
        val poster = FakePoster()
        val s = sender(DraftStore(tmp.newFolder()), poster, undo = 0)
        s.enqueue(Draft(id = "d", replyControl = ReplyControl.Mentioned, segments = listOf(DraftSegment("vote", poll = DraftPoll(listOf("a", "", "b"), 60)))))
        runCurrent()
        assertEquals(listOf(listOf("a", "b")), poster.cards)
        assertEquals("card://1", poster.cardOf["vote"])
        assertEquals(ReplyControl.Mentioned, poster.controls.single().second)
    }

    @Test fun xSchedulesASinglePostWithItsMediaAndTheDraftGoes() = runTest {
        val store = DraftStore(tmp.newFolder())
        val poster = FakePoster()
        val s = sender(store, poster)
        s.scheduleOnX(Draft(id = "d", segments = listOf(DraftSegment(" later ", media = listOf(DraftMedia("/a.jpg", "image/jpeg"))))), 9_000_000)
        runCurrent()
        assertEquals(listOf(Triple("later", listOf("m1"), 9_000_000L)), poster.scheduled)
        assertTrue(poster.created.isEmpty())
        assertNull(store["d"])
        assertTrue(s.outgoing.value.single().state is SendState.Scheduled)
    }

    @Test fun changingAPostOnXKeepsItsMediaAndEditsItInPlace() = runTest {
        val poster = FakePoster()
        val s = sender(DraftStore(tmp.newFolder()), poster)
        s.scheduleOnX(Draft(id = "d", segments = listOf(DraftSegment("new text"))), 5_000, keepIds = listOf("old1"), replaces = "s0")
        runCurrent()
        assertEquals(listOf("old1"), poster.scheduled.single().second)
        assertEquals("s0", poster.replaced.single())
    }

    @Test fun aFailedXScheduleIsKeptAsAFailedDraft() = runTest {
        val store = DraftStore(tmp.newFolder())
        val s = sender(store, FakePoster(failOn = setOf("later")))
        s.scheduleOnX(Draft(id = "d", segments = listOf(DraftSegment("later"))), 5_000)
        runCurrent()
        assertNotNull(store["d"]!!.failure)
        assertNull(store["d"]!!.schedule)
        // Its time is kept, so opening it schedules it again instead of posting at once.
        assertEquals(5_000L, store["d"]!!.failure!!.scheduledFor)
    }

    @Test fun aHeldThreadGoesOutOnceFromItsAccount() = runTest {
        val store = DraftStore(tmp.newFolder())
        val mine = FakePoster()
        val theirs = FakePoster()
        val s = Sender(store, mine, backgroundScope, { 5_000 }, { testScheduler.currentTime }, posterFor = { id -> if (id == "other") theirs else null })
        store.save(Draft(id = "d", schedule = DraftSchedule(1_000, "other"), segments = listOf(DraftSegment("one"), DraftSegment("two"))))
        val first = async { s.sendScheduled("d") }
        val second = async { s.sendScheduled("d") }
        advanceTimeBy(5_000); runCurrent()
        assertTrue(first.await())
        assertEquals(false, second.await())
        assertTrue(mine.created.isEmpty())
        assertEquals(listOf(Triple("one", null, null), Triple("two", "p1", null)), theirs.created)
        assertNull(store["d"])
        // Not shown on this account's Home.
        assertTrue(s.sent.value.isEmpty())
    }

    @Test fun aHeldPostThatFailsBecomesAPlainFailedDraft() = runTest {
        val store = DraftStore(tmp.newFolder())
        val s = sender(store, FakePoster(failOn = setOf("one")))
        store.save(Draft(id = "d", schedule = DraftSchedule(1_000, "me"), segments = listOf(DraftSegment("one"))))
        val ok = async { s.sendScheduled("d") }
        advanceTimeBy(5_000); runCurrent()
        assertEquals(false, ok.await())
        assertNotNull(store["d"]!!.failure)
        assertNull(store["d"]!!.schedule)
    }

    companion object {
        fun post(id: String, text: String) = Post(
            id = id, author = User(id = "1", name = "Me", handle = "me"), text = text, createdAt = "",
        )
    }
}
