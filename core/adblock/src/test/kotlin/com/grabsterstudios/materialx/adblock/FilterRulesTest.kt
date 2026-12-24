package com.grabsterstudios.materialx.adblock

import com.grabsterstudios.materialx.model.Post
import com.grabsterstudios.materialx.model.TimelineItem
import com.grabsterstudios.materialx.model.User
import org.junit.Assert.*
import org.junit.Test

class FilterRulesTest {
    private fun user(h: String) = User(id = h, handle = h, name = h)
    private fun p(id: String, text: String = "hello", by: String = "alice", ad: Boolean = false) =
        Post(id = id, author = user(by), text = text, createdAt = "", promoted = ad)
    private fun item(post: Post) = TimelineItem.PostItem("tweet-${post.id}", post)
    private fun chain(vararg posts: Post) = TimelineItem.Thread("chain-${posts[0].id}", posts.toList())
    private fun rule(value: String, kind: RuleKind = RuleKind.Word, action: RuleAction = RuleAction.Hide, expires: Long? = null, on: Boolean = true) =
        FilterRule("r-$value", kind, value, action, expires, on)
    private fun filter(vararg rules: FilterRule, now: Long = 1000) = TimelineFilter(FilterSettings(rules = rules.toList()), now)
    private fun Filtered.ids() = items.flatMap { i -> when (i) { is TimelineItem.PostItem -> listOf(i.post.id); is TimelineItem.Thread -> i.posts.map { it.id }; else -> listOf(i.key) } }

    @Test fun oldMutesBecomeRulesOnce() {
        val old = FilterSettings(
            mutedKeywords = listOf("Cat", " "), mutedHandles = listOf("@Bob"), mutedDomains = listOf("https://www.x.co/a", "reddit"),
            mutedRegex = listOf("a+b"), blockWhoToFollow = true, rules = listOf(rule("cat")),
        )
        val s = old.migrated()
        assertEquals(listOf("cat", "a+b", "Bob", "x.co", "reddit"), s.rules.map { it.value })
        assertEquals(RuleKind.Word, s.rules.last().kind)
        assertTrue(s.blockWhoToFollow && s.mutedKeywords.isEmpty() && s.mutedDomains.isEmpty())
        assertEquals(s, s.migrated())
        assertEquals(s, old.migrated())
    }

    @Test fun expiredAndSwitchedOffRulesDoNothing() {
        val items = listOf(item(p("1", "one")), item(p("2", "two")), item(p("3", "three")))
        val f = filter(rule("one", expires = 1000), rule("two", expires = 1001), rule("three", on = false))
        assertEquals(listOf("1", "3"), f.filter(items).ids())
    }

    @Test fun collapseKeepsThePostAndSaysWhy() {
        val out = filter(rule("cat", action = RuleAction.Collapse)).filter(listOf(item(p("1", "cat")), item(p("2"))))
        assertEquals(listOf("1", "2"), out.ids())
        assertEquals("cat", out.collapsed["1"]?.value)
        assertEquals(listOf(FilterHit("1", "r-cat")), out.hits)
    }

    @Test fun hideWinsOverCollapse() {
        val f = filter(rule("cat", action = RuleAction.Collapse), rule("dog"))
        assertTrue(f.filter(listOf(item(p("1", "cat dog")))).items.isEmpty())
        assertTrue(f.filter(listOf(chain(p("1", "cat"), p("2", "dog")))).items.isEmpty())
    }

    @Test fun rulesStayOutOfProfilesAndBookmarksButAdsDoNot() {
        val out = filter(rule("bob", RuleKind.Account)).filter(listOf(item(p("1", by = "bob")), item(p("2", ad = true))), FilterScope.AdsOnly)
        assertEquals(listOf("1"), out.ids())
        assertEquals(listOf(FilterHit("tweet-2", null)), out.hits)
    }

    @Test fun aFeedChainGoesAsAWhole() {
        assertTrue(filter(rule("cat")).filter(listOf(chain(p("1"), p("2", "cat")))).items.isEmpty())
    }

    @Test fun openedPostAlwaysShows() {
        val f = filter(rule("cat"), rule("bob", RuleKind.Account))
        val items = listOf(item(p("0", "cat")), item(p("1", "cat", by = "bob")), item(p("2", "cat")), chain(p("3"), p("4", "cat"), p("5")))
        val out = f.filter(items, FilterScope.Replies, "1")
        assertEquals(listOf("0", "1", "3"), out.ids())
        // What it answers is collapsed, not gone.
        assertEquals(setOf("0"), out.collapsed.keys)
        // Even an ad shows when it's the post you opened.
        assertEquals(listOf("9"), f.filter(listOf(item(p("9", ad = true))), FilterScope.Replies, "9").ids())
    }

    @Test fun openedPostInsideAChain() {
        val out = filter(rule("cat")).filter(listOf(chain(p("1", "cat"), p("2", "cat"), p("3"), p("4", "cat"), p("5"))), FilterScope.Replies, "2")
        assertEquals(listOf("1", "2", "3"), out.ids())
        assertEquals(setOf("1"), out.collapsed.keys)
    }

