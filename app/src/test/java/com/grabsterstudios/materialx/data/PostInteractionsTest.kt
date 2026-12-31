package com.grabsterstudios.materialx.data

import com.grabsterstudios.materialx.model.Post
import com.grabsterstudios.materialx.model.ReplyControl
import com.grabsterstudios.materialx.model.User
import com.grabsterstudios.materialx.network.LiveEvents
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Your likes, reposts and bookmarks against slow, late and refused answers (issue #31). */
@OptIn(ExperimentalCoroutinesApi::class)
class PostInteractionsTest {
    private val post = Post(id = "1", author = User(id = "a", handle = "a", name = "a"), text = "", createdAt = "", likeCount = 10, repostCount = 5, bookmarkCount = 2)

    /** X, answering when told to. */
    private class FakeX : PostWrites {
        val calls = ArrayList<Pair<String, CompletableDeferred<Unit>>>()
        private suspend fun call(what: String) = CompletableDeferred<Unit>().also { calls += what to it }.await()
        override suspend fun setLiked(post: Post, on: Boolean) = call(if (on) "like" else "unlike")
        override suspend fun setReposted(post: Post, on: Boolean) = call(if (on) "repost" else "unrepost")
        override suspend fun setBookmarked(post: Post, on: Boolean) = call(if (on) "bookmark" else "unbookmark")
        override suspend fun setFollowing(user: User, on: Boolean) = call("follow")
        override suspend fun setReplyControl(id: String, control: ReplyControl) = call("control")
        fun names() = calls.map { it.first }
        fun ok(i: Int) = calls[i].second.complete(Unit)
        fun fail(i: Int) = calls[i].second.completeExceptionally(IllegalStateException("no"))
    }

    private val x = FakeX()
    private var now = 0L

    private fun test(body: suspend TestScope.(PostInteractions) -> Unit) = runTest(UnconfinedTestDispatcher()) { body(PostInteractions(x, backgroundScope) { now }) }
    private fun PostInteractions.like() = stateOf(post).let { it.liked to it.likeCount }

    @Test fun aLateLiveNumberDoesNotUndoTheLike() = test { p ->
        p.toggleLike(post)
        assertEquals(true to 11L, p.like())
        p.applyLive("1", likes = 10, reposts = null, bookmarks = null) // from before the like
        assertEquals(true to 11L, p.like())
        x.ok(0)
        p.applyLive("1", likes = 10, reposts = null, bookmarks = null)
        assertEquals(true to 11L, p.like())
        now = 60_000
        p.applyLive("1", likes = 10, reposts = null, bookmarks = null)
        assertEquals(true to 11L, p.like())
        p.applyLive("1", likes = 14, reposts = 6, bookmarks = null)
        assertEquals(true to 14L, p.like())
        assertEquals(6L, p.stateOf(post).repostCount)
    }

    @Test fun aLateLiveNumberDoesNotUndoTheUnlike() = test { p ->
        val liked = post.copy(liked = true)
        p.toggleLike(liked)
        x.ok(0)
        p.applyLive("1", likes = 10, reposts = null, bookmarks = null)
        assertEquals(false to 9L, p.like())
    }

    @Test fun anOlderCopyOfThePostDoesNotUndoTheLike() = test { p ->
        p.toggleLike(post)
        p.refresh(post.copy(repostCount = 7)) // asked for before the like
        assertEquals(true to 11L, p.like())
        assertEquals(7L, p.stateOf(post).repostCount) // the other buttons take the new numbers
        x.ok(0)
        p.refresh(post)
        assertEquals(true to 11L, p.like())
        now = 60_000
        p.refresh(post.copy(liked = false, likeCount = 9)) // unliked somewhere else since
        assertEquals(false to 9L, p.like())
    }

    @Test fun aRefusedLikeIsPutBackAndCanBeTriedAgain() = test { p ->
        val failures = ArrayList<PostInteractions.Failure>()
        backgroundScope.launch { p.errors.toList(failures) }
        p.toggleLike(post)
        x.fail(0)
        assertEquals(false to 10L, p.like())
        assertEquals("Couldn't update like", failures.single().text)
        failures.single().retry!!()
        assertEquals(true to 11L, p.like())
        x.ok(1)
        assertEquals(listOf("like", "like"), x.names())
        assertEquals(true to 11L, p.like())
    }

    @Test fun aFailedBookmarkLeavesTheLikeAlone() = test { p ->
        p.toggleBookmark(post)
        p.toggleLike(post)
        x.ok(1)
        x.fail(0)
        val s = p.stateOf(post)
        assertEquals(true to 11L, p.like())
        assertFalse(s.bookmarked)
        assertEquals(2L, s.bookmarkCount)
    }

    @Test fun quickTapsGoOutOneAtATimeAndEndWhereYouLeftThem() = test { p ->
        p.toggleLike(post)
        p.toggleLike(post)
        assertEquals(listOf("like"), x.names()) // the second waits for the first
        assertEquals(false to 10L, p.like())
        x.ok(0)
        assertEquals(listOf("like", "unlike"), x.names())
        x.ok(1)
        assertEquals(false to 10L, p.like())
    }

    @Test fun aChangeOfMindAfterAFailureNeedsNoCall() = test { p ->
        p.toggleLike(post)
        p.toggleLike(post)
        x.fail(0) // X never had the like, and you don't want it any more
        assertEquals(listOf("like"), x.names())
        assertEquals(false to 10L, p.like())
        p.toggleLike(post)
        assertEquals(listOf("like", "like"), x.names())
    }

    @Test fun anotherAccountGetsNothingFromTheLast() = test { p ->
        p.toggleLike(post)
        p.toggleLike(post)
        p.reset()
        x.ok(0)
        assertEquals(listOf("like"), x.names()) // the unlike would have gone out as the new account
        assertEquals(false to 10L, p.like())
        assertTrue(p.posts.value.isEmpty())
    }

    @Test fun liveNumbersOnlyRaiseWhatACardShows() {
        val live = LiveEvents.Engagement("1", likes = 9, reposts = 8, views = 100)
        val shown = post.withLive(live)
        assertEquals(10L, shown.likeCount)
        assertEquals(8L, shown.repostCount)
        assertEquals(100L, shown.viewCount)
        assertEquals(200L, post.copy(viewCount = 200).withLive(live).viewCount)
    }
}
