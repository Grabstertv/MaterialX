package com.grabsterstudios.materialx.data

import com.grabsterstudios.materialx.model.TimelineItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** Names one notification at one moment: the same post liked by someone else later is a new one. */
internal fun TimelineItem.readKey(): String? = when (this) {
    is TimelineItem.Notification -> "$unreadKey@${timestamp ?: post?.id ?: key}"
    is TimelineItem.PostItem -> "post|${post.id}"
    else -> null
}

/** X marks it unread. */
internal fun TimelineItem.isNewOnX(): Boolean = when (this) {
    is TimelineItem.Notification -> xUnread
    is TimelineItem.PostItem -> xUnread
    else -> false
}

/**
 * The unread rows as last loaded. [server]: X's own count then. [complete]: older, read ones
 * follow, so these are all of them.
 */
internal data class UnreadRows(val server: Int, val rows: Map<String, TimelineItem>, val complete: Boolean, val top: String?) {
    fun left(read: Set<String>) = rows.filterKeys { it !in read }
}

/**
 * How many notifications are unread (D98): the rows you haven't seen, not X's number, which counts
 * ones your filters hide and knows nothing of those read here one by one. X's number stands in
 * until the rows are loaded, and for what's past them. [local]: marked unread by hand (`unreadKey`s).
 */
internal fun unreadCount(server: Int, loaded: UnreadRows?, read: Set<String>, local: Set<String>): Int {
    if (server <= 0) return local.size
    if (loaded == null) return maxOf(server, local.size)
    val left = loaded.left(read)
    val onX = if (loaded.complete) left.size + (server - loaded.server).coerceAtLeast(0)
        else maxOf(left.size, server - (loaded.rows.size - left.size))
    // One marked unread by hand that's also new counts once.
    val both = left.values.mapNotNullTo(HashSet()) { (it as? TimelineItem.Notification)?.unreadKey }
    return onX + local.count { it !in both }
}

/** What the reads need from outside; the app gives X and the settings, tests their own. */
internal interface ReadSource {
    suspend fun count(): Int
    /** The newest notifications as the list shows them (filters applied), and X's top cursor. */
    suspend fun newest(): Pair<List<TimelineItem>, String?>
    suspend fun seenOnX(cursor: String)
    suspend fun saveRead(keys: Set<String>, keep: Set<String>)
    suspend fun clearLocal()
}

/**
 * Which notifications are read (D98). X only knows "everything up to here", so single ones are
 * remembered on this phone; once none is left, X is told and clears them everywhere.
 */
class NotificationReads internal constructor(
    private val source: ReadSource, scope: CoroutineScope,
    private val server: MutableStateFlow<Int>, val read: StateFlow<Set<String>>, local: StateFlow<Set<String>>,
) {
    private val loaded = MutableStateFlow<UnreadRows?>(null)
    internal val rows: StateFlow<UnreadRows?> = loaded

    /** Read during this visit to the page: they still show as new, or you'd never see which ones were. */
    val visit = MutableStateFlow<Set<String>>(emptySet())

    val count: StateFlow<Int> = combine(server, loaded, read, local, ::unreadCount).stateIn(scope, SharingStarted.Eagerly, 0)

    /** The cursor X was last told: once is enough. */
    private var told: String? = null
    /** Which account this is about: an answer for the one before a switch is dropped. */
    private var epoch = 0

    fun reset() { epoch++; server.value = 0; loaded.value = null; visit.value = emptySet(); told = null }

    /** Asks X for its count, and for the rows behind it when it changed. */
    suspend fun check(force: Boolean = false) {
        val e = epoch
        val now = source.count()
        if (e != epoch) return
        server.value = now
        if (now == 0) { loaded.value = UnreadRows(0, emptyMap(), true, null); return }
        if (!force && loaded.value?.server == now) return tellX()
        val (items, top) = source.newest()
        if (e == epoch) load(items, top)
    }

    /** The page loaded [items] itself. [more]: older ones joined those already there. */
    fun load(items: List<TimelineItem>, top: String?, more: Boolean = false) {
        val new = items.filter { it.isNewOnX() }.mapNotNull { i -> i.readKey()?.let { it to i } }.toMap()
        val before = loaded.value.takeIf { more }
        loaded.value = UnreadRows(before?.server ?: server.value, before?.rows.orEmpty() + new, items.any { !it.isNewOnX() }, top ?: before?.top)
    }

    /** Something unread came in that [items] doesn't have yet. */
    internal fun newerThan(items: List<TimelineItem>): Boolean {
        val rows = loaded.value?.left(read.value) ?: return false
        if (rows.isEmpty()) return false
        val there = items.mapNotNullTo(HashSet()) { it.readKey() }
        return rows.keys.any { it !in there }
    }

    /** [items] were on screen long enough to be seen. */
    suspend fun seen(items: List<TimelineItem>) {
        val keys = items.filter { it.isNewOnX() }.mapNotNullTo(HashSet()) { it.readKey() } - read.value
        if (keys.isEmpty()) return
        visit.value += keys
        save(keys)
    }

    /** Opened: read, and no longer shown as new. */
    suspend fun opened(item: TimelineItem) { item.readKey()?.let { visit.value -= it; if (item.isNewOnX()) save(setOf(it)) } }

    suspend fun openedPost(id: String) {
        val key = "post|$id"
        visit.value -= key
        if (loaded.value?.rows?.containsKey(key) == true) save(setOf(key))
    }

    /** Everything read, here and on X. False if X couldn't be told. */
    suspend fun markAll(top: String?): Boolean {
        source.clearLocal()
        visit.value = emptySet()
        loaded.value?.let { l -> source.saveRead(l.rows.keys, emptySet()) }
        val cursor = top ?: loaded.value?.top ?: return true
        val ok = runCatching { source.seenOnX(cursor) }.isSuccess
        if (ok) { told = cursor; runCatching { check(force = true) } }
        return ok
    }

    private suspend fun save(keys: Set<String>) {
        source.saveRead(keys, loaded.value?.rows?.keys.orEmpty())
        tellX(keys)
    }

    private suspend fun tellX(justRead: Set<String> = emptySet()) {
        val l = loaded.value ?: return
        if (!l.complete || l.rows.isEmpty() || l.left(read.value + justRead).isNotEmpty()) return
        val cursor = l.top?.takeIf { it != told } ?: return
        // Not reached: the next check tries again.
        if (runCatching { source.seenOnX(cursor) }.isSuccess) { told = cursor; runCatching { server.value = source.count() } }
    }
}
