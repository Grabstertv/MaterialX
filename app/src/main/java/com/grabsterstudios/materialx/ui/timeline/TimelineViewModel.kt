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
        val endReached: Boolean = false,
        val blocked: Int = 0,
        /** Bumped each time a refresh replaces existing items: lists jump back to the top. */
        val generation: Int = 0,
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state

    private var bottomCursor: String? = null
    private var job: Job? = null

    init { load(refresh = true) }

    fun refresh() {
        if (_state.value.refreshing) return
        _state.update { it.copy(refreshing = !it.initialLoading, error = null) }
        load(refresh = true)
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
                _state.update { s ->
                    val base = if (refresh) emptyList() else s.items
                    val seen = base.mapTo(HashSet()) { it.key }
                    val fresh = page.items.filter { it !is TimelineItem.Unsupported && seen.add(it.key) }
                    s.copy(
                        items = base + fresh,
                        initialLoading = false, refreshing = false, appending = false, error = null,
                        endReached = stalled || (fresh.isEmpty() && !refresh) || newCursor == null,
                        blocked = (if (refresh) 0 else s.blocked) + page.blockedCount,
                        generation = if (refresh && s.items.isNotEmpty()) s.generation + 1 else s.generation,
                    )
                }
            }.onFailure { e ->
                if (e is kotlinx.coroutines.CancellationException) throw e
                _state.update {
                    it.copy(initialLoading = false, refreshing = false, appending = false, error = e.userMessage())
                }
            }
        }
    }
}

fun Throwable.userMessage(): String = when (this) {
    is NotLoggedInException -> "Your session expired. Log in again."
    is RateLimitedException -> "X is rate limiting requests. Try again in a few minutes."
    is java.io.IOException -> "Can't reach X. Check your connection."
    else -> message?.take(160) ?: "Something went wrong."
}
