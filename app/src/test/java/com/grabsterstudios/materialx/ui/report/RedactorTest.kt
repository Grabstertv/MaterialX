package com.grabsterstudios.materialx.ui.report

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RedactorTest {
    private val sample = Json.parseToJsonElement(
        """{"data":{"user":{"result":{"__typename":"User","rest_id":"44196397","legacy":{"screen_name":"MyHandle","name":"Me",
           "description":"hi https://example.com/very/long/path/12345","followers_count":12}},
           "entries":[{"entryType":"TimelineTimelineItem"},{"entryType":"x"},{"entryType":"y"},{"entryType":"z"},{"entryType":"w"}]}},
           "cookie":"auth_token=abcdef0123456789; ct0=deadbeefcafe"}""",
    )

    @Test fun shapeOnlyByDefault() {
        val out = Redactor(false, "MyHandle", "44196397").json(sample).toString()
        assertTrue(out, out.contains("\"__typename\":\"User\""))
        assertTrue(out, out.contains("TimelineTimelineItem"))
        assertTrue(out, out.contains("… 2 more"))
        assertFalse(out, out.contains("MyHandle"))
        assertFalse(out, out.contains("44196397"))
        assertFalse(out, out.contains("abcdef0123456789"))
    }

    @Test fun realTextStillScrubsIdentityAndTokens() {
        val out = Redactor(true, "@MyHandle", "44196397").json(sample).toString()
        assertFalse(out, out.contains("MyHandle"))
        assertFalse(out, out.contains("44196397"))
        assertFalse(out, out.contains("abcdef0123456789"))
        assertFalse(out, out.contains("deadbeefcafe"))
        assertTrue(out, out.contains("hi https://example.com"))
    }

    @Test fun aRefusalKeepsItsReasonButNoIds() {
        val why = "Refused: User (uid: 44196397) has already favorited tweet (tid: 2130767647054909751) (139)"
        assertEquals("Refused: User (uid: <me>) has already favorited tweet (tid: <id>) (139)", Redactor(false, null, "44196397").error(why))
        assertTrue(Redactor(true, null, "44196397").error(why).contains("2130767647054909751"))
    }

    @Test fun placeholders() {
        assertEquals("<id>", Redactor.placeholder("1234567890"))
        assertEquals("<text 5>", Redactor.placeholder("hello"))
        assertEquals("<url x.com/i/status/#>", Redactor.placeholder("https://x.com/i/status/123456"))
    }

    @Test fun keys() {
        val r = Redactor(false, null, null)
        assertEquals("ProfileKey(handle=<value>)", Redactor.key("ProfileKey(handle=jack)", false, r))
    }
}
