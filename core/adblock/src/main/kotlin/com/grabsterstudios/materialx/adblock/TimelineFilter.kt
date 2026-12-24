package com.grabsterstudios.materialx.adblock

import com.grabsterstudios.materialx.model.Post
import com.grabsterstudios.materialx.model.TimelineItem
import com.grabsterstudios.materialx.model.TimelinePage
import kotlinx.serialization.Serializable

/** What the native (API-level) ad blocker removes, and the user's own rules. */
@Serializable
data class FilterSettings(
    val blockPromotedPosts: Boolean = true,
    val blockPromotedAccounts: Boolean = true,
    val blockPromotedTrends: Boolean = true,
    val blockWhoToFollow: Boolean = false,
    val blockUnsupportedInserts: Boolean = true,
    // Up to 0.11 mutes were plain lists. Only read, by [migrated].
    val mutedKeywords: List<String> = emptyList(),
    val mutedRegex: List<String> = emptyList(),
    val mutedHandles: List<String> = emptyList(),
    val mutedDomains: List<String> = emptyList(),
    val rules: List<FilterRule> = emptyList(),
    val webLists: List<WebList> = WebList.BUILT_IN,
) {
    /** The old mute lists as [rules] (always the same ids, so it can run on every read). */
    fun migrated(): FilterSettings {
        if (mutedKeywords.isEmpty() && mutedRegex.isEmpty() && mutedHandles.isEmpty() && mutedDomains.isEmpty()) return this
        fun List<String>.rules(kind: RuleKind) = mapNotNull { raw ->
            FilterRule.clean(kind, raw)?.let { FilterRule("old-$kind-$it", kind, it) }
        }
        val old = mutedKeywords.rules(RuleKind.Word) + mutedRegex.rules(RuleKind.Pattern) +
            mutedHandles.rules(RuleKind.Account) + mutedDomains.rules(RuleKind.Website) +
            // A "domain" without a dot ("reddit") was matched as text: keep it doing that.
            mutedDomains.filter { FilterRule.clean(RuleKind.Website, it) == null }.rules(RuleKind.Word)
        return copy(
            mutedKeywords = emptyList(), mutedRegex = emptyList(), mutedHandles = emptyList(), mutedDomains = emptyList(),
            rules = (rules + old).distinctBy { it.sameAs },
        )
    }

    /** With [rule] added, or in place of the one with its id or doing the same job. */
    fun withRule(rule: FilterRule): FilterSettings {
        val at = rules.indexOfFirst { it.id == rule.id }.takeIf { it >= 0 } ?: rules.indexOfFirst { it.sameAs == rule.sameAs }
        val rest = rules.filterIndexed { i, r -> i != at && r.sameAs != rule.sameAs }
        val place = if (at < 0) 0 else rules.take(at).count { it.sameAs != rule.sameAs }
        return copy(rules = rest.take(place) + rule + rest.drop(place))
    }
}

/** Where a timeline is shown decides whether the user's rules apply (ads go everywhere). */
enum class FilterScope {
    /** Home, lists, communities, search, Explore, notifications. */
    Feed,
    /** A post's page: the post itself always shows. */
    Replies,
    /** Places opened on purpose: a profile, bookmarks. No user rules. */
    AdsOnly,
}

/** Something taken out of (or collapsed in) a timeline: what it was, and by which rule (null = an ad). */
data class FilterHit(val key: String, val ruleId: String?)

data class Filtered(
    val items: List<TimelineItem>,
    /** Post id → the rule that collapsed it. */
    val collapsed: Map<String, FilterRule>,
    val hits: List<FilterHit>,
)

/**
 * Removes ads, unwanted inserts and what the user's rules match from parsed timeline entries.
 * Pure (time is passed in), so it's easy to test.
 */
class TimelineFilter(settings: FilterSettings, now: Long = System.currentTimeMillis()) {
    private val settings = settings.migrated()

    /** One matcher per rule: does this single post (not what it quotes) match? */
    private class Matcher(val rule: FilterRule, val test: (Post) -> Boolean)

    // Hide wins over Collapse when a post matches both.
    private val matchers = this.settings.rules.filter { it.active(now) }.sortedBy { it.action }.mapNotNull(::matcher)

    val hasRules: Boolean get() = matchers.isNotEmpty()

    private fun matcher(rule: FilterRule): Matcher? {
        val value = FilterRule.clean(rule.kind, rule.value) ?: return null
        return when (rule.kind) {
            RuleKind.Account -> Matcher(rule) { it.author.handle.equals(value, ignoreCase = true) }
            // Whole words only: "cat" matches "my cat!" but not "education".
            RuleKind.Word -> {
                val re = Regex("""(?<![\p{L}\p{N}_])""" + Regex.escape(value) + """(?![\p{L}\p{N}_])""", RegexOption.IGNORE_CASE)
                Matcher(rule) { re.containsMatchIn(it.text) }
            }
            RuleKind.Pattern -> {
                val re = runCatching { FilterRule.compile(value) }.getOrNull() ?: return null
                Matcher(rule) { re.matcher(it.text).find() }
            }
            // Real domains only: "x.co" matches "see x.co/a" or "blog.x.co", but not "x.com" or "notx.co".
            RuleKind.Website -> {
                val re = Regex("""(?<![\w@-])(?:[a-z0-9-]+\.)*""" + Regex.escape(value) + """(?![\w-])(?!\.\w)""", RegexOption.IGNORE_CASE)
                Matcher(rule) { p ->
                    val card = p.card?.domain?.lowercase()?.removePrefix("www.")
                    card != null && (card == value || card.endsWith(".$value")) || re.containsMatchIn(p.text)
                }
            }
        }
    }

