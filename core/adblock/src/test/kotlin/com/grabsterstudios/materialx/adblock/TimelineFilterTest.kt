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

    // --- Bug fixes: whole words, quoted posts, real domains ---

    private fun keys(settings: FilterSettings, vararg items: TimelineItem) =
        TimelineFilter(settings).apply(page(*items)).items.map { it.key }

    @Test
    fun mutedWordMatchesWholeWordsOnly() {
        val s = FilterSettings(mutedKeywords = listOf("cat"))
        val out = keys(
            s,
            post("1", "I love my cat!"), post("2", "Education matters"), post("3", "Cats are fine"),
            post("4", "CAT"), post("5", "cat-lover"),
        )
        assertEquals(listOf("tweet-2", "tweet-3"), out)
    }

    @Test
    fun mutedPhraseAndSymbolsStillWork() {
        val s = FilterSettings(mutedKeywords = listOf("big news", "#spoiler", "c++"))
        val out = keys(s, post("1", "BIG NEWS today"), post("2", "no #Spoiler please"), post("3", "I write C++ daily"), post("4", "ok"))
        assertEquals(listOf("tweet-4"), out)
    }

    @Test
    fun blankMutedEntriesAreIgnored() {
        val s = FilterSettings(mutedKeywords = listOf("", "  "), mutedDomains = listOf("", " "))
        assertEquals(listOf("tweet-1"), keys(s, post("1", "hello")))
    }

    private fun quoting(id: String, inner: Post, text: String = "look at this") =
        TimelineItem.PostItem("tweet-$id", Post(id = id, author = user("alice"), text = text, createdAt = "", quoted = inner))

    private fun plain(id: String, text: String, handle: String = "carol") =
        Post(id = id, author = user(handle), text = text, createdAt = "")

    @Test
    fun mutedAccountInsideAQuoteIsHidden() {
        val out = keys(FilterSettings(mutedHandles = listOf("bob")), quoting("1", plain("q1", "hi", handle = "bob")), quoting("2", plain("q2", "hi")))
        assertEquals(listOf("tweet-2"), out)
    }

    @Test
    fun mutedWordInsideAQuoteIsHidden() {
        val out = keys(FilterSettings(mutedKeywords = listOf("spoiler")), quoting("1", plain("q1", "a spoiler!")), quoting("2", plain("q2", "fine")))
        assertEquals(listOf("tweet-2"), out)
    }

    @Test
    fun quoteInsideARepostIsChecked() {
        val inner = plain("q1", "a spoiler!")
        val reposted = Post(id = "r", author = user("dan"), text = "x", createdAt = "", quoted = inner)
        val repost = Post(id = "1", author = user("erin"), text = "", createdAt = "", repostOf = reposted)
        val out = keys(FilterSettings(mutedKeywords = listOf("spoiler")), TimelineItem.PostItem("tweet-1", repost))
        assertEquals(emptyList<String>(), out)
    }

    @Test
    fun mutedDomainMatchesOnlyRealDomains() {
        val s = FilterSettings(mutedDomains = listOf("x.co"))
        val out = keys(
            s,
            post("1", "see x.co/abc"), post("2", "I use x.com a lot"), post("3", "visit blog.x.co now"),
            post("4", "go to notx.co"), post("5", "mail me a@x.co"), post("6", "http://x.co."), post("7", "x.co.uk is different"),
            post("8", "Check X.CO"),
        )
        assertEquals(listOf("tweet-2", "tweet-4", "tweet-5", "tweet-7"), out)
    }

    @Test
    fun mutedDomainAcceptsPastedLinks() {
        assertEquals(listOf("tweet-2"), keys(FilterSettings(mutedDomains = listOf("https://www.x.co/home")), post("1", "see x.co"), post("2", "see x.com")))
    }
}
