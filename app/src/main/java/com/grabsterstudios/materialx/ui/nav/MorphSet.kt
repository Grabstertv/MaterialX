package com.grabsterstudios.materialx.ui.nav

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.navigation3.runtime.NavKey

/**
 * The posts taking part in the post morph right now (D69).
 * - [ids]: a card, row or page hero that grows or shrinks into the other copy (container + parts + text).
 * - [moving]: rows that look the same on both pages (the thread path above an opened reply): they
 *   only move, as one piece.
 * - [closing]: the posts whose page is closing (the one just popped) or would close on a back gesture
 *   (the top one): only such a page brings its post back from off screen when it was scrolled away;
 *   a page that's only being covered never does. Both at once, so a second back right after the
 *   first still has its continuity (D69).
 */
@Immutable
data class Morph(val ids: Set<String>, val moving: Set<String> = emptySet(), val closing: Set<String> = emptySet()) {
    companion object { val None = Morph(emptySet()) }
}

/** The morph of this tab; see [morphFor]. Sheets and quotes provide [Morph.None]. */
val LocalMorph = compositionLocalOf { Morph.None }

/**
 * Which posts morph between the pages around the top of a back stack (pure, unit-tested).
 *
 * The top post always morphs: a back *gesture* scrubs the transition before the stack changes, so
 * the post you swipe back from must already be in the set (D69: a set made only when the stack
 * changed still named the post popped before it, and the morph started at the commit). The post
 * just popped ([popped], until the stack changes again) morphs too, for its own transition.
 *
 * A post opened from a reply row ([pathOf] gives the posts shown above it, the "path") links the
 * two pages: going to or from a page whose post is on that path, the path's rows move as they are
 * and that page's post morphs between its hero and its row.
 */
fun morphFor(stack: List<NavKey>, popped: NavKey?, pathOf: (String) -> List<String>?): Morph {
    val top = stack.lastOrNull()
    val ids = LinkedHashSet<String>()
    val moving = LinkedHashSet<String>()
    fun link(from: NavKey?, to: NavKey?) {
        if (from !is PostKey) return
        ids += from.id
        val path = pathOf(from.id) ?: return
        if (to is PostKey && to.id in path) {
            ids += to.id
            moving += path.filter { it != to.id }
        }
    }
    // The pop that may still be running first (its path rows move between its two pages), then the
    // top page's own link, ready for the next back.
    if (popped is PostKey) link(popped, top)
    link(top, stack.getOrNull(stack.size - 2))
    ids.removeAll(moving)
    return Morph(ids, moving, closing = setOfNotNull((popped as? PostKey)?.id, (top as? PostKey)?.id))
}

/** How many post pages in a row end the stack, and the index of the first of them (for the depth chip). */
fun postRun(stack: List<NavKey>): Pair<Int, Int> {
    var i = stack.lastIndex
    while (i >= 0 && stack[i] is PostKey) i--
    return (stack.lastIndex - i) to (i + 1)
}
