package com.grabsterstudios.materialx.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PrivacyTest {
    @Test fun stripsXShareTokens() {
        assertEquals("https://x.com/jack/status/20", LinkCleaner.clean("https://x.com/jack/status/20?s=20&t=AbCdEf"))
    }

    @Test fun stripsCampaignTagsButKeepsRealParams() {
        assertEquals(
            "https://example.com/a?id=7",
            LinkCleaner.clean("https://example.com/a?utm_source=twitter&id=7&utm_medium=social&fbclid=xyz"),
        )
    }

    @Test fun keepsShortParamsOffX() {
        val url = "https://example.com/search?s=shoes&t=2"
        assertEquals(url, LinkCleaner.clean(url))
    }

    @Test fun leavesCleanAndInvalidLinksAlone() {
        assertEquals("https://x.com/home", LinkCleaner.clean("https://x.com/home"))
        assertEquals("not a url", LinkCleaner.clean("not a url"))
    }

    @Test fun blocksTelemetry() {
        assertTrue(TrackerBlocklist.isTracker("https://x.com/i/api/1.1/jot/client_event.json"))
        assertTrue(TrackerBlocklist.isTracker("https://api.x.com/1.1/jot/error_log.json"))
        assertTrue(TrackerBlocklist.isTracker("https://static.ads-twitter.com/uwt.js"))
        assertTrue(TrackerBlocklist.isTracker("https://t.co/i/adsct?p_id=1"))
        assertTrue(TrackerBlocklist.isTracker("https://www.google-analytics.com/collect"))
    }

    @Test fun allowsRealTraffic() {
        assertFalse(TrackerBlocklist.isTracker("https://x.com/i/api/graphql/abc/HomeTimeline"))
        assertFalse(TrackerBlocklist.isTracker("https://abs.twimg.com/responsive-web/client-web/main.js"))
        assertFalse(TrackerBlocklist.isTracker("https://t.co/abc123"))
    }
}
