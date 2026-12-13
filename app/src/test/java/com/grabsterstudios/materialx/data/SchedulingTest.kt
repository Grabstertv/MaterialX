package com.grabsterstudios.materialx.data

import com.grabsterstudios.materialx.data.drafts.Draft
import com.grabsterstudios.materialx.data.drafts.DraftFailure
import com.grabsterstudios.materialx.data.drafts.DraftMedia
import com.grabsterstudios.materialx.data.drafts.DraftPoll
import com.grabsterstudios.materialx.data.drafts.DraftSchedule
import com.grabsterstudios.materialx.data.drafts.DraftSegment
import com.grabsterstudios.materialx.data.drafts.DraftStore
import com.grabsterstudios.materialx.data.send.ScheduleRoute
import com.grabsterstudios.materialx.model.ReplyControl
import com.grabsterstudios.materialx.model.TextStyleSpan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** D62: who schedules what, and drafts / templates keeping polls, reply limits and times. */
class SchedulingTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun single(text: String = "hi", media: List<DraftMedia> = emptyList()) = Draft(segments = listOf(DraftSegment(text, media = media)))

    @Test fun xTakesOnlyAPlainSingleNewPost() {
        assertEquals(ScheduleRoute.X, ScheduleRoute.of(single()))
        assertEquals(ScheduleRoute.X, ScheduleRoute.of(single(media = listOf(DraftMedia("/a.jpg", "image/jpeg")))))
        assertEquals("a thread", ScheduleRoute.phoneReason(Draft(segments = listOf(DraftSegment("a"), DraftSegment("b")))))
        assertEquals("a reply", ScheduleRoute.phoneReason(single().copy(replyToId = "1")))
        assertEquals("a quote", ScheduleRoute.phoneReason(single().copy(quoteUrl = "https://x.com/a/status/1")))
        // x.com turns polls and reply settings off when scheduling, and X refuses them.
        assertEquals("a poll", ScheduleRoute.phoneReason(Draft(segments = listOf(DraftSegment("q", poll = DraftPoll(listOf("a", "b")))))))
        assertEquals("limited replies", ScheduleRoute.phoneReason(single().copy(replyControl = ReplyControl.Verified)))
        assertEquals("formatting", ScheduleRoute.phoneReason(Draft(segments = listOf(DraftSegment("hi", listOf(TextStyleSpan(0, 2, bold = true)))))))
        assertEquals("a long post", ScheduleRoute.phoneReason(single("x".repeat(281))))
        // A thread that stopped partway carries on as replies.
        assertEquals("a reply", ScheduleRoute.phoneReason(single().copy(failure = DraftFailure("x", 1, "5"))))
        // Empty extra posts don't make it a thread.
        assertEquals(ScheduleRoute.X, ScheduleRoute.of(Draft(segments = listOf(DraftSegment("a"), DraftSegment("  ")))))
    }

    @Test fun pollsNeedTwoShortChoicesAndAValidLength() {
        assertFalse(DraftPoll().isComplete)
        assertTrue(DraftPoll(listOf("a", "b")).isComplete)
        assertTrue(DraftPoll(listOf("a", "", "b")).isComplete)
        assertEquals(listOf("a", "b"), DraftPoll(listOf(" a ", "", "b")).filled)
        assertFalse(DraftPoll(listOf("a", "x".repeat(26))).isComplete)
        assertFalse(DraftPoll(listOf("a", "b"), minutes = 4).isComplete)
        assertFalse(DraftPoll(listOf("a", "b"), minutes = 7 * 24 * 60 + 1).isComplete)
    }

    @Test fun newFieldsSurviveAReloadAndOldDraftsStillLoad() {
        val dir = tmp.newFolder("drafts")
        DraftStore(dir).save(
            Draft(
                id = "a", replyControl = ReplyControl.Following, schedule = DraftSchedule(123, "42"), name = "Weekly",
                segments = listOf(DraftSegment("q", poll = DraftPoll(listOf("yes", "no"), 90))),
            ),
        )
        // A draft written by 0.9.0, before these fields existed.
        File(dir, "old.json").writeText("""{"id":"old","created":1,"updated":1,"segments":[{"text":"hello"}]}""")
        val again = DraftStore(dir)
        val a = again["a"]!!
        assertEquals(ReplyControl.Following, a.replyControl)
        assertEquals(DraftSchedule(123, "42"), a.schedule)
        assertEquals("Weekly", a.name)
        assertEquals(DraftPoll(listOf("yes", "no"), 90), a.segments.single().poll)
        val old = again["old"]!!
        assertEquals(ReplyControl.Everyone, old.replyControl)
        assertNull(old.schedule)
        assertEquals("hello", old.segments.single().text)
    }

    @Test fun aPollAloneIsNotAnEmptyPost() {
        assertFalse(DraftSegment(poll = DraftPoll()).isEmpty)
    }

    @Test fun aTemplateGetsItsOwnCopiesOfTheMedia() {
        val drafts = DraftStore(tmp.newFolder("drafts"))
        val templates = DraftStore(tmp.newFolder("templates"))
        val src = tmp.newFile("pic.jpg").apply { writeText("img") }
        val kept = drafts.keep(src, "jpg")
        val d = Draft(id = "d", segments = listOf(DraftSegment("hi", media = listOf(DraftMedia(kept.path, "image/jpeg")))))
        drafts.save(d)
        val t = templates.adopt(d.copy(id = "t"))
        templates.save(t)
        val tPath = t.segments.single().media.single().path
        assertNotEquals(kept.path, tPath)
        assertTrue(templates.owns(tPath))
        // Deleting the draft leaves the template's file alone.
        drafts.delete("d")
        assertFalse(kept.exists())
        assertTrue(File(tPath).exists())
    }

    @Test fun anInterruptedHeldPostBecomesAFailedDraft() {
        val dir = tmp.newFolder("drafts")
        DraftStore(dir).save(Draft(id = "a", sending = true, schedule = DraftSchedule(1, "me"), segments = listOf(DraftSegment("x"))))
        val again = DraftStore(dir).also { it.recoverInterrupted() }
        val a = again["a"]!!
        assertFalse(a.sending)
        assertNull(a.schedule)
        assertTrue(a.failure != null)
    }
}
