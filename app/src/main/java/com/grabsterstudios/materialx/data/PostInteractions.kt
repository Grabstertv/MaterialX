package com.grabsterstudios.materialx.data

import com.grabsterstudios.materialx.model.Post
import com.grabsterstudios.materialx.model.User
import com.grabsterstudios.materialx.network.XRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * App-wide optimistic state for likes, reposts, bookmarks and follows, so a change made on one
 * screen shows on every other screen at once. Failed calls roll back and emit a message.
 */
class PostInteractions(private val repo: XRepository, private val scope: CoroutineScope) {

    data class PostState(
        val liked: Boolean, val likeCount: Long,
        val reposted: Boolean, val repostCount: Long,
        val bookmarked: Boolean, val bookmarkCount: Long,
    )

    private val _posts = MutableStateFlow<Map<String, PostState>>(emptyMap())
    val posts: StateFlow<Map<String, PostState>> = _posts

    private val _follows = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    val follows: StateFlow<Map<String, Boolean>> = _follows

    private val _replyControls = MutableStateFlow<Map<String, com.grabsterstudios.materialx.model.ReplyControl>>(emptyMap())
    val replyControls: StateFlow<Map<String, com.grabsterstudios.materialx.model.ReplyControl>> = _replyControls

    /** Optimistic state belongs to one account: drop it when switching. */
    fun reset() { _posts.value = emptyMap(); _follows.value = emptyMap(); _replyControls.value = emptyMap() }

    fun replyControlOf(post: Post): com.grabsterstudios.materialx.model.ReplyControl = _replyControls.value[post.id] ?: post.replyControl

    /** Who can reply to the viewer's own [post], changed at once and put back if X refuses. */
    fun setReplyControl(post: Post, control: com.grabsterstudios.materialx.model.ReplyControl, onDone: (() -> Unit)? = null) {
        val before = replyControlOf(post)
        if (before == control) return
        _replyControls.update { it + (post.id to control) }
        scope.launch {
            runCatching { repo.setReplyControl(post.id, control) }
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

    fun stateOf(post: Post): PostState = _posts.value[post.id] ?: PostState(
        post.liked, post.likeCount, post.reposted, post.repostCount, post.bookmarked, post.bookmarkCount,
    )

    /** Fresh numbers from X for [post] (live counts on a thread page): every screen shows them. */
    fun refresh(post: Post) = _posts.update {
        it + (post.id to PostState(post.liked, post.likeCount, post.reposted, post.repostCount, post.bookmarked, post.bookmarkCount))
    }

    /** Numbers X pushed live: updates counts already held here (your own like/repost state stays). */
    fun applyLive(id: String, likes: Long?, reposts: Long?, bookmarks: Long?) = _posts.update { m ->
        val cur = m[id] ?: return@update m
        m + (id to cur.copy(
            likeCount = likes ?: cur.likeCount,
            repostCount = reposts ?: cur.repostCount,
            bookmarkCount = bookmarks ?: cur.bookmarkCount,
        ))
    }

    fun toggleLike(post: Post): Unit = mutate(post, "like", { toggleLike(post) }, { it.copy(liked = !it.liked, likeCount = it.likeCount + if (it.liked) -1 else 1) }) {
        repo.setLiked(post, it.liked)
    }

    fun toggleRepost(post: Post): Unit = mutate(post, "repost", { toggleRepost(post) }, { it.copy(reposted = !it.reposted, repostCount = it.repostCount + if (it.reposted) -1 else 1) }) {
        repo.setReposted(post, it.reposted)
    }

    fun toggleBookmark(post: Post): Unit = mutate(post, "bookmark", { toggleBookmark(post) }, { it.copy(bookmarked = !it.bookmarked, bookmarkCount = it.bookmarkCount + if (it.bookmarked) -1 else 1) }) {
        repo.setBookmarked(post, it.bookmarked)
    }

    fun isFollowing(user: User): Boolean = _follows.value[user.id] ?: user.following

    fun toggleFollow(user: User) {
        val before = isFollowing(user)
        _follows.update { it + (user.id to !before) }
        scope.launch {
            runCatching { repo.setFollowing(user, !before) }.onFailure {
                _follows.update { m -> m + (user.id to before) }
                _errors.tryEmit(Failure("Couldn't ${if (before) "unfollow" else "follow"} @${user.handle}") { toggleFollow(user) })
            }
        }
    }

    private fun mutate(post: Post, what: String, retry: () -> Unit, change: (PostState) -> PostState, call: suspend (PostState) -> Unit) {
        val before = stateOf(post)
        val after = change(before)
        _posts.update { it + (post.id to after) }
        scope.launch {
            runCatching { call(after) }.onFailure {
                _posts.update { m -> m + (post.id to before) }
                _errors.tryEmit(Failure("Couldn't update $what", retry))
            }
        }
    }
}
