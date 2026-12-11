package com.grabsterstudios.materialx.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Payloads as x.com's live stream sent them (December 2026). */
class LiveEventsTest {
    @Test fun configGivesSessionAndTimings() {
        val e = LiveEvents.parse(
            """{"topic":"/system/config","payload":{"config":{"session_id":"1a219a93-cdb1-42b1-b099-161e3b2caa85","subscription_ttl_millis":120000,"heartbeat_millis":25000}}}""",
        )
        assertEquals(LiveEvents.Config("1a219a93-cdb1-42b1-b099-161e3b2caa85", 120_000, 25_000), e)
    }

    @Test fun engagementCarriesOnlyWhatChanged() {
        val e = LiveEvents.parse(
            """{"topic":"/tweet_engagement/2130767647054909751","payload":{"tweet_engagement":{"like_count":"1432","view_count_info":{"count":"214882","state":"EnabledWithCount"}}}}""",
        )
        assertEquals(LiveEvents.Engagement("2130767647054909751", likes = 1432, views = 214_882), e)
    }

    @Test fun otherCountsWhenPresent() {
        val e = LiveEvents.parse(
            """{"topic":"/tweet_engagement/1","payload":{"tweet_engagement":{"retweet_count":"7","reply_count":"3","quote_count":"2","bookmark_count":"9"}}}""",
        ) as LiveEvents.Engagement
        assertEquals(listOf(7L, 3L, 2L, 9L), listOf(e.reposts, e.replies, e.quotes, e.bookmarks))
    }

    @Test fun acksAndJunkAreIgnored() {
        assertNull(LiveEvents.parse("""{"topic":"/system/subscriptions","payload":{"subscriptions":{"errors":[]}}}"""))
        assertNull(LiveEvents.parse("""{"topic":"/tweet_engagement/1","payload":{"tweet_engagement":{}}}"""))
        assertNull(LiveEvents.parse("not json"))
    }
}
