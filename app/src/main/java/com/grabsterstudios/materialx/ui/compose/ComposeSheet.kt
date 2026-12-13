package com.grabsterstudios.materialx.ui.compose

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.util.lerp
import com.grabsterstudios.materialx.ui.common.GestureBackHandler
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import com.grabsterstudios.materialx.designsystem.LocalBrandInk
import com.grabsterstudios.materialx.designsystem.Motion
import com.grabsterstudios.materialx.ui.common.rememberGestureProgress

/**
 * Writing a post, reply, quote or a whole thread, full screen (D32). The composer grows out of
 * the button that opened it and shrinks back into it; the keyboard only comes up once it has
 * arrived. Each post of a thread has its own media and character ring. Leaving with something
 * written asks first. Publishing continues in the background with progress in a snackbar.
 */
@Composable
fun ComposeSheet(controller: ComposeController) {
    val request = controller.request
    val motion = MaterialTheme.motionScheme
    // 0 = folded into its button, 1 = full screen. A container transform (D54): the panel starts
    // as an exact copy of the button that was tapped (bounds, corners, colour, icon) and grows to
    // the screen on the spatial spring. Inside it's a fade-through: the button's icon is gone in
    // the first quarter, then the composer, laid out full size and scaled to the panel's width,
    // fades in. Closing runs the same backwards into the button.
    val progress = remember { Animatable(0f) }
    // Predictive back: 0..1 while a back gesture is in progress.
    val back = rememberGestureProgress()
    var present by remember { mutableStateOf(false) }
    var arrived by remember { mutableStateOf(false) }
    // The composer itself joins from the second frame: the first one only has to draw the
    // button copy, so the morph starts on time instead of after a long first frame.
    var contentOn by remember { mutableStateOf(false) }
    val closer = remember { arrayOfNulls<() -> Unit>(1) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(request) {
        if (request != null) {
            present = true
            back.snap(0f)
            // The composer joins on the second frame (its first composition is long); the morph
            // starts on the first, on a clock that can't skip ahead (see morphTo).
            launch { withFrameNanos { }; contentOn = true }
            morphTo(progress, 1f, CONTAINER_OPEN_MS)
            // Only now the keyboard: rising earlier squeezed the composer while it was still growing.
            arrived = true
        } else if (present) {
            arrived = false
            morphTo(progress, 0f, CONTAINER_CLOSE_MS)
            back.snap(0f)
            present = false
            contentOn = false
        }
    }
    // Back while open always lands here (never falls through and closes the app): with the
    // keyboard up it only puts the keyboard away, and the panel doesn't preview a close.
    @OptIn(ExperimentalLayoutApi::class)
    val imeUp = WindowInsets.isImeVisible
    val imeNow by rememberUpdatedState(imeUp)
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = LocalFocusManager.current
    GestureBackHandler(
        enabled = request != null,
        onProgress = { p -> if (!imeNow) back.follow(p) },
        onCancel = { back.animateTo(0f, motion.fastSpatialSpec()) },
        onBack = {
            if (imeNow) { focus.clearFocus(); keyboard?.hide(); back.snap(0f) }
            else closer[0]?.invoke() ?: controller.close()
        },
    )
    // Stay composed until the exit animation finishes.
    if (!present && request == null) return
    val shown = remember { arrayOfNulls<ComposeRequest>(1) }
    if (request != null) shown[0] = request
    val active = request ?: shown[0] ?: return

    val density = LocalDensity.current
    val window = LocalWindowInfo.current.containerSize
    val colors = MaterialTheme.colorScheme
    val fabCorner = with(density) { 16.dp.toPx() }
    val edge = with(density) { 24.dp.toPx() }
    val ink = LocalBrandInk.current
    val source = controller.source
    val sourceColor = source?.color ?: ink?.fab ?: colors.primaryContainer
    val sourceContent = source?.contentColor ?: ink?.onFab ?: colors.onPrimaryContainer
    val full = Rect(0f, 0f, window.width.toFloat(), window.height.toFloat())
    val captured = source?.bounds ?: Rect(Offset(full.center.x, full.height * 0.85f), 66f)
    // Where the button is now (read every frame): the post can move while the composer is open
    // (live counts resize the pill, the feed shifts), and closing lands on the button, not on
    // where it was. Off screen: its last known spot.
    val lastSeen = remember(source) { arrayOf(captured) }
    fun from(): Rect = source?.live?.invoke()?.takeIf { it.width > 0f && it.height > 0f }?.also { lastSeen[0] = it } ?: lastSeen[0]
    val fromCorner = minOf(source?.cornerPx ?: fabCorner, captured.minDimension / 2)
    // The panel's bounds at progress p: the button's at 0, the window's at 1.
    fun panel(p: Float): Rect {
        val from = from()
        return Rect(
            lerp(from.left, full.left, p), lerp(from.top, full.top, p),
            lerp(from.right, full.right, p), lerp(from.bottom, full.bottom, p),
        )
    }
    Box(
        Modifier.fillMaxSize().zIndex(10f).graphicsLayer {
            val p = progress.value.coerceIn(0f, 1f)
            // A released back gesture's shrink and drift fade out as the panel folds, so it lands
            // exactly on the button (kept at full strength, the copy ended up beside it).
            val b = back.value * p
            val r = panel(p)
            val corner = lerp(fromCorner, 0f, p) + b * 2 * fabCorner
            shape = object : Shape {
                override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density) =
                    Outline.Rounded(RoundRect(r, CornerRadius(corner)))
            }
            clip = true
            // Following a back gesture: the panel shrinks a little and drifts toward the edge.
            val s = 1f - 0.1f * b
            scaleX = s; scaleY = s
            translationX = b * edge
        },
    ) {
        // Every per-frame value is read in draw/layer lambdas, so the morph never recomposes.
        val surface = colors.surface
        Box(Modifier.fillMaxSize().drawBehind {
            drawRect(lerp(sourceColor, surface, Motion.window(progress.value, 0f, 0.5f)))
        })
        val shot = source?.snapshot
        val shotAt = source?.snapshotBounds
        if (shot != null && shotAt != null && captured.width > 0f && captured.height > 0f) {
            // Where the recorded node sits relative to the pill (its touch padding).
            val pad = Offset(shotAt.left - captured.left, shotAt.top - captured.top)
            // The button itself (recorded as it's drawn: icon, count, colour) at its own size,
            // riding the centre of the growing panel and gone in the first sixth; closing, it comes
            // back as the panel lands on it. (Stretched with the panel it smeared.)
            Box(
                Modifier.fillMaxSize()
                    .graphicsLayer { alpha = 1f - Motion.window(progress.value.coerceIn(0f, 1f), 0f, 0.16f) }
                    .drawBehind {
                        if (shot.isReleased) return@drawBehind
                        val r = panel(progress.value.coerceIn(0f, 1f))
                        val from = from()
                        translate(r.center.x - from.width / 2 + pad.x, r.center.y - from.height / 2 + pad.y) {
                            drawLayer(shot)
                        }
                    },
            )
        } else Box(
            Modifier.fillMaxSize().graphicsLayer {
                val p = progress.value.coerceIn(0f, 1f)
                alpha = 1f - Motion.window(p, 0f, 0.25f)
                val r = panel(p)
                translationX = r.center.x - size.width / 2
                translationY = r.center.y - size.height / 2
            },
            contentAlignment = Alignment.Center,
        ) { Icon(source?.icon ?: Icons.Filled.Edit, null, tint = sourceContent) }
        // The composer: full-size layout scaled to the panel's width from its top-left corner (a
        // window cut out of the full screen showed whatever happened to sit under the button).
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                val p = progress.value.coerceIn(0f, 1f)
                alpha = Motion.window(p, 0.3f, 0.8f)
                val r = panel(p)
                val s = if (full.width > 0f) r.width / full.width else 1f
                transformOrigin = TransformOrigin(0f, 0f)
                scaleX = s; scaleY = s
                translationX = r.left; translationY = r.top
            },
        ) {
            if (contentOn) ComposeContent(
                request = active,
                arrived = arrived,
                onClosed = { controller.close() },
                registerCloser = { closer[0] = it },
                onKeepOpen = { back.animateTo(0f, motion.fastSpatialSpec()) },
            )
        }
    }
}

/** M3 container transform lengths: growing open, shrinking back. */
private const val CONTAINER_OPEN_MS = 500
private const val CONTAINER_CLOSE_MS = 400

/**
 * Moves [progress] to [target] on M3's emphasized curve over [durationMs], one frame at a time.
 * Time advances by at most one frame per frame: when a frame runs long (the composer's first
 * composition), the morph waits for it instead of jumping ahead, so it never skips from the
 * button to nearly full screen.
 */
private suspend fun morphTo(progress: Animatable<Float, *>, target: Float, durationMs: Int) {
    val from = progress.value
    if (from == target) return
    var elapsed = 0f
    var last = withFrameNanos { it }
    while (elapsed < durationMs) {
        val now = withFrameNanos { it }
        elapsed += ((now - last) / 1_000_000f).coerceAtMost(MAX_FRAME_MS)
        last = now
        val f = (elapsed / durationMs).coerceAtMost(1f)
        progress.snapTo(lerp(from, target, Motion.EmphasizedPath.transform(f)))
    }
}

/** The most a single frame may move the morph on (a 60 Hz frame). */
private const val MAX_FRAME_MS = 17f
