package com.grabsterstudios.materialx.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
    LaunchedEffect(enabled) { handler.isBackEnabled = enabled }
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
    val progress = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(0f) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val motion = androidx.compose.material3.MaterialTheme.motionScheme
    GestureBackHandler(
        enabled = enabled,
        overlay = false,
        onProgress = { p -> scope.launch { progress.snapTo(p) } },
        onCancel = { scope.launch { progress.animateTo(0f, motion.fastSpatialSpec()) } },
        // The exit starts at once (no pause at the end of the gesture); the page eases back to
        // full size while it leaves, so the two motions blend instead of running one after the other.
        onBack = { onBack(); scope.launch { progress.animateTo(0f, motion.fastSpatialSpec()) } },
    )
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
