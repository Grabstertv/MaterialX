package com.grabsterstudios.materialx.ui.timeline

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.core.spring
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import java.util.WeakHashMap
import kotlin.math.abs

/** Jump straight to this item first; only the last stretch is animated. */
private const val JUMP_TO_ITEM = 6
/** Scroll speed (px/s) per pixel of blur, and the most blur there can be. */
private const val SPEED_PER_BLUR_PX = 1400f
private const val MAX_BLUR_PX = 14f
/** Critically damped: quick, and it lands on the top without bouncing past it. */
private val toTop = spring<Float>(dampingRatio = 1f, stiffness = 320f)

private val blurs = WeakHashMap<LazyListState, MutableFloatState>()

/** How much vertical motion blur this list shows right now (px). */
fun LazyListState.motionBlur(): MutableFloatState = synchronized(blurs) { blurs.getOrPut(this) { mutableFloatStateOf(0f) } }

/**
 * Back to the top fast (D52): far down, jump to a few items from the top without animating, then
 * one spring covers the rest. While it moves, the list blurs along the scroll in step with the
 * speed, and the blur is gone by the time it lands, so the top arrives sharp.
 */
suspend fun LazyListState.fastScrollToTop() {
    val blur = motionBlur()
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
    }
}

/** Draws [LazyListState.motionBlur] on the list: a vertical-only blur (Android 12+, our minimum). */
fun Modifier.scrollMotionBlur(state: LazyListState): Modifier = graphicsLayer {
    val r = state.motionBlur().floatValue
    renderEffect = if (r > 0.5f) BlurEffect(0f, r, TileMode.Decal) else null
}

/** Pixels above the top of the screen, guessing unseen items from the ones on screen. */
private fun LazyListState.remainingEstimate(): Float {
    val sizes = layoutInfo.visibleItemsInfo.map { it.size }
    val avg = if (sizes.isEmpty()) 0f else sizes.average().toFloat()
    return firstVisibleItemIndex * avg + firstVisibleItemScrollOffset
}