    @Test fun notificationsFromMutedAccounts() {
        val mine = p("m", "my cat", by = "me")
        val a = TimelineItem.Notification("a", "heart_icon", "liked", listOf(user("bob")), mine)
        val b = TimelineItem.Notification("b", "heart_icon", "liked", listOf(user("bob"), user("carol")), mine)
        val out = filter(rule("bob", RuleKind.Account), rule("cat")).filter(listOf(a, b))
        assertEquals(listOf("b"), out.ids())
    }

    @Test fun valuesAreCleaned() {
        assertEquals("bob_1", FilterRule.clean(RuleKind.Account, " @bob_1 "))
        assertEquals("bob", FilterRule.clean(RuleKind.Account, "https://x.com/bob"))
        assertNull(FilterRule.clean(RuleKind.Account, "bob smith"))
        assertEquals("example.com", FilterRule.clean(RuleKind.Website, "https://www.Example.com/page"))
        assertNull(FilterRule.clean(RuleKind.Website, "example"))
        assertNull(FilterRule.clean(RuleKind.Word, "  "))
    }

    @Test fun patterns() {
        assertNull(FilterRule.patternError("crypto\\s?giveaway"))
        assertNotNull(FilterRule.patternError("(unclosed"))
        assertNotNull(FilterRule.patternError("a*"))
        assertTrue(FilterRule.patternError("a(?=b)")!!.contains("Look-ahead"))
        assertTrue(FilterRule.patternError("(a)\\1")!!.contains("Back-references"))
        assertTrue(FilterRule.matches("^GM\\b", "gm friends"))
    }

    /** With a backtracking engine this takes longer than the universe has been around. */
    @Test(timeout = 5000) fun noPatternCanHang() {
        val evil = rule("(a+)+$", RuleKind.Pattern)
        assertEquals(1, filter(evil).filter(listOf(item(p("1", "a".repeat(20_000) + "!")))).items.size)
    }

    @Test fun editingARuleKeepsItsPlace() {
        val s = FilterSettings(rules = listOf(rule("a"), rule("b"), rule("c")))
        assertEquals(listOf("a", "x", "c"), s.withRule(rule("x").copy(id = "r-b")).rules.map { it.value })
        assertEquals(listOf("new", "a", "b", "c"), s.withRule(rule("new")).rules.map { it.value })
        // The same word again updates the rule instead of doubling it.
        assertEquals(listOf(RuleAction.Hide, RuleAction.Collapse, RuleAction.Hide), s.withRule(rule("B", action = RuleAction.Collapse)).rules.map { it.action })
        // Renamed to one that exists: only one is left.
        assertEquals(listOf("b", "c"), s.withRule(rule("c").copy(id = "r-a")).rules.map { it.value }.sorted())
    }

    @Test fun backupRoundTrip() {
        val s = FilterSettings(blockWhoToFollow = true, rules = listOf(rule("cat", expires = 5), rule("a+b", RuleKind.Pattern, RuleAction.Collapse)),
            webLists = listOf(WebList.BUILT_IN[0].copy(enabled = true), WebList.BUILT_IN[1], WebList("u", "Mine", "https://example.com/l.txt", true)))
        val back = FilterBackup.read(FilterBackup.write(s))
        assertEquals(0, back.skipped)
        assertEquals(s, FilterBackup.replace(FilterSettings(), back))
        val merged = FilterBackup.merge(FilterSettings(rules = listOf(rule("CAT"), rule("dog"))), back)
        assertEquals(listOf("CAT", "dog", "a+b"), merged.rules.map { it.value })
        assertEquals(3, merged.webLists.size)
        assertFalse(merged.blockWhoToFollow)
    }

    @Test fun badBackupsAreRefused() {
        for (bad in listOf("", "{}", "{\"a\":1}", "{broken", "<html>", "[1,2]", "PNG\u0000x", """{"app":"Other","settings":{}}""", """{"app":"MaterialX filters","version":99,"settings":{}}""")) {
            assertThrows(bad, IllegalArgumentException::class.java) { FilterBackup.read(bad) }
        }
    }

    @Test fun unusableEntriesInABackupAreSkipped() {
        val s = FilterSettings(rules = listOf(rule("ok"), rule("(bad", RuleKind.Pattern), rule("no dot", RuleKind.Website)), webLists = listOf(WebList("h", "Plain", "http://example.com/l.txt", true)))
        val back = FilterBackup.read(FilterBackup.write(s))
        assertEquals(listOf("ok"), back.rules.map { it.value })
        assertTrue(back.webLists.isEmpty())
        assertEquals(3, back.skipped)
    }

    @Test fun plainWordListImports() {
        val i = FilterBackup.read("spoiler\n\n  big news \nSpoiler\n")
        assertEquals(listOf("spoiler", "big news"), i.rules.map { it.value })
        assertNull(i.settings)
    }
}
