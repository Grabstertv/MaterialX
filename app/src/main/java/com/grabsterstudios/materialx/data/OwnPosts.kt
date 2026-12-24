package com.grabsterstudios.materialx.data

import com.grabsterstudios.materialx.model.Post
import com.grabsterstudios.materialx.model.User
import com.grabsterstudios.materialx.network.XRepository
import com.grabsterstudios.materialx.network.setHighlighted
import com.grabsterstudios.materialx.network.setPinnedPost
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Pinning and highlighting the viewer's own posts on their profile (D82). */
class OwnPosts(private val repo: XRepository, private val scope: CoroutineScope, private val viewer: MutableStateFlow<User?>) {
    private val _highlighted = MutableStateFlow<Set<String>>(emptySet())

    /** Posts known to be highlighted: seen on the Highlights tab, or highlighted here. X doesn't say on the post itself. */
    val highlighted: StateFlow<Set<String>> = _highlighted

    private val _changes = MutableStateFlow(0)

    /** Goes up after each change, so your open profile loads its posts again. */
    val changes: StateFlow<Int> = _changes

    fun reset() { _highlighted.value = emptySet() }

    fun sawHighlights(ids: List<String>) { if (!_highlighted.value.containsAll(ids)) _highlighted.update { it + ids } }

    fun setPinned(post: Post, on: Boolean, done: (Boolean) -> Unit) = change(done, { repo.setPinnedPost(post.id, on) }) {
        viewer.update { it?.copy(pinnedIds = if (on) listOf(post.id) else it.pinnedIds - post.id) }
    }

    fun setHighlighted(post: Post, on: Boolean, done: (Boolean) -> Unit) = change(done, { repo.setHighlighted(post.id, on) }) {
        _highlighted.update { if (on) it + post.id else it - post.id }
        viewer.update { it?.copy(highlightsCount = (it.highlightsCount + if (on) 1 else -1).coerceAtLeast(0)) }
    }

    private fun change(done: (Boolean) -> Unit, call: suspend () -> Unit, apply: () -> Unit) {
        scope.launch {
            val ok = runCatching { call() }.isSuccess
            if (ok) { apply(); _changes.update { it + 1 } }
            done(ok)
        }
    }
}
