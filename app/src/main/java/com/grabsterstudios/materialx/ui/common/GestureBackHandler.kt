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
            override fun onBackProgressed(event: NavigationEvent) = progress(min(event.progress, 1f))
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
