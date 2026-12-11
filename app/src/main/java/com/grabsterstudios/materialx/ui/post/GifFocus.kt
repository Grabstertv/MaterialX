package com.grabsterstudios.materialx.ui.post

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Which GIF in the lists may play (D57): only one, the one nearest the middle of the screen. The
 * one playing keeps playing until another is clearly nearer ([hysteresisPx]), so two GIFs about
 * as close don't swap back and forth as the list moves.
 */
internal fun pickFocus(distances: Map<Any, Float>, current: Any?, hysteresisPx: Float): Any? {
    val best = distances.minByOrNull { it.value } ?: return null
    val now = current?.let { distances[it] } ?: return best.key
    return if (best.value < now - hysteresisPx) best.key else current
}

/**
 * The GIFs on screen report how far their centre is from the screen's centre (null once less than
 * most of one shows). Only [focused] is state, so a GIF recomposes only when focus moves.
 */
internal object GifFocus {
    private val distances = HashMap<Any, Float>()
    var focused by mutableStateOf<Any?>(null)
        private set

    fun report(owner: Any, distance: Float?, hysteresisPx: Float) {
        if (distance == null) distances.remove(owner) else distances[owner] = distance
        val next = pickFocus(distances, focused, hysteresisPx)
        if (next !== focused) focused = next
    }

    fun leave(owner: Any, hysteresisPx: Float) = report(owner, null, hysteresisPx)
}
