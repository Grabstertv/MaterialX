package com.grabsterstudios.materialx.ui.shell

import androidx.compose.animation.EnterTransition
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import androidx.compose.ui.graphics.graphicsLayer
import com.grabsterstudios.materialx.ui.common.GestureBackHandler
import com.grabsterstudios.materialx.designsystem.Motion

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.ui.layout.layout
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.VerticalDragHandle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.Dp
import com.grabsterstudios.materialx.designsystem.Space
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlin.math.abs
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.scene.Scene
import androidx.navigation3.scene.SceneStrategy
import androidx.navigation3.scene.SceneStrategyScope
import com.grabsterstudios.materialx.ui.common.rememberGestureProgress
import com.grabsterstudios.materialx.ui.common.scrollsListOnScreen

/**
 * The Fold's two columns (D31). One scene per list entry: opening, closing or swapping what's in
 * the right column is not a scene change, so nothing cross-fades or jumps. Inside the scene the
 * list column narrows on a spring while the detail column slides in from the edge, detail pushes
 * (post → profile) slide on the shared axis, and the divider can be dragged.
 *
 * Entries mark themselves with [list] / [detail] metadata; anything else (web pages, edit profile)
 * falls through to the full-screen scene.
 */
class TwoPaneStrategy<T : Any>(
    private val enabled: Boolean,
    private val split: SplitState,
    /** Shown in the right column while nothing is open there, for lists that ask for it (D80). */
    private val beside: @Composable () -> Unit = {},
    /** Whether it's shown right now. Read while drawing the scene, which outlives a change of it. */
    private val besideShown: () -> Boolean = { false },
    /** The divider was dragged over the right column: everything open in it (that many pages) goes. */
    private val onClose: (Int) -> Unit = {},
    /** Room at the window's sides, next to both columns. */
    private val outer: Dp = 0.dp,
) : SceneStrategy<T> {

    override fun SceneStrategyScope<T>.calculateScene(entries: List<NavEntry<T>>): Scene<T>? {
        if (!enabled) return null
        val listIndex = entries.indexOfLast { it.metadata.containsKey(LIST) }
        if (listIndex < 0) return null
        val after = entries.drop(listIndex + 1)
        if (after.any { !it.metadata.containsKey(DETAIL) }) return null
        // Settings and its page are one screen: Back leaves both.
        val together = entries[listIndex].metadata[LIST] == TOGETHER && after.size == 1
        return TwoPaneScene(
            key = entries[listIndex].contentKey,
            list = entries[listIndex],
            detail = after.lastOrNull(),
            depth = after.size,
            previousEntries = if (together) entries.take(listIndex) else entries.dropLast(1),
            together = together,
            outer = outer,
            split = split,
            beside = beside,
            besideOn = { entries[listIndex].metadata[LIST] == BESIDE && besideShown() },
            onBack = onBack,
            onClose = { onClose(after.size) },
        )
    }

    companion object {
        private const val LIST = "materialx.pane.list"
        private const val DETAIL = "materialx.pane.detail"
        private const val BESIDE = "beside"
        private const val TOGETHER = "together"
        private const val POST = "post"
        /** [beside]: the right column can show something before a post is opened. [together]: Back leaves both columns at once. */
        fun list(beside: Boolean = false, together: Boolean = false): Map<String, Any> =
            mapOf(LIST to if (beside) BESIDE else if (together) TOGETHER else true)
        /** [post]: a post's page. The row it's opened from grows into it, as on one-column screens. */
        fun detail(post: Boolean = false): Map<String, Any> = mapOf(DETAIL to if (post) POST else true)
        internal fun isPost(entry: NavEntry<*>) = entry.metadata[DETAIL] == POST
    }
}

/**
 * Where the divider sits, as the list column's share of the width. Snaps to 40 / 50 / 60 %, kept
 * inside [min]..[max] so neither column gets narrower than [MIN_PANE].
 */
class SplitState(initial: Float, private val onSettled: (Float) -> Unit) {
    var fraction by mutableFloatStateOf(initial)
    fun settle(min: Float, max: Float) {
        fraction = ANCHORS.map { it.coerceIn(min, max) }.minBy { abs(it - fraction) }
        onSettled(fraction)
    }
    companion object { val ANCHORS = listOf(0.4f, 0.5f, 0.6f) }
}

