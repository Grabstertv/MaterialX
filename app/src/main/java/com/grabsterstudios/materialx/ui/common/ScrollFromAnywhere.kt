package com.grabsterstudios.materialx.ui.common

import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollDispatcher
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Velocity
import com.grabsterstudios.materialx.ui.nav.LocalPaneRole
import com.grabsterstudios.materialx.ui.nav.PaneRole
import com.grabsterstudios.materialx.ui.nav.listOnScreen

/** A list that a drag beside it can scroll (D94). */
internal class ScrollTarget(val state: ScrollableState, val detail: Boolean) {
    /** Sits on the list, so what's above it (pull to refresh, the hiding top bar) takes part. */
    val dispatcher = NestedScrollDispatcher()
    var bounds: Rect = Rect.Zero
    var onDrag: () -> Unit = {}
}

internal object ScrollTargets {
    private val all = mutableListOf<ScrollTarget>()
    fun add(t: ScrollTarget) { all += t }
    fun remove(t: ScrollTarget) { all -= t }
    /** The list on screen: the feed rather than the page beside it. */
    fun current(): ScrollTarget? = listOnScreen(all, { it.bounds }, { it.detail })
}

/** On a list: drags on the empty space beside it scroll it. [onDrag]: such a drag started. */
@Composable
internal fun Modifier.scrollTarget(state: ScrollableState, onDrag: () -> Unit = {}): Modifier {
    val detail = LocalPaneRole.current == PaneRole.Detail
    val target = remember(state, detail) { ScrollTarget(state, detail) }
    SideEffect { target.onDrag = onDrag }
    DisposableEffect(target) {
        ScrollTargets.add(target)
        onDispose { ScrollTargets.remove(target) }
    }
    return this.onGloballyPositioned { target.bounds = it.boundsInWindow() }.nestedScroll(Inert, target.dispatcher)
}

/**
 * On an empty area (the sides of a feed, the gap between columns, the collapsed sidebar): dragging,
 * flinging or turning the wheel there scrolls the list on screen. Never put it around that list:
 * it would hear its own scrolling back.
 */
@Composable
internal fun Modifier.scrollsListOnScreen(): Modifier {
    val relay = remember { ScrollRelay(ScrollTargets::current) }
    return this.nestedScroll(relay).scrollable(relay, Orientation.Vertical, reverseDirection = true)
}

/**
 * Hands a gesture to another list. The scrolling runs in that list's own state, so a finger on
 * the list stops it as if it had started there; the nested scrolling goes to the list's parents.
 */
internal class ScrollRelay(private val find: () -> ScrollTarget?) : ScrollableState, NestedScrollConnection {
    private var target: ScrollTarget? = null

    override suspend fun scroll(scrollPriority: MutatePriority, block: suspend ScrollScope.() -> Unit) {
        // A finger or the wheel picks the list; the fling after it stays with the same one.
        if (scrollPriority == MutatePriority.UserInput) { target = find(); target?.onDrag?.invoke() }
        target?.state?.scroll(scrollPriority, block)
    }
    override fun dispatchRawDelta(delta: Float): Float = target?.state?.dispatchRawDelta(delta) ?: 0f
    override val isScrollInProgress: Boolean get() = target?.state?.isScrollInProgress ?: false

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset =
        target?.dispatcher?.dispatchPreScroll(available, source) ?: Offset.Zero
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
        target?.dispatcher?.dispatchPostScroll(consumed, available, source) ?: Offset.Zero
    override suspend fun onPreFling(available: Velocity): Velocity =
        target?.dispatcher?.dispatchPreFling(available) ?: Velocity.Zero
    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity =
        target?.dispatcher?.dispatchPostFling(consumed, available) ?: Velocity.Zero
}

private object Inert : NestedScrollConnection
