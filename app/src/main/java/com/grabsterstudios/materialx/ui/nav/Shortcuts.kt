package com.grabsterstudios.materialx.ui.nav

import android.view.KeyEvent
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import com.grabsterstudios.materialx.model.Post
import com.grabsterstudios.materialx.model.TimelineItem

/** What a key does on a hardware keyboard (D80): x.com's own set. */
enum class Shortcut(val keys: String, val label: String, val group: String) {
    Next("J", "Next post", "Posts"),
    Previous("K", "Previous post", "Posts"),
    Open("Enter", "Open post", "Posts"),
    Like("L", "Like", "Posts"),
    Reply("R", "Reply", "Posts"),
    Repost("T", "Repost or quote", "Posts"),
    Bookmark("B", "Bookmark", "Posts"),
    NewPost("N", "New post", "Go to"),
    Search("/", "Search", "Go to"),
    Home("G then H", "Home", "Go to"),
    Explore("G then E", "Explore", "Go to"),
    Notifications("G then N", "Notifications", "Go to"),
    Profile("G then P", "Your profile", "Go to"),
    Back("Esc", "Back", "Go to"),
    Help("?", "These shortcuts", "Go to"),
}

/**
 * Turns key presses into [Shortcut]s, remembering a G for a moment. Only keys nothing on screen
 * wanted get here: a text field takes its letters first.
 */
class ShortcutKeys(private val now: () -> Long) {
    private var goAt = NEVER

    /** [chorded]: Ctrl, Alt or Meta is down (those belong to the system or the text). */
    fun press(keyCode: Int, shift: Boolean, chorded: Boolean): Shortcut? {
        val go = goAt != NEVER && now() - goAt <= GO_MS
        goAt = NEVER
        if (chorded) return null
        if (go) when (keyCode) {
            KeyEvent.KEYCODE_H -> return Shortcut.Home
            KeyEvent.KEYCODE_E -> return Shortcut.Explore
            KeyEvent.KEYCODE_N -> return Shortcut.Notifications
            KeyEvent.KEYCODE_P -> return Shortcut.Profile
        }
        return when (keyCode) {
            KeyEvent.KEYCODE_G -> { goAt = now(); null }
            KeyEvent.KEYCODE_J -> Shortcut.Next
            KeyEvent.KEYCODE_K -> Shortcut.Previous
            KeyEvent.KEYCODE_ENTER -> Shortcut.Open
            KeyEvent.KEYCODE_L -> Shortcut.Like
            KeyEvent.KEYCODE_R -> Shortcut.Reply
            KeyEvent.KEYCODE_T -> Shortcut.Repost
            KeyEvent.KEYCODE_B -> Shortcut.Bookmark
            KeyEvent.KEYCODE_N -> Shortcut.NewPost
            KeyEvent.KEYCODE_SLASH -> if (shift) Shortcut.Help else Shortcut.Search
            KeyEvent.KEYCODE_ESCAPE -> Shortcut.Back
            else -> null
        }
    }

    private companion object {
        const val NEVER = Long.MIN_VALUE
        const val GO_MS = 1_500L
    }
}

/** A list of posts on screen that J and K can walk. */
class KeyList(
    val state: LazyListState,
    val detail: Boolean,
    val bounds: () -> Rect,
    val items: () -> List<TimelineItem>,
)

/** Of [lists], the newest one on screen; the feed ([detail] false) rather than the page beside it. */
internal fun <T> listOnScreen(lists: List<T>, bounds: (T) -> Rect, detail: (T) -> Boolean): T? =
    lists.filter { bounds(it).let { b -> b.width > 1f && b.left >= -1f } }.let { l -> l.lastOrNull { !detail(it) } ?: l.lastOrNull() }

/** The post the keyboard is on, and the lists it can move through. */
object KeyCursor {
    /** Drawn with a ring; null until J or K is used, and again after a touch. */
    var postId by mutableStateOf<String?>(null)

    /** Set by the activity; the shell handles what reaches it. */
    var onShortcut: ((Shortcut) -> Boolean)? = null

    private val lists = mutableListOf<KeyList>()
    fun add(l: KeyList) { lists += l }
    fun remove(l: KeyList) { lists -= l }

    /** The list J and K walk: the newest one on screen, the feed rather than the page beside it. */
    private fun current(): KeyList? = listOnScreen(lists, { it.bounds() }, { it.detail })

    fun post(): Post? = postId?.let { id -> current()?.items?.invoke()?.firstNotNullOfOrNull { i -> i.keyPost()?.takeIf { it.id == id } } }

    /** Moves to the next post ([down]) or the one before, and brings it into view. */
    suspend fun move(down: Boolean) {
        val list = current() ?: return
        val items = list.items()
        val visible = list.state.layoutInfo.visibleItemsInfo
        val firstKey = visible.firstOrNull { v -> v.offset + v.size > 0 && items.any { it.key == v.key } } ?: return
        val firstIndex = items.indexOfFirst { it.key == firstKey.key }
        val next = nextPost(items, postId, firstIndex, down) ?: return
        postId = items[next].keyPost()?.id
        // The list's own rows (header, gap) come before the posts.
        val before = firstKey.index - firstIndex
        list.state.animateScrollToItem((next + before).coerceAtLeast(0), -list.state.layoutInfo.viewportSize.height / 6)
    }
}

/** The post a row stands for: a chain's last one, a repost's original. */
internal fun TimelineItem.keyPost(): Post? = when (this) {
    is TimelineItem.PostItem -> post.repostOf ?: post
    is TimelineItem.Thread -> posts.lastOrNull()
    else -> null
}

/** The row to go to from [current] (null or gone: start at [firstVisible]); null at either end. */
internal fun nextPost(items: List<TimelineItem>, current: String?, firstVisible: Int, down: Boolean): Int? {
    val at = if (current == null) -1 else items.indexOfFirst { it.keyPost()?.id == current }
    if (at < 0) return (firstVisible.coerceAtLeast(0)..items.lastIndex).firstOrNull { items[it].keyPost() != null }
    val range = if (down) at + 1..items.lastIndex else at - 1 downTo 0
    return range.firstOrNull { items[it].keyPost() != null }
}
