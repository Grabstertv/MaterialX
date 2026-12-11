package com.grabsterstudios.materialx.network

import com.grabsterstudios.materialx.model.NotificationLinks
import com.grabsterstudios.materialx.model.TimelineItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NotificationLinksTest {
    @Test fun postLinksMatchWhateverTheHostOrExtras() {
        val forms = listOf(
            "https://x.com/i/status/123",
            "https://twitter.com/NASA/status/123?s=20&t=abc",
            "https://mobile.twitter.com/nasa/statuses/123",
            "x.com/NASA/status/123/likes",
        )
        forms.forEach { assertEquals(it, "status/123", NotificationLinks.normalize(it)) }
    }

    @Test fun profilesAndOtherPages() {
        assertEquals("user/nasa", NotificationLinks.normalize("https://x.com/NASA"))
        assertEquals("user/nasa", NotificationLinks.normalize("https://twitter.com/nasa?ref_src=twsrc"))
        assertEquals(
            "i/timeline?page=device_follow",
            NotificationLinks.normalize("https://x.com/i/timeline?utm_source=x&page=device_follow"),
        )
        assertNull(NotificationLinks.normalize(" "))
        assertNull(NotificationLinks.normalize(null))
    }

    @Test fun unreadKeyFollowsTheDestinationNotXsEntryId() {
        fun n(entry: String, icon: String, link: String?) =
            TimelineItem.Notification(key = entry, icon = icon, text = "", users = emptyList(), link = link)
        // X renumbers the entry: still the same notification.
        assertEquals(
            n("notification-AAA", "heart_icon", "https://x.com/me/status/9").unreadKey,
            n("notification-BBB", "heart_icon", "https://twitter.com/me/status/9?s=20").unreadKey,
        )
        // Same post, different kind (a reply vs a like): different notifications.
        assertNotEquals(
            n("x", "heart_icon", "https://x.com/me/status/9").unreadKey,
            n("x", "reply_icon", "https://x.com/me/status/9").unreadKey,
        )
        // Nowhere to lead: falls back to the entry id, still marked as a new-style key.
        assertEquals("note|e1", n("e1", "", null).copy(icon = null).unreadKey)
    }

    @Test fun parserFillsTheLinkFromXOrTheTargetPost() {
        val withUrl = TimelineParser.parse(notificationsJson("""{"url":"https://x.com/i/status/42","urlType":"ExternalUrl"}"""))
        assertEquals("https://x.com/i/status/42", (withUrl.items.single() as TimelineItem.Notification).link)
        val without = TimelineParser.parse(notificationsJson(null))
        assertNull((without.items.single() as TimelineItem.Notification).link)
    }

    @Test fun xUnreadMarksEntriesAboveTheSortIndex() {
        fun entry(id: String, sort: String) = """{"entryId":"$id","sortIndex":"$sort","content":{"entryType":"TimelineTimelineItem",
            "itemContent":{"itemType":"TimelineNotification","__typename":"TimelineNotification","notification_icon":"heart_icon",
            "rich_message":{"text":"x"},"timestamp_ms":"1"}}}"""
        val json = kotlinx.serialization.json.Json.parseToJsonElement(
            """{"timeline":{"instructions":[
              {"type":"TimelineAddEntries","entries":[${entry("n-new", "1785856635999")},${entry("n-old", "1785856635000")}]},
              {"type":"TimelineClearEntriesUnreadState"},
              {"type":"TimelineMarkEntriesUnreadGreaterThanSortIndex","sort_index":"1785856635474"}
            ]}}""",
        ) as kotlinx.serialization.json.JsonObject
        val items = TimelineParser.parse(json).items.map { it as TimelineItem.Notification }
        assertEquals(listOf(true, false), items.map { it.xUnread })
    }

    private fun notificationsJson(url: String?) = kotlinx.serialization.json.Json.parseToJsonElement(
        """
        {"viewer_v2":{"user_results":{"result":{"notification_timeline":{"timeline":{"instructions":[
          {"type":"TimelineAddEntries","entries":[{"entryId":"notification-1","sortIndex":"1",
            "content":{"entryType":"TimelineTimelineItem","itemContent":{"itemType":"TimelineNotification",
              "__typename":"TimelineNotification","notification_icon":"heart_icon",
              "rich_message":{"text":"Someone liked your post"},
              ${if (url != null) "\"notification_url\":$url," else ""}
              "timestamp_ms":"1700000000000"}}}]}
        ]}}}}}}
        """.trimIndent(),
    ).let { it as kotlinx.serialization.json.JsonObject }
}
