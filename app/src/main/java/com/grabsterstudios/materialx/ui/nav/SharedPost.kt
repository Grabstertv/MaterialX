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
 * Container transform for opening a post on compact screens: the card in a list and the detail
 * screen share bounds keyed by the post id, so the card expands into the page and shrinks back
 * on back (also after a predictive back gesture). Off in the two-pane layout, where the post stays
 * in the list and its thread opens beside it.
 *
 * Both sides keep their own layout and are scaled to the moving bounds (re-measuring them every
 * frame made the text reflow). Their contents fade *through* rather than cross: the card's fades
 * out quickly, then the page's fades in, so the two never show doubled. The parts both sides have
 * in common, the avatar and the media, travel on their own ([sharedPostPart]).
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedPost(id: String): Modifier {
    val shared = LocalSharedTransition.current ?: return this
    if (LocalPaneRole.current != PaneRole.Single) return this
    val scope = LocalNavAnimatedContentScope.current
    val bounds = MaterialTheme.motionScheme.defaultSpatialSpec<Rect>()
    return with(shared) {
        this@sharedPost.sharedBounds(
            rememberSharedContentState("post:$id"),
            animatedVisibilityScope = scope,
            enter = fadeIn(tween(FADE_IN_MS, delayMillis = FADE_OUT_MS)),
            exit = fadeOut(tween(FADE_OUT_MS)),
            boundsTransform = { _, _ -> bounds },
            resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(ContentScale.FillWidth, Alignment.TopCenter),
        )
    }
}

/** A piece of a post that both the card and its page show (avatar, media), moving between them. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedPostPart(id: String, part: String): Modifier {
    val shared = LocalSharedTransition.current ?: return this
    if (LocalPaneRole.current != PaneRole.Single) return this
    val scope = LocalNavAnimatedContentScope.current
    val bounds = MaterialTheme.motionScheme.defaultSpatialSpec<Rect>()
    return with(shared) {
        this@sharedPostPart.sharedElement(
            rememberSharedContentState("post:$id:$part"),
            animatedVisibilityScope = scope,
            boundsTransform = { _, _ -> bounds },
        )
    }
}

private const val FADE_OUT_MS = 90
private const val FADE_IN_MS = 210
