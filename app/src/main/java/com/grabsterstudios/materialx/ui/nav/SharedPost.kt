package com.grabsterstudios.materialx.ui.nav

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.ContentScale
import androidx.navigation3.ui.LocalNavAnimatedContentScope

/**
 * Opening a post on compact screens (D41): the card in the list *is* the post at the top of the
 * page. Card and page hero share bounds keyed by the post id, so the post moves and grows as one
 * piece (avatar, text, media together) from where it was to where it lands, while the page
 * around it fades in. Back runs the same in reverse. Off in the two-pane layout, where the post
 * stays in the list and its thread opens beside it.
 *
 * Both sides keep their own layout and are scaled to the moving bounds (re-measuring them every
 * frame made the text reflow); the two look alike, so they cross-fade in the first stretch of
 * the move and read as one card. If the hero isn't composed (the page was scrolled down), there
 * is no pair and the page simply fades: nothing waits for a target that isn't there.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedPost(id: String): Modifier {
    val shared = LocalSharedTransition.current ?: return this
    if (LocalPaneRole.current != PaneRole.Single) return this
    // A released back gesture: the shrinking page fades out over the card instead (no jump).
    if (com.grabsterstudios.materialx.ui.common.LocalBackGestureCommitted.current) return this
    // Only the post being opened or closed morphs; the same post elsewhere (Home and a profile) stays put.
    if (LocalMorphingPost.current != id) return this
    val scope = LocalNavAnimatedContentScope.current
    val bounds = MaterialTheme.motionScheme.defaultSpatialSpec<Rect>()
    return with(shared) {
        this@sharedPost.sharedBounds(
            rememberSharedContentState("post:$id"),
            animatedVisibilityScope = scope,
            enter = fadeIn(tween(CROSSFADE_MS)),
            exit = fadeOut(tween(CROSSFADE_MS)),
            boundsTransform = { _, _ -> bounds },
            resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(ContentScale.FillWidth, Alignment.TopCenter),
        )
    }
}

private const val CROSSFADE_MS = 180

/** Id of the post whose page is opening or closing in this tab (null otherwise); see [sharedPost]. */
val LocalMorphingPost = androidx.compose.runtime.compositionLocalOf<String?> { null }
