package com.grabsterstudios.materialx.ui.timeline

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.grabsterstudios.materialx.adblock.FilterSettings
import com.grabsterstudios.materialx.adblock.TimelineFilter
import com.grabsterstudios.materialx.model.TimelineItem
import com.grabsterstudios.materialx.model.TimelinePage
import com.grabsterstudios.materialx.network.NotLoggedInException
import com.grabsterstudios.materialx.network.RateLimitedException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import android.os.SystemClock
import java.io.IOException
import kotlinx.coroutines.CancellationException

/**
 * One paged timeline (home, profile tab, search tab, detail, bookmarks...). [loader] fetches a page
 * for a cursor (null = newest). Entries are de-duplicated across pages (X repeats some) and run
 * through the user's [filters] (ad block, mutes).
 */
class TimelineViewModel(
    private val loader: suspend (cursor: String?) -> TimelinePage,
    private val filters: Flow<FilterSettings>,
) : ViewModel() {

    data class State(
        val items: List<TimelineItem> = emptyList(),
        val initialLoading: Boolean = true,
        val refreshing: Boolean = false,
        val appending: Boolean = false,
        val error: String? = null,
        /** The last load failed because X couldn't be reached (no connection). */
        val unreachable: Boolean = false,
        val endReached: Boolean = false,
        val blocked: Int = 0,
        /** Bumped each time a refresh replaces existing items: lists jump back to the top. */
        val generation: Int = 0,
        /** Newer entries found by [checkNewer], waiting above the list until [showPending]. */
        val pending: List<TimelineItem> = emptyList(),
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state

    private var bottomCursor: String? = null
    /** The newest position X gave this timeline (for "seen up to here" on notifications). */
    var topCursor: String? = null
        private set
    private var job: Job? = null
    private var newerJob: Job? = null

    /** When [checkNewer] last ran (elapsed ms), so polling resumes on schedule after a pause. */
    var lastNewerCheck: Long = SystemClock.elapsedRealtime()
        private set

    init { load(refresh = true) }

    fun refresh() {
        if (_state.value.refreshing) return
        _state.update { it.copy(refreshing = !it.initialLoading, error = null) }
        load(refresh = true)
    }

    /**
     * Asks for entries newer than the list (the timeline's top cursor) without touching what's
     * shown: they wait in [State.pending] for the reader to pull them in.
     */
    fun checkNewer(newer: (suspend (cursor: String) -> TimelinePage)? = null) {
        val s = _state.value
        val cursor = topCursor ?: return
        if (s.initialLoading || s.refreshing || newerJob?.isActive == true) return
        lastNewerCheck = SystemClock.elapsedRealtime()
        newerJob = viewModelScope.launch {
            val page = runCatching { TimelineFilter(filters.first()).apply((newer ?: loader)(cursor)) }.getOrNull() ?: return@launch
            page.topCursor?.let { topCursor = it }
            _state.update { st ->
                val known = (st.items + st.pending).mapTo(HashSet()) { it.key }
                val fresh = page.items.filter { (it is TimelineItem.PostItem || it is TimelineItem.Thread) && known.add(it.key) }
                if (fresh.isEmpty()) st else st.copy(pending = fresh + st.pending)
            }
        }
    }

    /** Puts the [State.pending] entries on top of the list (the list itself scrolls up to them). */
    fun showPending() {
        _state.update { st ->
            if (st.pending.isEmpty()) st
            else st.copy(items = st.pending + st.items.filter { item -> st.pending.none { it.key == item.key } }, pending = emptyList())
        }
    }

    fun loadMore() {
        val s = _state.value
        if (s.appending || s.initialLoading || s.refreshing || s.endReached || bottomCursor == null) return
        _state.update { it.copy(appending = true, error = null) }
        load(refresh = false)
    }

    fun retry() = if (_state.value.items.isEmpty()) refresh() else loadMore()

    private fun load(refresh: Boolean) {
        job?.cancel()
        job = viewModelScope.launch {
            val result = runCatching {
                val page = loader(if (refresh) null else bottomCursor)
                TimelineFilter(filters.first()).apply(page)
            }
            result.onSuccess { page ->
                val newCursor = page.bottomCursor
                val stalled = !refresh && (newCursor == null || newCursor == bottomCursor)
                bottomCursor = newCursor
                if (refresh) { topCursor = page.topCursor; newerJob?.cancel(); lastNewerCheck = SystemClock.elapsedRealtime() }
                _state.update { s ->
                    val base = if (refresh) emptyList() else s.items
                    val seen = base.mapTo(HashSet()) { it.key }
                    val fresh = page.items.filter { it !is TimelineItem.Unsupported && seen.add(it.key) }
                    s.copy(
                        items = base + fresh,
                        initialLoading = false, refreshing = false, appending = false, error = null, unreachable = false,
                        endReached = stalled || (fresh.isEmpty() && !refresh) || newCursor == null,
                        blocked = (if (refresh) 0 else s.blocked) + page.blockedCount,
                        generation = if (refresh && s.items.isNotEmpty()) s.generation + 1 else s.generation,
                        pending = if (refresh) emptyList() else s.pending,
                    )
                }
            }.onFailure { e ->
                if (e is CancellationException) throw e
                _state.update {
                    it.copy(initialLoading = false, refreshing = false, appending = false, error = e.userMessage(), unreachable = e is IOException)
                }
            }
        }
    }
}

fun Throwable.userMessage(): String = when (this) {
    is NotLoggedInException -> "Your session expired. Log in again."
    is RateLimitedException -> "X is rate limiting requests. Try again in a few minutes."
    is IOException -> "Can't reach X. Check your connection."
    else -> message?.take(160) ?: "Something went wrong."
}

/** Ids of the first posts in [TimelineViewModel.State.items] (what X calls seenTweetIds). */
fun TimelineViewModel.State.topPostIds(n: Int = 10): List<String> = items.asSequence().mapNotNull {
    when (it) {
        is TimelineItem.PostItem -> it.post.id
        is TimelineItem.Thread -> it.posts.lastOrNull()?.id
        else -> null
    }
}.take(n).toList()
