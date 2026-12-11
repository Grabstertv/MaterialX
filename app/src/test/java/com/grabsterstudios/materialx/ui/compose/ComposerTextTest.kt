package com.grabsterstudios.materialx.ui.compose

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ComposerTextTest {

    private fun at(text: String, cursor: Int = text.length) = TextFieldValue(text, TextRange(cursor))

    @Test
    fun entitiesFindMentionsHashtagsAndLinks() {
        val e = ComposerText.entities("hi @jo and #Kotlin2 see https://x.com/a#b @x")
        assertEquals(
            listOf(EntityKind.Mention, EntityKind.Hashtag, EntityKind.Link, EntityKind.Mention),
            e.map { it.kind },
        )
        assertEquals("@jo", "hi @jo and #Kotlin2 see https://x.com/a#b @x".substring(e[0].start, e[0].end))
    }

    @Test
    fun entitiesSkipEmailsNumbersOnlyTagsAndInsideLinks() {
        // Only the link: no mention in the email, no all-digit tag, nothing inside the link.
        assertEquals(listOf(EntityKind.Link), ComposerText.entities("mail me@site.com #123 https://a.com/@jo").map { it.kind })
        assertEquals(1, ComposerText.entities("#日本語 ok").size)
    }

    @Test
    fun activeTokenAtEndOfMentionOrTag() {
        assertEquals(Token('@', "jo", 3, 6), ComposerText.activeToken(at("hi @jo")))
        assertEquals(Token('#', "and", 0, 4), ComposerText.activeToken(at("#and")))
        assertEquals("@jo", ComposerText.activeToken(at("x @jo y", 5))!!.text)
    }

    @Test
    fun noTokenWhenNotTypingOne() {
        assertNull(ComposerText.activeToken(at("hi @")))
        assertNull(ComposerText.activeToken(at("me@site")))
        assertNull(ComposerText.activeToken(at("hi @jo", 5)))
        assertNull(ComposerText.activeToken(at("plain words")))
        assertNull(ComposerText.activeToken(TextFieldValue("hi @jo", TextRange(3, 6))))
    }

    @Test
    fun completeReplacesTokenAndAddsSpace() {
        val v = at("hi @jo")
        val done = ComposerText.complete(v, ComposerText.activeToken(v)!!, "@jonathan")
        assertEquals("hi @jonathan ", done.text)
        assertEquals(TextRange(13), done.selection)
        val mid = at("x #an rest", 5)
        assertEquals("x #android rest", ComposerText.complete(mid, ComposerText.activeToken(mid)!!, "#android").text)
    }
}