    /** The rule matching [post] or anything shown inside it (what it reposts or quotes). */
    fun match(post: Post): FilterRule? {
        if (matchers.isEmpty()) return null
        val shown = shownPosts(post)
        return matchers.firstOrNull { m -> shown.any(m.test) }?.rule
    }

    private fun shownPosts(post: Post): List<Post> =
        listOf(post) + (post.repostOf?.let(::shownPosts) ?: emptyList()) + (post.quoted?.let(::shownPosts) ?: emptyList())

    private fun isAd(item: TimelineItem): Boolean = when (item) {
        is TimelineItem.PostItem -> settings.blockPromotedPosts && item.post.promoted
        is TimelineItem.Thread -> settings.blockPromotedPosts && item.posts.any { it.promoted }
        is TimelineItem.UserItem -> (settings.blockPromotedAccounts && item.promoted) ||
            (settings.blockWhoToFollow && item.moduleKind?.startsWith("who-to-follow") == true)
        is TimelineItem.Trend -> settings.blockPromotedTrends && item.promoted
        is TimelineItem.Unsupported -> settings.blockUnsupportedInserts
        is TimelineItem.Notification, is TimelineItem.CommunityItem, is TimelineItem.ListItem -> false
    } || (settings.blockPromotedPosts && isPromotedEntry(item.key))

    /** [focalId]: the post a [FilterScope.Replies] page is about. */
    fun filter(items: List<TimelineItem>, scope: FilterScope = FilterScope.Feed, focalId: String? = null): Filtered {
        val hits = ArrayList<FilterHit>()
        val collapsed = HashMap<String, FilterRule>()
        val rules = scope != FilterScope.AdsOnly && matchers.isNotEmpty()
        fun hit(post: Post, rule: FilterRule) { hits += FilterHit(post.id, rule.id) }
        fun collapse(post: Post, rule: FilterRule) { hit(post, rule); collapsed[post.id] = rule }

        fun feed(item: TimelineItem): TimelineItem? {
            val posts = when (item) {
                is TimelineItem.PostItem -> listOf(item.post)
                is TimelineItem.Thread -> item.posts
                is TimelineItem.Notification -> return item.takeUnless { n -> notificationRule(n)?.also { hits += FilterHit(n.key, it.id) } != null }
                else -> return item
            }
            // A chain is read as one: any match takes all of it.
            val matches = posts.mapNotNull { p -> match(p)?.let { p to it } }
            val (post, rule) = matches.minByOrNull { it.second.action } ?: return item
            if (rule.action == RuleAction.Hide) { hit(post, rule); return null }
            collapse(post, rule)
            return item
        }

        val focalAt = focalId?.let { id -> items.indexOfFirst { it.posts().any { p -> p.id == id } } } ?: -1
        fun replies(index: Int, item: TimelineItem): TimelineItem? {
            val posts = item.posts().ifEmpty { return item }
            val focalInside = if (index == focalAt) posts.indexOfFirst { it.id == focalId } else if (index < focalAt) Int.MAX_VALUE else -1
            val keep = ArrayList<Post>()
            for ((i, p) in posts.withIndex()) {
                val rule = if (i == focalInside) null else match(p)
                when {
                    rule == null -> keep += p
                    // Above the open post: collapsed at most, so the thread still makes sense.
                    rule.action == RuleAction.Collapse || i < focalInside -> { collapse(p, rule); keep += p }
                    // Below it: the answers to a hidden reply go with it.
                    else -> { hit(p, rule); break }
                }
            }
            return when {
                keep.isEmpty() -> null
                keep.size == posts.size -> item
                item is TimelineItem.Thread -> item.copy(posts = keep)
                else -> item
            }
        }

        val out = items.mapIndexedNotNull { i, item ->
            // The post you opened shows even when it's an ad.
            if (i != focalAt && isAd(item)) { hits += FilterHit(item.key, null); return@mapIndexedNotNull null }
            when {
                !rules -> item
                scope == FilterScope.Replies -> replies(i, item)
                else -> feed(item)
            }
        }
        return Filtered(out, collapsed, hits)
    }

    /** A muted account's like, follow or mention; or a post notification whose post matches. Never your own words. */
    private fun notificationRule(n: TimelineItem.Notification): FilterRule? {
        n.post?.takeIf { p -> n.users.any { it.handle.equals(p.author.handle, ignoreCase = true) } }?.let { p -> match(p)?.let { return it } }
        val accounts = settings.rules.filter { r -> r.kind == RuleKind.Account && matchers.any { it.rule === r } }
        return if (n.users.isEmpty()) null else accounts.firstOrNull { r -> n.users.all { u -> accounts.any { it.value.equals(u.handle, true) } } && n.users.any { it.handle.equals(r.value, true) } }
    }

    fun apply(page: TimelinePage): TimelinePage {
        val f = filter(page.items)
        return page.copy(items = f.items, blockedCount = page.blockedCount + page.items.size - f.items.size)
    }

    companion object {
        private fun TimelineItem.posts(): List<Post> = when (this) {
            is TimelineItem.PostItem -> listOf(post)
            is TimelineItem.Thread -> posts
            else -> emptyList()
        }

        /** entryIds the server uses for ads, e.g. `promoted-tweet-123-abc`. */
        fun isPromotedEntry(entryId: String) = entryId.startsWith("promoted-") || entryId.contains("-promoted-")

        /** "https://www.X.co/path" becomes "x.co". */
        fun cleanDomain(input: String) =
            input.trim().lowercase().substringAfter("://").substringBefore('/').removePrefix("www.")
    }
}
