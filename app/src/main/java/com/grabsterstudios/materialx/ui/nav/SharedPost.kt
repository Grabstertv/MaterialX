package com.grabsterstudios.materialx.ui.nav

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation3.ui.LocalNavAnimatedContentScope

/**
 * Container transform for opening a post on compact screens: the card in a list and the detail
 * screen share bounds keyed by the post id, so the card expands into the page and shrinks back
 * on back (also while a predictive back gesture is in progress). Off in the two-pane layout,
 * where the post stays in the list and its thread opens beside it.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedPost(id: String): Modifier {
    val shared = LocalSharedTransition.current ?: return this
    if (LocalPaneRole.current != PaneRole.Single) return this
    val scope = LocalNavAnimatedContentScope.current
    return with(shared) {
        this@sharedPost.sharedBounds(
            rememberSharedContentState("post:$id"),
            animatedVisibilityScope = scope,
            resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
        )
    }
}
