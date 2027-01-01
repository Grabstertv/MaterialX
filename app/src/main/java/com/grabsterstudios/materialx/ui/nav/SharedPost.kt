package com.grabsterstudios.materialx.ui.nav

import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import com.grabsterstudios.materialx.designsystem.Motion
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import java.util.WeakHashMap
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline

/**
 * Opening a post on compact screens (D41, D54, D68, D69): the card in the list *is* the post at the
 * top of the page. Card and page hero share bounds keyed by the post id, so the post moves and
 * grows as one piece from where it was to where it lands (back runs it in reverse, following the
 * back gesture). A reply row on a post page does the same into its own page ([side] = Row).
 * With two columns the left one takes no part (its post stays in the list and its thread opens beside
 * it); pages opened inside the right column do, on that column's own transition (D97).
 *
 * The container is laid out at the moving bounds; its parts ([sharedPart]) and text
 * ([morphingText]) move and grow on their own, and the rest of each side ([sharedPostContent])
 * fades through. If the page's hero isn't on screen (scrolled away), it comes back in from the
 * edge of the list to shrink into its card (the page's phantom hero, D69 round 4).
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedPost(id: String, shape: Shape = RectangleShape, side: TextSide = TextSide.Card): Modifier {
    if (!morphs(id)) return this
    val shared = LocalSharedTransition.current ?: return this
    val scope = LocalNavAnimatedContentScope.current
    val bounds = morphSpec<Rect>()
    // The morph is drawn above every page (the shared-transition overlay), so on its own it would
    // pass over the list's header on its way into a card that sits partly under it. A card in a
    // list clips the morph to that list's visible area; the page's post, going back into its card,
    // uses the card's list area too (remembered per post).
    val viewport = LocalListViewport.current
    val page = side == TextSide.Page
    if (viewport != null && !page) ListViewports.byPost[id] = viewport
    val area: (() -> Rect?)? = when {
        // The open post stays inside its page's list area and the area of the list it came from (it
        // passed over the page's top bar when it landed partly under it, D69).
        page -> { { both(viewport?.value, ListViewports.byPost[id]?.value) } }
        viewport != null -> { { viewport.value } }
        else -> null
    }
    return with(shared) {
        this@sharedPost
            .onGloballyPositioned { MorphBounds.put(id, side, it.boundsInWindow()) }
            .sharedBounds(
                rememberSharedContentState("post:$id"),
                animatedVisibilityScope = scope,
                // Surfaces: the arriving one fades in under the leaving content, the leaving one only
                // goes once its content has (see sharedPostContent).
                enter = fadeIn(Motion.fadeInSpec(delay = 0)),
                exit = fadeOut(Motion.fadeInSpec()),
                boundsTransform = { _, _ -> bounds },
                // Laid out at the moving bounds, so the surface itself grows and shrinks with them (scaled,
                // it kept its own height and the other post's surface showed past it). Its content doesn't
                // reflow: the text and parts are shared elements of their own, at their own sizes.
                resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
                // Clipped to its own moving, rounded shape (the open post is taller than its card: its
                // surface and rows tuck in instead of spilling over the next card), and to the list's area.
                // The parts inside are clipped by this too (their default is the parent's clip).
                clipInOverlayDuringTransition = MorphClip(id, shape, area ?: { null }),
            )
    }
}

/**
 * A reply row that shows the same on both pages (the thread path above an opened reply, D69):
 * it just moves, as one piece, from where it was to where it sits on the other page.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedRow(id: String): Modifier {
    if (!moves(id)) return this
    val shared = LocalSharedTransition.current ?: return this
    val scope = LocalNavAnimatedContentScope.current
    val bounds = morphSpec<Rect>()
    val viewport = LocalListViewport.current
    return with(shared) {
        this@sharedRow.sharedElement(
            rememberSharedContentState("post:$id"), scope,
            boundsTransform = { _, _ -> bounds },
            clipInOverlayDuringTransition = MorphClip(id, RectangleShape) { viewport?.value },
        )
    }
}

/** The part of the screen inside both areas (top and bottom edges; either may be missing). */
private fun both(a: Rect?, b: Rect?): Rect? = when {
    a == null || a.height <= 0f -> b
    b == null || b.height <= 0f -> a
    else -> Rect(a.left, maxOf(a.top, b.top), a.right, minOf(a.bottom, b.bottom))
}

/**
 * The inside of a [sharedPost] container: fades out first when leaving and in last when arriving,
 * so the card's and the hero's text never overlap. A no-op for posts that aren't morphing.
 */
