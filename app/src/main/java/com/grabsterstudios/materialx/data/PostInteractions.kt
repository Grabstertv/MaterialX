package com.grabsterstudios.materialx.data

import android.os.SystemClock
import com.grabsterstudios.materialx.model.Post
import com.grabsterstudios.materialx.model.ReplyControl
import com.grabsterstudios.materialx.model.User
import com.grabsterstudios.materialx.network.XRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What [PostInteractions] sends to X. */
interface PostWrites {
    suspend fun setLiked(post: Post, on: Boolean)
    suspend fun setReposted(post: Post, on: Boolean)
    suspend fun setBookmarked(post: Post, on: Boolean)
    suspend fun setFollowing(user: User, on: Boolean)
    suspend fun setReplyControl(id: String, control: ReplyControl)
}

class RepoWrites(private val repo: XRepository) : PostWrites {
    override suspend fun setLiked(post: Post, on: Boolean) = repo.setLiked(post, on)
    override suspend fun setReposted(post: Post, on: Boolean) = repo.setReposted(post, on)
    override suspend fun setBookmarked(post: Post, on: Boolean) = repo.setBookmarked(post, on)
    override suspend fun setFollowing(user: User, on: Boolean) = repo.setFollowing(user, on)
    override suspend fun setReplyControl(id: String, control: ReplyControl) = repo.setReplyControl(id, control)
}

/**
 * App-wide optimistic state for likes, reposts, bookmarks and follows, so a change made on one
 * screen shows on every other screen at once. Failed calls roll back and emit a message.
 *
 * Each button of a post stands on its own (D87): it sends one write at a time, puts back only
 * itself, and older numbers arriving from X around your tap don't undo it. Main thread only.
 */
