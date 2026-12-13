package com.grabsterstudios.materialx.ui.nav

import androidx.compose.animation.EnterExitState
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import com.grabsterstudios.materialx.designsystem.Motion
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import java.util.WeakHashMap

/**
 * Opening a post on compact screens (D41, D54): the card in the list *is* the post at the top of
 * the page. Card and page hero share bounds keyed by the post id, so the post moves and grows as
 * one piece from where it was to where it lands on the spatial spring (back runs it in reverse, following the back gesture).
 * Off in the two-pane layout, where the post stays in the list and its thread opens beside it.
 *
 * Both sides keep their own layout and are scaled to the moving bounds (re-measuring them every
 * frame made the text reflow). Card and hero wrap their text differently, so they must never be
 * seen at once: it's a fade-through. The leaving side's *content* ([sharedPostContent]) is gone in
 * the first 90 ms while its surface stays, the arriving side's surface fades in underneath it
 * and its content follows. The container reads as one solid card the whole way.
 * If the hero isn't composed (the page was scrolled down), there is no pair and the page simply
 * fades: nothing waits for a target that isn't there.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedPost(id: String): Modifier {
    if (!morphs(id)) return this
    val shared = LocalSharedTransition.current ?: return this
    val scope = LocalNavAnimatedContentScope.current
    val bounds = MaterialTheme.motionScheme.defaultSpatialSpec<Rect>()
    // The morph is drawn above every page (the shared-transition overlay), so on its own it would
    // pass over the list's header on its way into a card that sits partly under it. A card in a
    // list clips the morph to that list's visible area; the page's post, going back into its card,
    // uses the card's list area too (remembered per post).
    val viewport = LocalListViewport.current
    if (viewport != null) ListViewports.byPost[id] = viewport
    val leaving = scope.transition.targetState == EnterExitState.PostExit
    val area: (() -> Rect?)? = when {
        viewport != null -> { { viewport.value } }
        leaving -> { { ListViewports.byPost[id]?.value } }
        else -> null
    }
    return with(shared) {
        this@sharedPost.sharedBounds(
            rememberSharedContentState("post:$id"),
            animatedVisibilityScope = scope,
            // Surfaces: the arriving one fades in under the leaving content, the leaving one only
            // goes once its content has (see sharedPostContent).
            enter = fadeIn(Motion.fadeInSpec(delay = 0)),
            exit = fadeOut(Motion.fadeInSpec()),
            boundsTransform = { _, _ -> bounds },
            resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(ContentScale.FillWidth, Alignment.TopCenter),
            // No area: no clip (what the default does for a post that isn't inside another shared element).
            clipInOverlayDuringTransition = ViewportClip(area ?: { null }),
        )
    }
}

/**
 * The inside of a [sharedPost] container: fades out first when leaving and in last when arriving,
 * so the card's and the hero's text never overlap. A no-op for posts that aren't morphing.
 */
@Composable
fun Modifier.sharedPostContent(id: String): Modifier {
    if (!morphs(id) || LocalSharedTransition.current == null) return this
    val transition = LocalNavAnimatedContentScope.current.transition
    val alpha = transition.animateFloat(
        transitionSpec = { if (targetState == EnterExitState.Visible) Motion.fadeInSpec() else Motion.fadeOutSpec() },
        label = "postContent",
    ) { if (it == EnterExitState.Visible) 1f else 0f }
    return graphicsLayer { this.alpha = alpha.value }
}

@Composable
private fun morphs(id: String): Boolean =
    LocalPaneRole.current == PaneRole.Single &&
        // Only the post being opened or closed morphs; the same post elsewhere (Home and a profile) stays put.
        LocalMorphingPost.current == id

/** Id of the post whose page is opening or closing in this tab (null otherwise); see [sharedPost]. */
val LocalMorphingPost = compositionLocalOf<String?> { null }

/** The visible area (in window coordinates) of the list a post card sits in; see [sharedPost]. */
val LocalListViewport = compositionLocalOf<androidx.compose.runtime.State<Rect>?> { null }

/** Which list each morphing post's card was in, so its page's post can go back into that area. */
private object ListViewports {
    val byPost = WeakHashMap<String, androidx.compose.runtime.State<Rect>>()
}

/** Clips the overlaid morph to a list's top and bottom edges (full width). */
@OptIn(ExperimentalSharedTransitionApi::class)
private class ViewportClip(private val area: () -> Rect?) : SharedTransitionScope.OverlayClip {
    override fun getClipPath(
        sharedContentState: SharedTransitionScope.SharedContentState,
        bounds: Rect,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Path? {
        val r = area()?.takeIf { it.height > 0f } ?: return null
        return Path().apply { addRect(Rect(-100_000f, r.top, 100_000f, r.bottom)) }
    }
}
