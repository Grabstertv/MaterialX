package com.grabsterstudios.materialx.data.gif

import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * How a video becomes a GIF (D91): its size, which frames go in, and how long each one shows. GIFs
 * grow with every pixel of every frame, so big ones shrink, fast ones skip frames evenly (never an
 * uneven stutter), and long ones shrink further so the file stays small enough to send.
 */
class GifPlan(val width: Int, val height: Int, /** Every how many frames one is taken. */ val step: Int, /** Hundredths of a second, one per frame taken. */ val delays: List<Int>) {
    companion object {
        const val MAX_SIDE = 640
        const val MAX_FPS = 25.5
        /** Pixels over all frames: 640×360 for about 17 s at 15 frames a second. */
        const val MAX_PIXELS = 60_000_000.0
        const val MIN_SIDE = 240

        /** [timesUs]: when each frame shows, in order; [durationUs]: when the last one ends. */
        fun of(width: Int, height: Int, timesUs: List<Long>, durationUs: Long): GifPlan {
            require(width > 0 && height > 0 && timesUs.isNotEmpty())
            val start = timesUs.first()
            // The end isn't always written down right: at least one ordinary frame after the last.
            val usual = if (timesUs.size > 1) (timesUs.last() - start) / (timesUs.size - 1) else 100_000L
            val end = max(durationUs, timesUs.last() + max(usual, 20_000L).coerceAtMost(1_000_000L)).coerceAtMost(timesUs.last() + 2_000_000L)
            val fps = timesUs.size * 1_000_000.0 / (end - start)
            val step = ceil(fps / MAX_FPS).toInt().coerceAtLeast(1)
            val taken = timesUs.filterIndexed { i, _ -> i % step == 0 }
            // Rounded from the start each time, so the rounding never adds up.
            val marks = (taken + end).map { ((it - start) / 10_000.0).roundToInt() }
            val delays = marks.zipWithNext { a, b -> (b - a).coerceAtLeast(2) }
            var scale = minOf(1.0, MAX_SIDE.toDouble() / max(width, height))
            val pixels = width * scale * height * scale * taken.size
            if (pixels > MAX_PIXELS) scale = max(scale * sqrt(MAX_PIXELS / pixels), minOf(scale, MIN_SIDE.toDouble() / max(width, height)))
            return GifPlan((width * scale).roundToInt().coerceAtLeast(1), (height * scale).roundToInt().coerceAtLeast(1), step, delays)
        }
    }
}
