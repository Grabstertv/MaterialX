package com.grabsterstudios.materialx.data

import com.grabsterstudios.materialx.model.Post
import com.grabsterstudios.materialx.model.TimelineItem
import com.grabsterstudios.materialx.model.User
import org.junit.Assert.assertEquals
import org.junit.Test

class NotificationTimesTest {

    private fun note(key: String, ms: Long?) = TimelineItem.Notification(key, null, "x", emptyList(), timestamp = ms?.toString())

    @Test fun snowflakeTime() {
        // Snowflake: (id >> 22) + X's epoch (1288834974657), here a post from 2022-11-14.
        assertEquals(1668447683004L, NotificationTimes.snowflakeMs("1592211101071691776"))
        assertEquals(null, NotificationTimes.snowflakeMs("not-a-number"))
    }

    @Test fun onlyNewerThanWatermark() {
        val items = listOf(note("a", 1_000), note("b", 2_000), note("c", 3_000), note("d", null))
        assertEquals(listOf("c"), NotificationTimes.newer(items, 2_000).map { it.key })
        assertEquals(3_000L, NotificationTimes.newest(items))
    }

    @Test fun sameNotificationNeverRepeats() {
        // A run shows what's new and moves the watermark; the next run with the same items shows nothing,
        // even if X hands back a different entry id for the same event.
        val first = listOf(note("notification-1", 5_000))
        val mark = NotificationTimes.newest(first)!!
        val again = listOf(note("notification-1b", 5_000))
        assertEquals(emptyList<TimelineItem>(), NotificationTimes.newer(again, mark))
    }

    @Test fun mentionsUsePostTime() {
        val user = User(id = "1", handle = "h", name = "n")
        val post = Post(id = "1592211101071691776", author = user, text = "hi", createdAt = "")
        assertEquals(1668447683004L, NotificationTimes.of(TimelineItem.PostItem("tweet-1", post)))
    }
}
