package com.grabsterstudios.materialx.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.navigationevent.NavigationEvent
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventHandler
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import kotlin.math.min
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

/**
 * A predictive back handler on the same dispatcher NavDisplay uses. While [enabled], a back
 * gesture reports its progress (0..1) to [onProgress] so the UI can follow the finger, then either
 * [onBack] (released) or [onCancel] (swiped back). [overlay] puts it above page navigation, for
 * things drawn over the pages (the composer, the media viewer).
 */
@Composable
fun GestureBackHandler(
    enabled: Boolean,
    onProgress: (Float) -> Unit,
    onCancel: () -> Unit,
    onBack: () -> Unit,
    overlay: Boolean = true,
) {
    val owner = LocalNavigationEventDispatcherOwner.current ?: return
    val progress by rememberUpdatedState(onProgress)
    val cancel by rememberUpdatedState(onCancel)
    val complete by rememberUpdatedState(onBack)
    val handler = remember {
        object : NavigationEventHandler<NavigationEventInfo>(NavigationEventInfo.None, false) {
            override fun onBackStarted(event: NavigationEvent) = progress(0f)
            // Eased: a thumb-length swipe (about a third of the width) already shows most of the effect.
            override fun onBackProgressed(event: NavigationEvent) = progress(ease(min(event.progress, 1f)))
            override fun onBackCancelled() = cancel()
            override fun onBackCompleted() = complete()
        }
    }
    // An open drawer sits above every page: its Back closes it first, so page handlers step aside.
    val drawerOpen = LocalDrawerOpen.current
    LaunchedEffect(enabled, drawerOpen) { handler.isBackEnabled = enabled && !drawerOpen }
    DisposableEffect(owner, overlay) {
        owner.navigationEventDispatcher.addHandler(
            handler, if (overlay) NavigationEventDispatcher.PRIORITY_OVERLAY else NavigationEventDispatcher.PRIORITY_DEFAULT,
        )
        onDispose { handler.remove() }
    }
}

/** Back-gesture progress, eased out (cubic). */
private fun ease(p: Float): Float { val q = 1f - p; return 1f - q * q * q }

/**
 * A page that follows the back gesture itself (M3 predictive back): it shrinks a little, drifts
 * toward the edge and rounds its corners while the finger moves, then [onBack] runs the page's
 * normal exit (for posts and profiles, the container transform back into their card). Used where
 * NavDisplay's seeked transition would blend two pages half-way.
 */
@androidx.compose.runtime.Composable
fun PredictiveBackPage(
    enabled: Boolean,
    onBack: () -> Unit,
    content: @androidx.compose.runtime.Composable () -> Unit,
) {
    val progress = rememberGestureProgress()
    val motion = androidx.compose.material3.MaterialTheme.motionScheme
    val committed = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    GestureBackHandler(
        enabled = enabled,
        overlay = false,
        onProgress = progress::follow,
        onCancel = { progress.animateTo(0f, motion.fastSpatialSpec()) },
        // Released: the page carries straight on from where the finger left it, shrinking the
        // rest of the way while it fades off the list (it never grows back first, and its shared
        // parts don't fly from their unshrunk spots: see LocalBackGestureCommitted).
        onBack = {
            committed.value = true
            onBack()
            progress.animateTo(1f, androidx.compose.animation.core.tween(BACK_EXIT_MS, easing = com.grabsterstudios.materialx.designsystem.Motion.EmphasizedDecelerate))
        },
    )
    androidx.compose.runtime.CompositionLocalProvider(LocalBackGestureCommitted provides committed.value) {
    androidx.compose.foundation.layout.Box(
        androidx.compose.ui.Modifier.graphicsLayer {
            val p = progress.value
            if (p > 0f) {
                val s = 1f - 0.1f * p
                scaleX = s; scaleY = s
                translationX = p * 16.dp.toPx()
                shape = androidx.compose.foundation.shape.RoundedCornerShape((32 * p).dp)
                clip = true
            }
        },
    ) { content() }
    }
}

/**
 * True inside a [PredictiveBackPage] once its back gesture has been released. Shared elements
 * (the post hero, the profile avatar) skip their flight then: their bounds would start from the
 * page's unshrunk layout and jump; the shrinking page fades out instead, over the card waiting
 * in place underneath.
 */
val LocalBackGestureCommitted = androidx.compose.runtime.compositionLocalOf { false }

/** How long a released back gesture takes to finish (page shrinking the rest of the way, fading). */
const val BACK_EXIT_MS = com.grabsterstudios.materialx.designsystem.Motion.BACK_EXIT_MS

/** True while the app drawer is open (or opening); page back handlers then leave Back to it. */
val LocalDrawerOpen = androidx.compose.runtime.compositionLocalOf { false }

/**
 * A value that follows a back gesture (D54). The finger's progress is written straight into it
 * from the gesture callback, so it moves on that very frame (launching a coroutine per event to
 * snap an Animatable put it a frame behind). Cancel and commit animate on from wherever it is.
 */
@androidx.compose.runtime.Stable
class GestureProgress internal constructor(private val scope: kotlinx.coroutines.CoroutineScope) {
    var value by androidx.compose.runtime.mutableFloatStateOf(0f)
        private set
    private var job: kotlinx.coroutines.Job? = null

    /** The gesture moved: take its progress as is. */
    fun follow(p: Float) { job?.cancel(); value = p }

    fun snap(p: Float) = follow(p)

    /** Animate from the current value to [target], then run [then]. */
    fun animateTo(target: Float, spec: androidx.compose.animation.core.AnimationSpec<Float>, then: () -> Unit = {}) {
        job?.cancel()
        job = scope.launch {
            androidx.compose.animation.core.animate(value, target, animationSpec = spec) { v, _ -> value = v }
            then()
        }
    }
}

@Composable
fun rememberGestureProgress(): GestureProgress {
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    return remember { GestureProgress(scope) }
}
