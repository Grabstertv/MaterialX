package com.grabsterstudios.materialx.network

import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull

class NoteUrlTest {
    @Test fun destinationRewrittenToX() =
        assertEquals("https://x.com/i/birdwatch/n/123", TimelineParser.noteUrl("https://twitter.com/i/birdwatch/n/123", null))

    @Test fun builtFromIdWhenNoDestination() =
        assertEquals("https://x.com/i/birdwatch/n/987", TimelineParser.noteUrl(null, "987"))

    @Test fun nothingKnown() = assertNull(TimelineParser.noteUrl("", " "))
}

class StyleMappingTest {
    @Test fun runsFollowExpandedLinks() {
        val raw = "Read https://t.co/abc then bold end"
        val shown = "Read https://example.com/page then bold end"
        val s = TimelineParser.mapStyles(raw, shown, listOf(com.grabsterstudios.materialx.model.TextStyleSpan(27, 31, bold = true)))
        assertEquals(1, s.size)
        assertEquals("bold", shown.substring(s[0].start, s[0].end))
    }

    @Test fun missingRunDropped() {
        val s = TimelineParser.mapStyles("abc def", "xyz", listOf(com.grabsterstudios.materialx.model.TextStyleSpan(4, 7, italic = true)))
        assertEquals(0, s.size)
    }
}
