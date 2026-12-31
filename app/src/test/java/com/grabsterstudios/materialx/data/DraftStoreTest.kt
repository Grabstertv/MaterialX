package com.grabsterstudios.materialx.data

import com.grabsterstudios.materialx.data.drafts.Draft
import com.grabsterstudios.materialx.data.drafts.DraftFailure
import com.grabsterstudios.materialx.data.drafts.DraftMedia
import com.grabsterstudios.materialx.data.drafts.DraftSegment
import com.grabsterstudios.materialx.data.drafts.DraftStore
import com.grabsterstudios.materialx.model.TextStyleSpan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DraftStoreTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun savedDraftsSurviveReloadNewestFirst() {
        val dir = tmp.newFolder("drafts")
        val store = DraftStore(dir)
        store.save(Draft(id = "a", updated = 1, segments = listOf(DraftSegment("old"))))
        store.save(
            Draft(
                id = "b", updated = 2, replyToId = "9", replyToHandle = "x",
                segments = listOf(DraftSegment("new", listOf(TextStyleSpan(0, 3, bold = true))), DraftSegment("two")),
                failure = DraftFailure("boom", 1, "100"),
            ),
        )
        val again = DraftStore(dir)
        assertEquals(listOf("b", "a"), again.drafts.value.map { it.id })
        val b = again["b"]!!
        assertEquals("9", b.replyToId)
        assertEquals(TextStyleSpan(0, 3, bold = true), b.segments[0].styles.single())
        assertEquals(DraftFailure("boom", 1, "100"), b.failure)
        assertEquals(listOf("two"), b.remaining.map { it.text })
    }

    @Test fun mediaIsCopiedInAndRemovedWithItsDraft() {
        val store = DraftStore(tmp.newFolder("drafts"))
        val src = tmp.newFile("photo.jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val kept = store.keep(src, "jpg")
        assertTrue(store.owns(kept.path))
        assertEquals(kept, store.keep(kept, "jpg"))
        store.save(Draft(id = "a", segments = listOf(DraftSegment("hi", media = listOf(DraftMedia(kept.path, "image/jpeg"))))))
        // Removing the attachment in the composer drops the file.
        store.save(Draft(id = "a", segments = listOf(DraftSegment("hi"))))
        assertFalse(kept.exists())
        val kept2 = store.keep(src, "jpg")
        store.save(Draft(id = "b", segments = listOf(DraftSegment("hi", media = listOf(DraftMedia(kept2.path, "image/jpeg"))))))
        store.delete("b")
        assertFalse(kept2.exists())
        assertTrue(src.exists())
        assertTrue(store.drafts.value.none { it.id == "b" })
    }

    @Test fun draftsFromBeforeAccountsStillOpen() {
        val dir = tmp.newFolder("drafts")
        java.io.File(dir, "old.json").writeText("""{"id":"old","created":1,"updated":2,"segments":[{"text":"hi"}]}""")
        val d = DraftStore(dir)["old"]!!
        assertEquals("hi", d.segments.single().text)
        assertEquals(null, d.accountId)
        assertFalse(d.continues)
    }

    @Test fun interruptedSendsBecomeFailed() {
        val dir = tmp.newFolder("drafts")
        DraftStore(dir).save(Draft(id = "a", segments = listOf(DraftSegment("hi")), sending = true))
        val store = DraftStore(dir).also { it.recoverInterrupted() }
        val a = store["a"]!!
        assertFalse(a.sending)
        assertNotNull(a.failure)
        assertEquals(0, a.failure!!.posted)
    }
}