@Composable
fun Modifier.sharedPostContent(id: String): Modifier {
    if (!morphs(id) || LocalSharedTransition.current == null) return this
    // In step with the bounds (see [rememberMorphProgress]): the leaving side's rows are gone by
    // 35 %, the arriving side's come in after, in place the moment the bounds land.
    val progress = rememberMorphProgress()
    return graphicsLayer { this.alpha = ((progress.value - 0.35f) / 0.65f).coerceIn(0f, 1f) }
}

@Composable
internal fun morphs(id: String): Boolean =
    !com.grabsterstudios.materialx.designsystem.LocalReducedMotion.current && LocalPaneRole.current != PaneRole.List &&
        // Only the posts being opened or closed morph; the same post elsewhere (Home and a profile) stays put.
        id in LocalMorph.current.ids

@Composable
internal fun moves(id: String): Boolean =
    !com.grabsterstudios.materialx.designsystem.LocalReducedMotion.current && LocalPaneRole.current != PaneRole.List && id in LocalMorph.current.moving

/** How a [sharedPart] fits the moving bounds. */
enum class PartFit {
    /** Drawn at its own layout and scaled (avatar, media, quote): the same picture, bigger or smaller. */
    Scale,
    /** Laid out again at each size (an action pill growing into the large button). */
    Remeasure,
    /** Kept at its own size and moved (the name line, which is the same size on both). */
    Move,
}

/**
 * One part of a morphing post (D68): the card's part and the page's part share bounds keyed by
 * post id and [part], drawn above the container so the part itself moves and grows into place,
 * fully visible, instead of fading through with the rest. Identical on both sides, the two copies
 * overlap; the arriving one comes up over the leaving one, which stays opaque until then.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedPart(id: String, part: String, fit: PartFit = PartFit.Scale): Modifier {
    if (!morphs(id)) return this
    val shared = LocalSharedTransition.current ?: return this
    val scope = LocalNavAnimatedContentScope.current
    val bounds = morphSpec<Rect>()
    val state = with(shared) { rememberSharedContentState("post-$part:$id") }
    val progress = rememberMorphProgress()
    return with(shared) {
        if (fit == PartFit.Move) {
            this@sharedPart.sharedElement(state, scope, boundsTransform = { _, _ -> bounds }, zIndexInOverlay = 1f, clipInOverlayDuringTransition = PartClip(id)).skipToLookaheadSize()
        } else {
            this@sharedPart.sharedBounds(
                state, scope,
                // Faded on the morph's own progress below, not on a clock: a timed fade could still be
                // showing the copy that's leaving when the morph ended, and it vanished on the last frame.
                enter = EnterTransition.None,
                exit = ExitTransition.None,
                boundsTransform = { _, _ -> bounds },
                resizeMode = if (fit == PartFit.Scale) SharedTransitionScope.ResizeMode.scaleToBounds(ContentScale.Fit, Alignment.Center)
                else SharedTransitionScope.ResizeMode.RemeasureToBounds,
                zIndexInOverlay = 1f,
                // Inside the post as it moves: a part from far down a long page can't fly over the next card.
                clipInOverlayDuringTransition = PartClip(id),
            ).graphicsLayer { alpha = partAlpha(progress.value) }
        }
    }
}

/**
 * A part copy's opacity at morph progress [p] (1 = drawn as this copy). The two copies' progress
 * adds up to 1, so one of them is always opaque (no see-through mid-morph); the arriving copy is in
 * by 45 % and the leaving one is gone by 90 %, well before the bounds land.
 */
private fun partAlpha(p: Float): Float = ((p - 0.1f) / 0.35f).coerceIn(0f, 1f)

/** The visible area (in window coordinates) of the list a post card sits in; see [sharedPost]. */
val LocalListViewport = compositionLocalOf<androidx.compose.runtime.State<Rect>?> { null }

/** Which list each morphing post's card was in, so its page's post can go back into that area. */
private object ListViewports {
    val byPost = WeakHashMap<String, androidx.compose.runtime.State<Rect>>()
}

/**
 * Where each copy of a morphing post sits on screen (window coordinates): the page's hero, and the
 * card or row it comes from (the most recently placed one), for [followHero].
 */
