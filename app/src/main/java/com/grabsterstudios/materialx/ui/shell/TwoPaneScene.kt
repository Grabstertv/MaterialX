package com.grabsterstudios.materialx.ui.shell

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.VerticalDragHandle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.scene.Scene
import androidx.navigation3.scene.SceneStrategy
import androidx.navigation3.scene.SceneStrategyScope

/**
 * The Fold's two columns (D31). One scene per list entry: opening, closing or swapping what's in
 * the right column is not a scene change, so nothing cross-fades or jumps. Inside the scene the
 * list column narrows on a spring while the detail column slides in from the edge, detail pushes
 * (post → profile) slide on the shared axis, and the divider can be dragged.
 *
 * Entries mark themselves with [list] / [detail] metadata; anything else (settings, web pages)
 * falls through to the full-screen scene.
 */
class TwoPaneStrategy<T : Any>(
    private val enabled: Boolean,
    private val split: SplitState,
) : SceneStrategy<T> {

    override fun SceneStrategyScope<T>.calculateScene(entries: List<NavEntry<T>>): Scene<T>? {
        if (!enabled) return null
        val listIndex = entries.indexOfLast { it.metadata.containsKey(LIST) }
        if (listIndex < 0) return null
        val after = entries.drop(listIndex + 1)
        if (after.any { !it.metadata.containsKey(DETAIL) }) return null
        return TwoPaneScene(
            key = entries[listIndex].contentKey,
            list = entries[listIndex],
            detail = after.lastOrNull(),
            previousEntries = entries.dropLast(1),
            split = split,
        )
    }

    companion object {
        private const val LIST = "materialx.pane.list"
        private const val DETAIL = "materialx.pane.detail"
        fun list(): Map<String, Any> = mapOf(LIST to true)
        fun detail(): Map<String, Any> = mapOf(DETAIL to true)
    }
}

/** Where the divider sits, as the list column's share of the width. Snaps to 40 / 50 / 60 %. */
class SplitState(initial: Float, private val onSettled: (Float) -> Unit) {
    var fraction by mutableFloatStateOf(initial)
    fun settle() {
        fraction = ANCHORS.minBy { kotlin.math.abs(it - fraction) }
        onSettled(fraction)
    }
    companion object { val ANCHORS = listOf(0.4f, 0.5f, 0.6f) }
}

private class TwoPaneScene<T : Any>(
    override val key: Any,
    private val list: NavEntry<T>,
    private val detail: NavEntry<T>?,
    override val previousEntries: List<NavEntry<T>>,
    private val split: SplitState,
) : Scene<T> {
    override val entries: List<NavEntry<T>> = listOfNotNull(list, detail)

    override val content: @Composable () -> Unit = {
        val motion = MaterialTheme.motionScheme
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val full = maxWidth
            val open = detail != null
            val target = if (open) full * split.fraction else full
            // The list column eases from full width to its share; the detail column slides in.
            val drag = remember { MutableInteractionSource() }
            val dragging by drag.collectIsDraggedAsState()
            // Follows the finger exactly while the divider is dragged; springs otherwise.
            val listWidth by animateDpAsState(target, if (dragging) androidx.compose.animation.core.snap() else motion.defaultSpatialSpec(), label = "listWidth")
            Box(Modifier.width(listWidth).fillMaxHeight()) { list.Content() }

            // Keep showing the last detail while it slides out.
            val shown = remember { arrayOfNulls<NavEntry<T>>(1) }
            if (detail != null) shown[0] = detail
            AnimatedVisibility(
                visible = open,
                enter = slideInHorizontally(motion.defaultSpatialSpec()) { it } + fadeIn(motion.defaultEffectsSpec()),
                exit = slideOutHorizontally(motion.defaultSpatialSpec()) { it } + fadeOut(motion.fastEffectsSpec()),
                modifier = Modifier.align(Alignment.TopEnd).width(full - full * split.fraction).fillMaxHeight(),
            ) {
                val current = detail ?: shown[0]
                if (current != null) {
                    AnimatedContent(
                        targetState = current,
                        contentKey = { it.contentKey },
                        transitionSpec = {
                            (slideInHorizontally(motion.defaultSpatialSpec()) { it / 4 } + fadeIn(motion.defaultEffectsSpec())) togetherWith
                                (slideOutHorizontally(motion.defaultSpatialSpec()) { -it / 8 } + fadeOut(motion.fastEffectsSpec()))
                        },
                        label = "detail",
                    ) { entry -> entry.Content() }
                }
            }

            if (open) {
                val density = LocalDensity.current
                VerticalDragHandle(
                    interactionSource = drag,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .offset(x = listWidth - 12.dp)
                        .draggable(
                            rememberDraggableState { dx ->
                                val px = with(density) { full.toPx() }
                                split.fraction = (split.fraction + dx / px).coerceIn(0.3f, 0.7f)
                            },
                            Orientation.Horizontal,
                            interactionSource = drag,
                            onDragStopped = { split.settle() },
                        ),
                )
            }
        }
    }
}
