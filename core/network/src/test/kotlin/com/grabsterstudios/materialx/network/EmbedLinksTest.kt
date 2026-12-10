package com.grabsterstudios.materialx.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EmbedLinksTest {
    @Test fun buildsLinkOnHost() {
        assertEquals("https://fixupx.com/NASA/status/123", EmbedLinks.link("NASA", "123", "fixupx.com"))
        assertEquals("https://vxtwitter.com/NASA/status/123", EmbedLinks.link("NASA", "123", "vxtwitter.com"))
    }

    @Test fun customHostIsNormalized() {
        assertEquals("my.embed.example", EmbedLinks.normalizeHost(" https://My.Embed.Example/some/path "))
        assertEquals("https://my.embed.example/a/status/1", EmbedLinks.link("a", "1", "http://my.embed.example/"))
    }

    @Test fun rejectsNonHosts() {
        assertNull(EmbedLinks.normalizeHost("not a host"))
        assertNull(EmbedLinks.normalizeHost("localhost"))
        assertNull(EmbedLinks.normalizeHost(""))
        // A bad stored value falls back to the default rather than producing a broken link.
        assertEquals("https://fixupx.com/a/status/1", EmbedLinks.link("a", "1", "bad host"))
    }
}
