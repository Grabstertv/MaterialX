package com.grabsterstudios.materialx.ui.post

import com.grabsterstudios.materialx.model.Post

/**
 * How one post of a reply group sits on a thread page, so a reader can follow who answers whom.
 *
 * @property depth indentation level: 0 for a straight chain, +1 each time the conversation
 *   branches (a reply to a post that isn't the one right above it), at most [MAX_DEPTH].
 * @property connectedAbove the post right above is its parent: a connector line joins them.
 * @property replyingTo shown as "Replying to @x" when the parent isn't the post right above (or
 *   isn't in the group at all), so a reply never looks like a continuation.
 * @property byAuthor written by the author of the post the page is about.
 */
data class ReplyPlacement(val depth: Int, val connectedAbove: Boolean, val replyingTo: String?, val byAuthor: Boolean)

const val MAX_DEPTH = 3

/** Places each post of a reply group (in X's order) under the page's post [focal]. */
fun placeReplies(posts: List<Post>, focal: Post): List<ReplyPlacement> {
    val depthById = HashMap<String, Int>()
    return posts.mapIndexed { i, p ->
        val above = posts.getOrNull(i - 1)
        val parent = p.inReplyToId
        val connected = above != null && parent == above.id
        val depth = when {
            parent == null || parent == focal.id -> 0
            connected -> depthById[above!!.id] ?: 0
            parent in depthById -> (depthById.getValue(parent) + 1).coerceAtMost(MAX_DEPTH)
            else -> if (i == 0) 0 else 1
        }
        depthById[p.id] = depth
        val replyingTo = p.inReplyToHandle.takeIf { !connected && parent != null && parent != focal.id }
        ReplyPlacement(depth, connected, replyingTo, p.author.id == focal.author.id)
    }
}

/** [fresh] with each count the higher of the two copies (counts only grow; copies arrive out of order). */
fun newestCounts(old: Post?, fresh: Post): Post = if (old == null || old.id != fresh.id) fresh else fresh.copy(
    replyCount = maxOf(old.replyCount, fresh.replyCount),
    repostCount = maxOf(old.repostCount, fresh.repostCount),
    likeCount = maxOf(old.likeCount, fresh.likeCount),
    quoteCount = maxOf(old.quoteCount, fresh.quoteCount),
    bookmarkCount = maxOf(old.bookmarkCount, fresh.bookmarkCount),
    viewCount = listOfNotNull(old.viewCount, fresh.viewCount).maxOrNull(),
)

/**
 * Joins a reply group onto the one above when its first post answers that group's last post (X
 * sometimes sends an answer as its own entry right below what it answers), so the two read as
 * one connected conversation. Keys stay those of the first group.
 */
fun joinAnswers(groups: List<Pair<String, List<Post>>>): List<Pair<String, List<Post>>> {
    val out = ArrayList<Pair<String, List<Post>>>()
    for (g in groups) {
        val last = out.lastOrNull()
        if (last != null && g.second.firstOrNull()?.inReplyToId == last.second.last().id) out[out.lastIndex] = last.first to (last.second + g.second)
        else out += g
    }
    return out
}
