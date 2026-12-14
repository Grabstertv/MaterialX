package com.grabsterstudios.materialx.adblock

import com.grabsterstudios.materialx.model.Post
import com.grabsterstudios.materialx.model.TimelineItem
import com.grabsterstudios.materialx.model.TimelinePage
import kotlinx.serialization.Serializable

/** What the native (API-level) ad blocker removes. Every switch is user-toggleable. */
@Serializable
data class FilterSettings(
    val blockPromotedPosts: Boolean = true,
    val blockPromotedAccounts: Boolean = true,
    val blockPromotedTrends: Boolean = true,
    val blockWhoToFollow: Boolean = false,
    val blockUnsupportedInserts: Boolean = true,
    val mutedKeywords: List<String> = emptyList(),
    val mutedRegex: List<String> = emptyList(),
    val mutedHandles: List<String> = emptyList(),
    val mutedDomains: List<String> = emptyList(),
)

/**
 * Removes ads and unwanted inserts from a parsed timeline page. Pure function, so it's easy to test.
 * Phase 7 extends this with collapse-instead-of-hide and per-rule stats.
 */
class TimelineFilter(private val settings: FilterSettings) {

    private val regexes = settings.mutedRegex.mapNotNull { runCatching { Regex(it, RegexOption.IGNORE_CASE) }.getOrNull() }
    private val keywords = settings.mutedKeywords.map { it.lowercase() }.filter { it.isNotBlank() }
    private val handles = settings.mutedHandles.map { it.removePrefix("@").lowercase() }.toSet()
    private val domains = settings.mutedDomains.map { it.lowercase().removePrefix("www.") }

    fun apply(page: TimelinePage): TimelinePage {
        var blocked = 0
        val items = page.items.mapNotNull { item ->
            val keep = when (item) {
                is TimelineItem.PostItem -> keepPost(item.post)
                is TimelineItem.Thread -> item.posts.all(::keepPost)
                is TimelineItem.UserItem -> !(settings.blockPromotedAccounts && item.promoted) &&
                    !(settings.blockWhoToFollow && item.moduleKind?.startsWith("who-to-follow") == true)
                is TimelineItem.Trend -> !(settings.blockPromotedTrends && item.promoted)
                is TimelineItem.Unsupported -> !settings.blockUnsupportedInserts
                is TimelineItem.Notification -> true
                is TimelineItem.CommunityItem -> true
                is TimelineItem.ListItem -> true
            } && !(settings.blockPromotedPosts && isPromotedEntry(item.key))
            if (keep) item else { blocked++; null }
        }
        return page.copy(items = items, blockedCount = page.blockedCount + blocked)
    }

    private fun keepPost(post: Post): Boolean {
        if (settings.blockPromotedPosts && post.promoted) return false
        val target = post.repostOf ?: post
        if (target.author.handle.lowercase() in handles || post.author.handle.lowercase() in handles) return false
        val text = target.text.lowercase()
        if (keywords.any { it in text }) return false
        if (regexes.any { it.containsMatchIn(target.text) }) return false
        val cardDomain = target.card?.domain?.lowercase()?.removePrefix("www.")
        if (cardDomain != null && domains.any { cardDomain == it || cardDomain.endsWith(".$it") }) return false
        if (domains.any { d -> text.contains(d) }) return false
        return true
    }

    companion object {
        /** entryIds the server uses for ads, e.g. `promoted-tweet-123-abc`. */
        fun isPromotedEntry(entryId: String) = entryId.startsWith("promoted-") || entryId.contains("-promoted-")
    }
}
