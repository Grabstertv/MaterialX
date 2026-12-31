package com.grabsterstudios.materialx.ui.timeline

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.grabsterstudios.materialx.adblock.FilterHit
import com.grabsterstudios.materialx.adblock.FilterRule
import com.grabsterstudios.materialx.adblock.FilterScope
import com.grabsterstudios.materialx.adblock.FilterSettings
import com.grabsterstudios.materialx.adblock.Filtered
import com.grabsterstudios.materialx.adblock.TimelineFilter
import com.grabsterstudios.materialx.model.TimelineItem
import com.grabsterstudios.materialx.model.TimelinePage
import com.grabsterstudios.materialx.network.NotLoggedInException
import com.grabsterstudios.materialx.network.RateLimitedException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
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
    private val scope: FilterScope = FilterScope.Feed,
    /** The post this timeline is about (a post's page): never filtered. */
    private val focalId: String? = null,
    private val onBlocked: (List<FilterHit>) -> Unit = {},
    private val now: () -> Long = System::currentTimeMillis,
    private val clock: () -> Long = SystemClock::elapsedRealtime,
    private val filterOn: CoroutineDispatcher = Dispatchers.Default,
    /** Asks for what's above a cursor, when that's another request than [loader]'s (Home). */
    private val newer: (suspend (cursor: String) -> TimelinePage)? = null,
    /** A refresh puts what's new on top of the list instead of replacing it (For you). */
    private val refreshAdds: Boolean = false,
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
        /** Post id → the user's rule that collapsed it. */
        val collapsed: Map<String, FilterRule> = emptyMap(),
        /** Bumped each time a refresh replaces existing items: lists jump back to the top. */
        val generation: Int = 0,
        /** Newer entries found by [checkNewer], waiting above the list until [showPending]. */
        val pending: List<TimelineItem> = emptyList(),
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state

    // Everything X sent, before filtering, so a changed rule shows at once without loading again.
    private var raw: List<TimelineItem> = emptyList()
    private var rawPending: List<TimelineItem> = emptyList()
    private var rawEnded = false
    /** Bumped when the filters change: work done with the old ones is redone. */
    private var filterVersion = 0

    private var bottomCursor: String? = null
    /** The newest position X gave this timeline (for "seen up to here" on notifications). */
    var topCursor: String? = null
        private set
    private var job: Job? = null
    private var newerJob: Job? = null

    /** When [checkNewer] last ran (elapsed ms), so polling resumes on schedule after a pause. */
    var lastNewerCheck: Long = clock()
        private set

    // Kept here, not in the list's saved state: that could come back older than it was after a trip
    // into a post, and the feed went to the top a second time for the same refresh (D84).
    private var shownGeneration = 0
    private var shownOwn: String? = null

    /** True once for each refresh that replaced the list: the list goes to its top for it. */
    fun takeRefresh(): Boolean {
        val g = _state.value.generation
        if (g <= shownGeneration) return false
        shownGeneration = g
        return true
    }

    /** True once for each post of yours that shows on top of this list. */
    fun takeOwn(id: String): Boolean {
        if (id == shownOwn) return false
        shownOwn = id
        return true
    }

    init {
        load(refresh = true)
        viewModelScope.launch {
            filters.map { it.copy(webLists = emptyList()) }.distinctUntilChanged().collectLatest { settings ->
                while (true) {
                    filterVersion++
                    refilter()
                    // A rule with an end: its posts come back when it's over.
                    val t = now()
                    val next = settings.rules.mapNotNull { r -> r.expiresAt?.takeIf { r.enabled && it > t } }.minOrNull() ?: break
                    delay((next - t).coerceAtMost(MAX_WAIT_MS) + 1)
                }
            }
        }
    }

    private suspend fun filtered(items: List<TimelineItem>): Filtered {
        val filter = TimelineFilter(filters.first(), now())
        val out = if (scope == FilterScope.AdsOnly || !filter.hasRules) filter.filter(items, scope, focalId)
            else withContext(filterOn) { filter.filter(items, scope, focalId) }
        return if (out.items.none { it is TimelineItem.Unsupported }) out else out.copy(items = out.items.filter { it !is TimelineItem.Unsupported })
    }

    /** Runs the current rules over everything loaded so far. */
    private suspend fun refilter() {
        while (true) {
            val r = raw
            val p = rawPending
            if (r.isEmpty() && p.isEmpty()) return
            val v = filterVersion
            val shown = filtered(r)
            val waiting = filtered(p)
            if (r !== raw || p !== rawPending || v != filterVersion) continue
            onBlocked(shown.hits + waiting.hits)
            _state.update { it.copy(items = shown.items, pending = waiting.items, collapsed = waiting.collapsed + shown.collapsed, endReached = rawEnded) }
            return
        }
    }

    fun refresh() {
        if (_state.value.refreshing) return
        _state.update { it.copy(refreshing = !it.initialLoading, error = null) }
        load(refresh = true)
    }

    /**
     * Asks for entries newer than the list (the timeline's top cursor) without touching what's
     * shown: they wait in [State.pending] for the reader to pull them in.
     */
    fun checkNewer() {
        val s = _state.value
        val cursor = topCursor ?: return
        if (s.initialLoading || s.refreshing || newerJob?.isActive == true) return
        lastNewerCheck = clock()
        newerJob = viewModelScope.launch {
            val page = runCatching { (newer ?: loader)(cursor) }.getOrNull() ?: return@launch
            page.topCursor?.let { topCursor = it }
            val known = (raw + rawPending).mapTo(HashSet()) { it.key }
            val fresh = page.items.filter { it.isPosts() && known.add(it.key) }
            if (fresh.isEmpty()) return@launch
            rawPending = fresh + rawPending
            while (true) {
                val p = rawPending
                val v = filterVersion
                val out = filtered(p)
                if (p !== rawPending || v != filterVersion) continue
                onBlocked(out.hits)
                _state.update { it.copy(pending = out.items, collapsed = it.collapsed + out.collapsed) }
                break
            }
        }
    }

    /** Puts the [State.pending] entries on top of the list (the list itself scrolls up to them). */
    fun showPending() {
        fun List<TimelineItem>.under(top: List<TimelineItem>): List<TimelineItem> {
            val keys = top.mapTo(HashSet()) { it.key }
            return top + filter { it.key !in keys }
        }
        if (rawPending.isNotEmpty()) { raw = raw.under(rawPending); rawPending = emptyList() }
        _state.update { st -> if (st.pending.isEmpty()) st else st.copy(items = st.items.under(st.pending), pending = emptyList()) }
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
            try {
                if (!refresh || !refreshAdds || !addNewer()) loadPages(refresh)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                _state.update {
                    it.copy(initialLoading = false, refreshing = false, appending = false, error = e.userMessage(), unreachable = e is IOException)
                }
            }
        }
    }

    /**
     * A refresh that keeps the list: what's above it goes on top (X's own way for For you, which
     * has no "newest first" to start over from). False when there's nothing to add to, or X had
     * nothing new: then the list is loaded afresh. Posts already in the list that X sends again
     * move up with the new ones: it knows what you've seen, so these are ones you haven't.
     */
    private suspend fun addNewer(): Boolean {
        val cursor = topCursor ?: return false
        if (raw.isEmpty()) return false
        val page = (newer ?: loader)(cursor)
        while (true) {
            val base = raw
            val waiting = rawPending
            val v = filterVersion
            val sent = HashSet<Any>()
            val fresh = page.items.filter { (page.startsOver || it.isPosts()) && sent.add(it.key) }
            val newRaw = if (page.startsOver) fresh else fresh + (waiting + base).filter { it.key !in sent }
            val out = filtered(newRaw)
            if (base !== raw || waiting !== rawPending || v != filterVersion) continue
            if (out.items.size <= if (page.startsOver) 0 else _state.value.items.size) return false

            onBlocked(out.hits)
            raw = newRaw
            newerJob?.cancel(); rawPending = emptyList(); lastNewerCheck = clock()
            topCursor = page.topCursor ?: cursor
            if (page.startsOver) { bottomCursor = page.bottomCursor; rawEnded = bottomCursor == null }
            _state.update { s ->
                s.copy(
                    items = out.items, pending = emptyList(), collapsed = out.collapsed,
                    initialLoading = false, refreshing = false, appending = false, error = null, unreachable = false,
                    endReached = if (page.startsOver) rawEnded else s.endReached, generation = s.generation + 1,
                )
            }
            return true
        }
    }

    private fun TimelineItem.isPosts() = this is TimelineItem.PostItem || this is TimelineItem.Thread

    /** Loads a page, and the next ones too (a few at most) when the user's rules hide all of it. */
    private suspend fun loadPages(refresh: Boolean) {
        var cursor = if (refresh) null else bottomCursor
        var top: String? = null
        var added: List<TimelineItem> = emptyList()
        var skipped = 0
        while (true) {
            val page = loader(cursor)
            if (cursor == null) top = page.topCursor
            val seen = ((if (refresh) emptyList() else raw) + added).mapTo(HashSet()) { it.key }
            val fresh = page.items.filter { seen.add(it.key) }
            added = added + fresh
            val next = page.bottomCursor
            val ended = next == null || next == cursor || (cursor != null && fresh.none { it !is TimelineItem.Unsupported })

            var base: List<TimelineItem>
            var newRaw: List<TimelineItem>
            var out: Filtered
            while (true) {
                base = raw
                val v = filterVersion
                val had = if (refresh) emptySet() else base.mapTo(HashSet()) { it.key }
                newRaw = (if (refresh) emptyList() else base) + added.filter { it.key !in had }
                out = filtered(newRaw)
                if (base === raw && v == filterVersion) break
            }
            val gained = out.items.size > if (refresh) 0 else _state.value.items.size
            if (!gained && !ended && skipped < MAX_HIDDEN_PAGES) { skipped++; cursor = next; continue }

            onBlocked(out.hits)
            raw = newRaw
            rawEnded = ended
            bottomCursor = next
            if (refresh) { topCursor = top; newerJob?.cancel(); rawPending = emptyList(); lastNewerCheck = clock() }
            _state.update { s ->
                s.copy(
                    items = out.items,
                    initialLoading = false, refreshing = false, appending = false, error = null, unreachable = false,
                    // Page after page hidden: stop asking X until a refresh or a changed rule.
                    endReached = ended || !gained,
                    collapsed = if (refresh) out.collapsed else s.collapsed + out.collapsed,
                    generation = if (refresh && s.items.isNotEmpty()) s.generation + 1 else s.generation,
                    pending = if (refresh) emptyList() else s.pending,
                )
            }
            return
        }
    }

    private companion object {
        const val MAX_HIDDEN_PAGES = 3
        const val MAX_WAIT_MS = 24 * 60 * 60 * 1000L
    }
}

fun Throwable.userMessage(): String = when (this) {
    is NotLoggedInException -> "Your session expired. Log in again."
    is RateLimitedException -> "X is rate limiting requests. Try again in a few minutes."
    is IOException -> "Can't reach X. Check your connection."
    else -> message?.take(160) ?: "Something went wrong."
}
