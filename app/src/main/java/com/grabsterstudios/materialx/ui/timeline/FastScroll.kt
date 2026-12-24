package com.grabsterstudios.materialx.ui.timeline

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.core.spring
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.grabsterstudios.materialx.LocalAppContainer
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filter
import java.util.WeakHashMap
import kotlin.math.abs
import kotlin.math.roundToInt
import android.graphics.RenderEffect

/** Jump straight to this item first; only the last stretch is animated. */
private const val JUMP_TO_ITEM = 6
/** Scroll speed (px/s) per pixel of blur, and the most blur there can be. */
private const val SPEED_PER_BLUR_PX = 1400f
private const val MAX_BLUR_PX = 14f
/** A flick only blurs above this speed (px/s), and less than a jump does at most. */
private const val FLING_BLUR_FROM = 7000f
private const val MAX_FLING_BLUR_PX = 10f

/**
 * The blur itself (D57): 5 samples spread along the scroll, averaged. Cheaper than a Gaussian
 * blur of the whole list (measured on the Fold, GPU p90 per frame: none 3 ms, this 5-6 ms, Gaussian
 * 7-9 ms of a 120 Hz frame's 8.3 ms), and at speed it reads the same.
 */
private const val SMEAR = """
uniform shader content;
uniform float radius;
half4 main(float2 p) {
    half4 c = half4(0);
    for (int i = -2; i <= 2; i++) {
        c += content.eval(p + float2(0.0, float(i) * radius / 2.0));
    }
    return c / 5.0;
}
"""
/** How much of each frame's speed goes into the smoothed speed (the rest is the previous one). */
private const val SMOOTHING = 0.35f
/** Critically damped: quick, and it lands on the top without bouncing past it. */
private val toTop = spring<Float>(dampingRatio = 1f, stiffness = 320f)

/** Per list: the blur radius drawn now, whether a jump to the top owns it, and scroll not yet measured. */
private class Blur {
    val radius = mutableFloatStateOf(0f)
    var jumping = false
    var pending = 0f
}

private val blurs = WeakHashMap<LazyListState, Blur>()
private fun LazyListState.blur(): Blur = synchronized(blurs) { blurs.getOrPut(this) { Blur() } }

/** How much vertical motion blur this list shows right now (px). */
fun LazyListState.motionBlur(): MutableFloatState = blur().radius

/**
 * Back to the top fast (D52): far down, jump to a few items from the top without animating, then
 * one spring covers the rest. While it moves, the list blurs along the scroll in step with the
 * speed, and the blur is gone by the time it lands, so the top arrives sharp.
 */
suspend fun LazyListState.fastScrollToTop() {
    val b = blur()
    val blur = b.radius
    b.jumping = true
    try {
        if (firstVisibleItemIndex > JUMP_TO_ITEM) scrollToItem(JUMP_TO_ITEM)
        val distance = remainingEstimate()
        if (distance > 0f) {
            scroll {
                // The distance is an estimate from the cards on screen. Once the first item is in
                // view the exact remaining distance is known: re-aim there, keeping the speed, so
                // it never stops short and jumps, nor runs into the top.
                val anim = AnimationState(0f)
                var target = distance
                var exact = false
                var moved = 0f
                while (true) {
                    var retarget: Float? = null
                    anim.animateTo(target, toTop, sequentialAnimation = true) {
                        val step = value - moved
                        moved = value
                        scrollBy(-step)
                        blur.floatValue = (abs(velocity) / SPEED_PER_BLUR_PX).coerceAtMost(MAX_BLUR_PX)
                        if (!exact && firstVisibleItemIndex == 0) {
                            exact = true
                            val real = moved + firstVisibleItemScrollOffset
                            if (abs(real - target) > 1f) { retarget = real; cancelAnimation() }
                        } else if (!exact && target - value < layoutInfo.viewportSize.height) {
                            // Nearly there by the estimate but the first item isn't in view yet: aim further.
                            val real = moved + remainingEstimate()
                            if (real > target + 1f) { retarget = real; cancelAnimation() }
                        }
                    }
                    target = retarget ?: break
                }
            }
        }
        scrollToItem(0)
    } finally {
        blur.floatValue = 0f
        b.jumping = false
    }
}

/**
 * Motion blur on the list (D52, D57), vertical only: during a jump to the top, and during a fast
 * flick, in step with its speed. Never while a finger drags the list: only the scroll a flick
 * hands to the list's parents counts, measured per frame only while the list moves, so a list at
 * rest or under the finger does no work. The radius is only read while drawing (no
 * recomposition). Off with the setting.
 */
@Composable
fun Modifier.scrollMotionBlur(state: LazyListState): Modifier {
    val wanted by LocalAppContainer.current.motionBlur.collectAsStateWithLifecycle()
    val on = wanted && !com.grabsterstudios.materialx.designsystem.LocalReducedMotion.current
    val b = remember(state) { state.blur() }
    val measure = remember(b) {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput) b.pending += consumed.y
                return Offset.Zero
            }
        }
    }
    // One shader for the list; each frame's effect takes a copy of its radius when it's made.
    val smear = remember { if (Build.VERSION.SDK_INT >= 33) RuntimeShader(SMEAR) else null }
    if (on) {
        LaunchedEffect(state, b) {
            snapshotFlow { state.isScrollInProgress }.filter { it }.collectLatest {
                b.pending = 0f
                var speed = 0f
                var last = withFrameNanos { it }
                while (true) {
                    val now = withFrameNanos { it }
                    val dt = ((now - last) / 1e9f).coerceAtLeast(0.001f)
                    last = now
                    speed += (abs(b.pending) / dt - speed) * SMOOTHING
                    b.pending = 0f
                    if (!b.jumping) b.radius.floatValue = ((speed - FLING_BLUR_FROM) / SPEED_PER_BLUR_PX).coerceIn(0f, MAX_FLING_BLUR_PX)
                    if (!state.isScrollInProgress && speed < FLING_BLUR_FROM) break
                }
                if (!b.jumping) b.radius.floatValue = 0f
            }
        }
    }
    return nestedScroll(measure).graphicsLayer {
        // Half-pixel steps: the same effect isn't rebuilt for changes nobody can see.
        val r = if (on) (b.radius.floatValue * 2f).roundToInt() / 2f else 0f
        renderEffect = when {
            r <= 0.5f -> null
            smear != null && Build.VERSION.SDK_INT >= 33 -> {
                smear.setFloatUniform("radius", r)
                RenderEffect.createRuntimeShaderEffect(smear, "content").asComposeRenderEffect()
            }
            else -> BlurEffect(0f, r, TileMode.Decal)
        }
    }
}

/** Pixels above the top of the screen, guessing unseen items from the ones on screen. */
private fun LazyListState.remainingEstimate(): Float {
    val sizes = layoutInfo.visibleItemsInfo.map { it.size }
    val avg = if (sizes.isEmpty()) 0f else sizes.average().toFloat()
    return firstVisibleItemIndex * avg + firstVisibleItemScrollOffset
}
