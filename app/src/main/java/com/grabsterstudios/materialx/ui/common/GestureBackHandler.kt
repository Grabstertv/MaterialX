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
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job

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

/** True while the app drawer is open (or opening); page back handlers then leave Back to it. */
val LocalDrawerOpen = compositionLocalOf { false }

/**
 * A value that follows a back gesture (D54). The finger's progress is written straight into it
 * from the gesture callback, so it moves on that very frame (launching a coroutine per event to
 * snap an Animatable put it a frame behind). Cancel and commit animate on from wherever it is.
 */
@Stable
class GestureProgress internal constructor(private val scope: CoroutineScope) {
    var value by mutableFloatStateOf(0f)
        private set
    private var job: Job? = null

    /** The gesture moved: take its progress as is. */
    fun follow(p: Float) { job?.cancel(); value = p }

    fun snap(p: Float) = follow(p)

    /** Animate from the current value to [target], then run [then]. */
    fun animateTo(target: Float, spec: AnimationSpec<Float>, then: () -> Unit = {}) {
        job?.cancel()
        job = scope.launch {
            androidx.compose.animation.core.animate(value, target, animationSpec = spec) { v, _ -> value = v }
            then()
        }
    }
}

@Composable
fun rememberGestureProgress(): GestureProgress {
    val scope = rememberCoroutineScope()
    return remember { GestureProgress(scope) }
}