// Identity equality on purpose (lint's SceneEqualsHashCode): each scene carries the live split
// state and back callback, and an equal-but-older scene kept by NavDisplay would hold stale ones.
@android.annotation.SuppressLint("SceneEqualsHashCode")
private class TwoPaneScene<T : Any>(
    override val key: Any,
    private val list: NavEntry<T>,
    private val detail: NavEntry<T>?,
    private val depth: Int,
    override val previousEntries: List<NavEntry<T>>,
    private val split: SplitState,
    private val beside: @Composable () -> Unit,
    private val besideOn: () -> Boolean,
    private val onBack: () -> Unit,
    private val onClose: () -> Unit,
    private val together: Boolean,
    private val outer: Dp,
) : Scene<T> {
    override val entries: List<NavEntry<T>> = listOfNotNull(list, detail)

    override val content: @Composable () -> Unit = {
        val motion = MaterialTheme.motionScheme
        // Under the columns: whatever they leave free (their sides, the gap) scrolls the list (D94).
        Box(Modifier.fillMaxSize().scrollsListOnScreen())
        BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = outer)) {
            val full = maxWidth
            // Pushed off with the divider: already gone for everything but its own way out.
            var closing by remember { mutableStateOf(false) }
            val open = detail != null && !closing
            val besideShown = besideOn()
            // Neither column narrower than MIN_PANE (where the post buttons still fit unsquashed).
            val minF = ((MIN_PANE + PANE_GUTTER / 2) / full).coerceAtMost(0.5f)
            val maxF = 1f - minF
            val drag = remember { MutableInteractionSource() }
            val dragging by drag.collectIsDraggedAsState()
            // While dragging, the split may give a little past the limits (rubber band); otherwise
            // it's kept inside them (a saved split from a wider screen, after rotating).
            val fraction = if (dragging) split.fraction else split.fraction.coerceIn(minF, maxF)
            // The columns leave a gutter between them; the drag handle sits in its middle.
            val target = if (open || besideShown) full * fraction - PANE_GUTTER / 2 else full
            // The list column eases from full width to its share; the detail column slides in.
            // Follows the finger exactly while the divider is dragged; springs otherwise.
            val listWidth by animateDpAsState(target, if (dragging) androidx.compose.animation.core.snap() else motion.defaultSpatialSpec(), label = "listWidth")
            Box(Modifier.width(listWidth).fillMaxHeight()) { list.Content() }

            // Keep showing the last detail while it slides out.
            val shown = remember { arrayOfNulls<NavEntry<T>>(1) }
            if (detail != null) shown[0] = detail
            // Predictive back: opening or closing a detail isn't a scene change, so NavDisplay's own
            // predictive animation never runs here. The detail column follows the gesture instead
            // (drifts toward the edge and fades), and pops when released.
            val back = rememberGestureProgress()
            LaunchedEffect(detail?.contentKey) { if (detail == null || back.value != 0f) back.snap(0f) }
            GestureBackHandler(
                enabled = open && !together,
                overlay = false,
                onProgress = back::follow,
                onCancel = { back.animateTo(0f, motion.fastSpatialSpec()) },
                onBack = onBack,
            )
            val single = depth <= 1
            // The divider dragged on past the right column's narrowest: the column goes along with the
            // finger, off the edge ([pushed], px), and closes on letting go far enough along (0..1).
            val pushed = rememberGestureProgress()
            var closeProgress by remember { mutableFloatStateOf(0f) }
            // Something else opened meanwhile: it comes in from the start.
            LaunchedEffect(detail?.contentKey) { if (closing) { closing = false; if (detail != null) { closeProgress = 0f; pushed.snap(0f) } } }
            // A closing column keeps the width it had, even once the split is put back.
            val detailWidth = remember { arrayOf(0.dp) }
            if (open || besideShown) detailWidth[0] = full - full * minOf(fraction, maxF) - PANE_GUTTER / 2
            // The detail column slides in over it, and off it again; once it covers it, it's not drawn.
            val sliding = remember { androidx.compose.animation.core.MutableTransitionState(open) }
            sliding.targetState = open
            // Off the edge now: the next one opened starts from its place.
            LaunchedEffect(open, sliding.isIdle) { if (!open && sliding.isIdle) { pushed.snap(0f); closeProgress = 0f } }
            val covered = open && sliding.isIdle && back.value == 0f && pushed.value == 0f
            // Shown or hidden by the reader (D93): slides in and off the edge as a post does.
            val besideSliding = remember { androidx.compose.animation.core.MutableTransitionState(besideShown) }
            besideSliding.targetState = besideShown
            if (!covered) AnimatedVisibility(
                visibleState = besideSliding,
                enter = slideInHorizontally(motion.defaultSpatialSpec()) { it } + Motion.fadeThroughIn(delay = 0),
                exit = slideOutHorizontally(motion.defaultSpatialSpec()) { it } + fadeOut(Motion.fadeInSpec(delay = 0)),
                modifier = Modifier.align(Alignment.TopEnd).width(detailWidth[0]).fillMaxHeight(),
            ) { beside() }
            AnimatedVisibility(
                visibleState = sliding,
                enter = slideInHorizontally(motion.defaultSpatialSpec()) { it } + Motion.fadeThroughIn(delay = 0),
                exit = slideOutHorizontally(motion.defaultSpatialSpec()) { it } + fadeOut(Motion.fadeInSpec(delay = 0)),
                modifier = Modifier.align(Alignment.TopEnd).width(detailWidth[0]).fillMaxHeight()
                    .graphicsLayer {
                        val b = back.value
                        // Closing the column: it slides toward the edge. Back to an earlier detail:
                        // only a small nudge, the previous one then slides in from the left.
                        translationX = b * size.width * (if (single) 0.35f else 0.12f) + pushed.value
                        alpha = (1f - b * (if (single) 0.4f else 0.15f)) * (1f - closeProgress * 0.4f)
                    },
            ) {
                val current = detail ?: shown[0]
                if (current != null) {
                    AnimatedContent(
                        targetState = current to depth,
                        contentKey = { it.first.contentKey },
                        transitionSpec = {
                            val pops = targetState.second < initialState.second
                            // A post's page carries on from where it was opened (a reply keeps its place and the
                            // thread above comes with it), so the pages only fade through around it.
                            if (TwoPaneStrategy.isPost((if (pops) initialState else targetState).first)) {
                                return@AnimatedContent if (pops) (EnterTransition.None togetherWith Motion.fadeThroughOut()).apply { targetContentZIndex = -1f }
                                else Motion.fadeThroughIn() togetherWith Motion.fadeThroughOut()
                            }
                            // Push: in from the right. Pop (back to an earlier detail): in from the left.
                            val pop = targetState.second < initialState.second
                            val inFrom = if (pop) -1 else 1
                            (slideInHorizontally(motion.defaultSpatialSpec()) { inFrom * it / 4 } + Motion.fadeThroughIn()) togetherWith
                                (slideOutHorizontally(motion.defaultSpatialSpec()) { -inFrom * it / 8 } + Motion.fadeThroughOut())
                        },
                        label = "detail",
                    ) { (entry, _) ->
                        // The morph between two of these pages runs on this transition, not on the screen's.
                        CompositionLocalProvider(LocalNavAnimatedContentScope provides this) { entry.Content() }
                    }
                }
            }

            if (open) {
                val density = LocalDensity.current
                val haptics = LocalHapticFeedback.current
                val px = with(density) { full.toPx() }
                val give = with(density) { MAX_GIVE.toPx() } / px
                val closeAt = with(density) { CLOSE_DRAG.toPx() } / px
                val flick = with(density) { CLOSE_FLICK.toPx() }
                // The finger's own position, unclamped; the split follows it inside the limits and
                // gives a little (a quarter of the way, at most MAX_GIVE) before the list's narrowest.
                var raw by remember { mutableFloatStateOf(0f) }
                var before by remember { mutableFloatStateOf(0f) }
                fun follow() {
                    split.fraction = when {
                        raw < minF -> minF - ((minF - raw) * 0.25f).coerceAtMost(give)
                        else -> raw.coerceAtMost(1f)
                    }
                    pushed.follow((split.fraction - maxF).coerceAtLeast(0f) * px)
                    val p = ((raw - maxF) / closeAt).coerceIn(0f, 1f)
                    if ((p >= 1f) != (closeProgress >= 1f)) {
                        haptics.performHapticFeedback(if (p >= 1f) HapticFeedbackType.GestureThresholdActivate else HapticFeedbackType.SegmentTick)
                    }
                    closeProgress = p
                }
                VerticalDragHandle(
                    interactionSource = drag,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        // Centred on the gutter by its measured width (the handle is wider than it looks).
                        .layout { measurable, constraints ->
                            val p = measurable.measure(constraints.copy(minWidth = 0))
                            layout(p.width, p.height) { p.place((listWidth + PANE_GUTTER / 2).roundToPx() - p.width / 2, 0) }
                        }
                        .draggable(
                            rememberDraggableState { dx -> raw += dx / px; follow() },
                            Orientation.Horizontal,
                            interactionSource = drag,
                            onDragStarted = { before = fraction; raw = fraction },
                            onDragStopped = { v ->
                                if (closeProgress >= 1f || (raw > maxF && v > flick)) {
                                    // Pushed off the screen: the whole column closes, however many
                                    // pages are open in it, and the split goes back to what it was, unsaved.
                                    closing = true
                                    split.fraction = before
                                    onClose()
                                } else {
                                    split.settle(minF, maxF)
                                    pushed.animateTo(0f, motion.defaultSpatialSpec())
                                    closeProgress = 0f
                                }
                            },
                        ),
                )
            }
        }
    }
}

/** Space between the list and detail columns, holding the drag handle. */
private val PANE_GUTTER = Space.gutter

/** The narrowest either column gets: about the cover screen's width, where post buttons fit. */
private val MIN_PANE = 360.dp

/** How far a column gives past its minimum while the divider is dragged on. */
private val MAX_GIVE = 24.dp

/** Dragging this far past the right column's narrowest closes it on release; a quicker flick does too. */
private val CLOSE_DRAG = 40.dp
private val CLOSE_FLICK = 500.dp