internal object MorphBounds {
    private val byKey = HashMap<String, Pair<Rect, Long>>()
    private var clock = 0L
    fun put(id: String, side: TextSide, r: Rect) {
        if (byKey.size > 128) byKey.clear()
        byKey["$id|$side"] = r to ++clock
    }
    fun page(id: String): Rect? = byKey["$id|${TextSide.Page}"]?.first
    fun source(id: String): Rect? =
        listOfNotNull(byKey["$id|${TextSide.Card}"], byKey["$id|${TextSide.Row}"]).maxByOrNull { it.second }?.first
}

/** Which edge of the hero a page row follows; see [followHero]. */
enum class HeroEdge { Top, Bottom }

/**
 * A page row next to the morphing hero (D69): it rides along with the hero's [edge] while the
 * hero grows out of its card or row, so the replies rise into place under it (and the rows above
 * come down with it) instead of appearing from nowhere. The hero moves on [morphSpec] between the
 * two copies' bounds, so its edge at morph progress p is the two edges mixed by p.
 */
@Composable
fun Modifier.followHero(id: String, edge: HeroEdge = HeroEdge.Bottom): Modifier {
    if (!morphs(id) || LocalSharedTransition.current == null) return this
    val progress = rememberMorphProgress()
    val transition = LocalNavAnimatedContentScope.current.transition
    return graphicsLayer {
        val p = progress.value
        if (!transition.isRunning || p >= 1f) return@graphicsLayer
        val own = MorphBounds.page(id) ?: return@graphicsLayer
        val from = MorphBounds.source(id) ?: return@graphicsLayer
        val d = if (edge == HeroEdge.Bottom) from.bottom - own.bottom else from.top - own.top
        translationY = (1f - p) * d
    }
}

/**
 * The one spring every piece of a post morph moves on (D68): the container, its parts, the text
 * and the rows that fade. Critically damped, so everything lands together without a bounce, and
 * a back swipe can scrub it.
 */
internal fun <T> morphSpec(): FiniteAnimationSpec<T> = spring(dampingRatio = 1f, stiffness = 550f)

/**
 * The open post's page around the morphing post (replies, other rows): gone in the first stretch of
 * the morph's own clock when going back, so it doesn't linger half-seen over the list while a slow
 * back swipe is held; it comes back if the swipe is cancelled.
 */
@Composable
fun Modifier.morphPageFade(id: String): Modifier {
    if (!morphs(id) || LocalSharedTransition.current == null) return this
    val progress = rememberMorphProgress()
    return graphicsLayer { alpha = ((progress.value - 0.6f) / 0.4f).coerceIn(0f, 1f) }
}

/**
 * 0 = drawn as the other copy, 1 = as this one: [morphSpec] on the page's own transition, exactly
 * like the shared bounds, so on a back swipe the text and rows follow the finger with them (checked
 * on the Fold with a held half swipe) and a cancelled swipe turns them all back.
 */
@Composable
internal fun rememberMorphProgress(): androidx.compose.runtime.State<Float> =
    LocalNavAnimatedContentScope.current.transition.animateFloat(transitionSpec = { morphSpec() }, label = "morph") {
        if (it == EnterExitState.Visible) 1f else 0f
    }

/** Clips the overlaid morph to its own shape at its current bounds, and to a list's top and bottom edges. */
@OptIn(ExperimentalSharedTransitionApi::class)
private class MorphClip(private val id: String, private val shape: Shape, private val area: () -> Rect?) : SharedTransitionScope.OverlayClip {
    override fun getClipPath(
        sharedContentState: SharedTransitionScope.SharedContentState,
        bounds: Rect,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Path? {
        val own = Path().apply { addOutline(shape.createOutline(bounds.size, layoutDirection, density)); translate(bounds.topLeft) }
        val r = area()?.takeIf { it.height > 0f }
        val clip = if (r == null) own else {
            val viewport = Path().apply { addRect(Rect(-100_000f, r.top, 100_000f, r.bottom)) }
            Path().apply { op(own, viewport, PathOperation.Intersect) }
        }
        PostClips.byPost[id] = clip
        return clip
    }
}

/** The latest clip of each morphing post (drawn before its parts in the same frame). */
private object PostClips {
    val byPost = HashMap<String, Path>()
}

/** Clips a part to its post's current clip ([MorphClip]). */
@OptIn(ExperimentalSharedTransitionApi::class)
internal class PartClip(private val id: String) : SharedTransitionScope.OverlayClip {
    override fun getClipPath(
        sharedContentState: SharedTransitionScope.SharedContentState,
        bounds: Rect,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Path? = PostClips.byPost[id]
}
