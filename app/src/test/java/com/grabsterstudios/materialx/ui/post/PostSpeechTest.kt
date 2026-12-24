package com.grabsterstudios.materialx.ui.post

import com.grabsterstudios.materialx.data.PostInteractions.PostState
import com.grabsterstudios.materialx.model.Media
import com.grabsterstudios.materialx.model.MediaType
import com.grabsterstudios.materialx.model.Post
import com.grabsterstudios.materialx.model.User
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PostSpeechTest {
    private val now = ZonedDateTime.parse("2026-12-24T12:00:00Z")
    private val quiet = PostState(false, 0, false, 0, false, 0)
    private fun post(text: String = "Hello") = Post("1", User("u", "ada", "Ada"), text, "Thu Dec 24 11:55:00 +0000 2026")
    private fun photo(alt: String? = null) = Media(MediaType.Photo, "o", "p", 10, 10, altText = alt)

    @Test fun `who, when, what`() =
        assertEquals("Ada. @ada. 5 minutes ago. Hello", postSpeech(post(), quiet, now = now))

    @Test fun `numbers and your own marks`() {
        val s = postSpeech(post().copy(replyCount = 1), PostState(true, 1200, false, 2, true, 1), now = now)
        assertTrue(s, s.endsWith("1 reply. 2 reposts. 1.2K likes. Liked by you. Bookmarked"))
    }

    @Test fun `photos say their place and description`() {
        val s = postSpeech(post("").copy(media = listOf(photo("A cat"), photo())), quiet, now = now)
        assertTrue(s, s.endsWith("5 minutes ago. Photo 1 of 2: A cat. Photo 2 of 2"))
    }

    @Test fun `sensitive media isn't described`() {
        val s = postSpeech(post().copy(media = listOf(photo("secret")), sensitive = true), quiet, now = now)
        assertTrue(s, s.endsWith("Sensitive media"))
        assertFalse(s, "secret" in s)
    }

    @Test fun `a hidden post keeps its text to itself`() {
        val s = postSpeech(post("spoiler"), quiet, hidden = "Likely AI", now = now)
        assertEquals("Ada. @ada. 5 minutes ago. Hidden: Likely AI", s)
    }

    @Test fun `reposts and translations`() =
        assertEquals("Bo reposted. Ada. @ada. 5 minutes ago. Bonjour", postSpeech(post(), quiet, text = "Bonjour", repostedBy = User("b", "bo", "Bo"), now = now))
}
