package com.grabsterstudios.materialx.data

import com.grabsterstudios.materialx.model.Post
import com.grabsterstudios.materialx.network.LiveEvents
import com.grabsterstudios.materialx.network.LivePipeline
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Live numbers for the posts on screen, pushed by X as they change (no polling). Screens
 * [watch] the posts they show; while the app is in use, the [LivePipeline] stream follows the
 * most recently shown ones (capped), and each update lands in [counts] and in the likes,
 * reposts and bookmarks every screen already reads ([PostInteractions]).
 */
class LiveCounts(
    pipeline: LivePipeline,
    private val interactions: PostInteractions,
    foreground: StateFlow<Boolean>,
    scope: CoroutineScope,
) {
    /** The newest numbers X pushed for each post (only fields it sent). */
    private val _counts = MutableStateFlow<Map<String, LiveEvents.Engagement>>(emptyMap())
    val counts: StateFlow<Map<String, LiveEvents.Engagement>> = _counts

    /** Is the stream up? If not, an open post falls back to asking every so often. */
    val connected: StateFlow<Boolean> = pipeline.connected

    // Watched posts, most recent last, with how many places show each.
    private val shown = LinkedHashMap<String, Int>()
    private val _watched = MutableStateFlow<Set<String>>(emptySet())

    private val effective: StateFlow<Set<String>> =
        combine(_watched, foreground) { ids, fg -> if (fg) ids else emptySet() }
            .stateIn(scope, SharingStarted.Eagerly, emptySet())

    init {
        scope.launch {
            pipeline.engagements(effective).collect { e ->
                _counts.update { m -> m + (e.postId to merge(m[e.postId], e)) }
                interactions.applyLive(e.postId, e.likes, e.reposts, e.bookmarks)
            }
        }
    }

    /** Starts following [post]'s numbers; call [unwatch] when it leaves the screen. */
    @Synchronized fun watch(post: Post) {
        shown[post.id] = (shown.remove(post.id) ?: 0) + 1
        publish()
    }

    @Synchronized fun unwatch(post: Post) {
        val n = shown[post.id] ?: return
        if (n <= 1) shown.remove(post.id) else shown[post.id] = n - 1
        publish()
    }

    private fun publish() { _watched.value = shown.keys.toList().takeLast(MAX_WATCHED).toSet() }

    /** Drops what was pushed for the previous account. */
    fun reset() { _counts.value = emptyMap() }

    private fun merge(old: LiveEvents.Engagement?, new: LiveEvents.Engagement) = if (old == null) new else new.copy(
        likes = highest(new.likes, old.likes), reposts = highest(new.reposts, old.reposts), replies = highest(new.replies, old.replies),
        quotes = highest(new.quotes, old.quotes), bookmarks = highest(new.bookmarks, old.bookmarks), views = highest(new.views, old.views),
    )

    private companion object {
        /** x.com follows about this many visible posts at once. */
        const val MAX_WATCHED = 40
    }
}

private fun highest(a: Long?, b: Long?): Long? = if (a == null) b else if (b == null) a else maxOf(a, b)

/** [this] with the live numbers X pushed for it, if any. A push can be old: it only raises a number (D87). */
fun Post.withLive(live: LiveEvents.Engagement?): Post = if (live == null) this else copy(
    likeCount = maxOf(likeCount, live.likes ?: 0),
    repostCount = maxOf(repostCount, live.reposts ?: 0),
    replyCount = maxOf(replyCount, live.replies ?: 0),
    quoteCount = maxOf(quoteCount, live.quotes ?: 0),
    bookmarkCount = maxOf(bookmarkCount, live.bookmarks ?: 0),
    viewCount = highest(viewCount, live.views),
)
