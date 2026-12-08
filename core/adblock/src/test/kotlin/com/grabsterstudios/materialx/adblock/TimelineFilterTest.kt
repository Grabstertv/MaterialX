package com.grabsterstudios.materialx.adblock

import com.grabsterstudios.materialx.model.Post
import com.grabsterstudios.materialx.model.TimelineItem
import com.grabsterstudios.materialx.model.TimelinePage
import com.grabsterstudios.materialx.model.User
import org.junit.Assert.assertEquals
import org.junit.Test

class TimelineFilterTest {
    private fun user(handle: String) = User(id = handle, handle = handle, name = handle)
    private fun post(id: String, text: String = "hello", handle: String = "alice", promoted: Boolean = false) =
        TimelineItem.PostItem("tweet-$id", Post(id = id, author = user(handle), text = text, createdAt = "", promoted = promoted))

    private fun page(vararg items: TimelineItem) = TimelinePage(items.toList(), null, null)

    @Test
    fun dropsPromotedPostsAndEntries() {
        val out = TimelineFilter(FilterSettings()).apply(
            page(post("1"), post("2", promoted = true), TimelineItem.PostItem("promoted-tweet-3-ab", post("3").post)),
        )
        assertEquals(listOf("tweet-1"), out.items.map { it.key })
        assertEquals(2, out.blockedCount)
    }

    @Test
    fun keepsAdsWhenDisabled() {
        val out = TimelineFilter(FilterSettings(blockPromotedPosts = false)).apply(page(post("1", promoted = true)))
        assertEquals(1, out.items.size)
    }

    @Test
    fun mutesKeywordsHandlesAndRegex() {
        val f = TimelineFilter(
            FilterSettings(mutedKeywords = listOf("Spoiler"), mutedHandles = listOf("@Bob"), mutedRegex = listOf("crypto\\s?giveaway")),
        )
        val out = f.apply(
            page(post("1", "big SPOILER here"), post("2", handle = "bob"), post("3", "Crypto giveaway now"), post("4", "fine")),
        )
        assertEquals(listOf("tweet-4"), out.items.map { it.key })
    }

    @Test
    fun whoToFollowToggle() {
        val wtf = TimelineItem.UserItem("who-to-follow-1-user-2", user("c"), moduleKind = "who-to-follow")
        assertEquals(1, TimelineFilter(FilterSettings()).apply(page(wtf)).items.size)
        assertEquals(0, TimelineFilter(FilterSettings(blockWhoToFollow = true)).apply(page(wtf)).items.size)
    }
}