class PostInteractions(
    private val x: PostWrites,
    private val scope: CoroutineScope,
    private val clock: () -> Long = SystemClock::elapsedRealtime,
) {

    data class PostState(
        val liked: Boolean, val likeCount: Long,
        val reposted: Boolean, val repostCount: Long,
        val bookmarked: Boolean, val bookmarkCount: Long,
    )

    private enum class Button(val label: String) { Like("like"), Repost("repost"), Bookmark("bookmark") }

    /** Your own change to one button: what X has, what you want, and when X last confirmed it. */
    private class Own(var onX: Boolean, var wanted: Boolean) {
        var job: Job? = null
        var settledAt: Long? = null
    }

    private val own = HashMap<Pair<String, Button>, Own>()

    private val _posts = MutableStateFlow<Map<String, PostState>>(emptyMap())
    val posts: StateFlow<Map<String, PostState>> = _posts

    private val _follows = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    val follows: StateFlow<Map<String, Boolean>> = _follows

    private val _replyControls = MutableStateFlow<Map<String, com.grabsterstudios.materialx.model.ReplyControl>>(emptyMap())
    val replyControls: StateFlow<Map<String, com.grabsterstudios.materialx.model.ReplyControl>> = _replyControls

    /** Optimistic state belongs to one account: drop it when switching. */
    fun reset() { own.clear(); _posts.value = emptyMap(); _follows.value = emptyMap(); _replyControls.value = emptyMap() }

    fun replyControlOf(post: Post): com.grabsterstudios.materialx.model.ReplyControl = _replyControls.value[post.id] ?: post.replyControl

    /** Who can reply to the viewer's own [post], changed at once and put back if X refuses. */
    fun setReplyControl(post: Post, control: com.grabsterstudios.materialx.model.ReplyControl, onDone: (() -> Unit)? = null) {
        val before = replyControlOf(post)
        if (before == control) return
        _replyControls.update { it + (post.id to control) }
        scope.launch {
            runCatching { x.setReplyControl(post.id, control) }
                .onSuccess { onDone?.invoke() }
                .onFailure {
                    _replyControls.update { m -> m + (post.id to before) }
                    _errors.tryEmit(Failure("Couldn't change who can reply") { setReplyControl(post, control, onDone) })
                }
        }
    }

    /** Something that didn't go through; [retry] tries it again (offered as Retry). */
    data class Failure(val text: String, val retry: (() -> Unit)? = null)

    private val _errors = MutableSharedFlow<Failure>(extraBufferCapacity = 4)
    val errors: SharedFlow<Failure> = _errors

    fun stateOf(post: Post): PostState = _posts.value[post.id] ?: post.asState()

    private fun Post.asState() = PostState(liked, likeCount, reposted, repostCount, bookmarked, bookmarkCount)

    private fun PostState.on(b: Button) = when (b) { Button.Like -> liked; Button.Repost -> reposted; Button.Bookmark -> bookmarked }

    private fun PostState.count(b: Button) = when (b) { Button.Like -> likeCount; Button.Repost -> repostCount; Button.Bookmark -> bookmarkCount }

    private fun PostState.with(b: Button, on: Boolean, count: Long) = when (b) {
        Button.Like -> copy(liked = on, likeCount = count)
        Button.Repost -> copy(reposted = on, repostCount = count)
        Button.Bookmark -> copy(bookmarked = on, bookmarkCount = count)
    }

    /** Your change is on its way, or so fresh that what X sends may be from before it. */
    private fun held(id: String, b: Button): Boolean {
        val o = own[id to b] ?: return false
        return o.job?.isActive == true || o.settledAt?.let { clock() - it < HOLD_MS } == true
    }

    /** Fresh numbers from X for [post] (live counts on a thread page): every screen shows them. */
    fun refresh(post: Post) = _posts.update { m ->
        val fresh = post.asState()
        val cur = m[post.id]
        m + (post.id to if (cur == null) fresh else Button.entries.fold(fresh) { s, b -> if (held(post.id, b)) s.with(b, cur.on(b), cur.count(b)) else s })
    }

    /**
     * Numbers X pushed live, for posts already held here. They can be older than what's shown, so
     * they only ever raise a count, as on x.com (issue #31: a like went up and straight down again).
     */
    fun applyLive(id: String, likes: Long?, reposts: Long?, bookmarks: Long?) = _posts.update { m ->
        val cur = m[id] ?: return@update m
        val pushed = mapOf(Button.Like to likes, Button.Repost to reposts, Button.Bookmark to bookmarks)
        m + (id to pushed.entries.fold(cur) { s, (b, n) -> if (n == null || n <= s.count(b) || held(id, b)) s else s.with(b, s.on(b), n) })
    }

    fun toggleLike(post: Post) = set(post, Button.Like, !stateOf(post).liked)
    fun toggleRepost(post: Post) = set(post, Button.Repost, !stateOf(post).reposted)
    fun toggleBookmark(post: Post) = set(post, Button.Bookmark, !stateOf(post).bookmarked)

    /** Shows [b] as [on] and moves its count by one. */
    private fun show(post: Post, b: Button, on: Boolean) = _posts.update { m ->
        val s = m[post.id] ?: post.asState()
        if (s.on(b) == on) m else m + (post.id to s.with(b, on, (s.count(b) + if (on) 1 else -1).coerceAtLeast(0)))
    }

    private fun set(post: Post, b: Button, on: Boolean) {
        val before = stateOf(post).on(b)
        if (before == on) return
        show(post, b, on)
        val key = post.id to b
        val o = own.getOrPut(key) { Own(onX = before, wanted = on) }
        o.wanted = on
        // One write at a time: the one on its way sees the change of mind when it lands.
        if (o.job?.isActive == true) return
        o.onX = before
        o.job = scope.launch {
            // Another account took over (reset): nothing more goes out, nothing here is touched.
            while (o.wanted != o.onX && own[key] === o) {
                val next = o.wanted
                val sent = runCatching { write(post, b, next) }
                if (own[key] !== o) return@launch
                if (sent.isSuccess) { o.onX = next; continue }
                if (o.wanted != next) continue
                o.wanted = o.onX
                show(post, b, o.onX)
                _errors.tryEmit(Failure("Couldn't update ${b.label}") { set(post, b, next) })
            }
            o.settledAt = clock()
        }
    }

    private suspend fun write(post: Post, b: Button, on: Boolean) = when (b) {
        Button.Like -> x.setLiked(post, on)
        Button.Repost -> x.setReposted(post, on)
        Button.Bookmark -> x.setBookmarked(post, on)
    }

    fun isFollowing(user: User): Boolean = _follows.value[user.id] ?: user.following

    fun toggleFollow(user: User) {
        val before = isFollowing(user)
        _follows.update { it + (user.id to !before) }
        scope.launch {
            runCatching { x.setFollowing(user, !before) }.onFailure {
                _follows.update { m -> m + (user.id to before) }
                _errors.tryEmit(Failure("Couldn't ${if (before) "unfollow" else "follow"} @${user.handle}") { toggleFollow(user) })
            }
        }
    }

    private companion object {
        /** How long after your change X's numbers may still be from before it. */
        const val HOLD_MS = 10_000L
    }
}
