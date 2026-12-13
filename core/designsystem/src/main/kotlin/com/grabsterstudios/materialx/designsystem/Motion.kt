package com.grabsterstudios.materialx.designsystem

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.PathEasing
import androidx.compose.ui.graphics.Path
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable

/**
 * The app's motion rules (D54), in one place:
 * - Position, size, scale and bounds move on `MaterialTheme.motionScheme` spatial springs, with the
 *   gesture's velocity handed over when a finger lets go.
 * - Small controls fade and tint on the effects springs.
 * - Whole pages and containers whose content swaps use a timed fade-through: the old content is
 *   gone in the first stretch, the new one fades in after it, so two layouts are never seen on top
 *   of each other. (Effects springs settle in two or three frames, which made pages blink.)
 * - Timelines a gesture seeks through (predictive back) are linear: the system already eases the
 *   gesture's progress, a second curve makes the start lurch.
 */
object Motion {
    /** M3 emphasized decelerate: things arriving. */
    val EmphasizedDecelerate: Easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    /** M3 emphasized accelerate: things leaving. */
    val EmphasizedAccelerate: Easing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

    /**
     * M3's full emphasized curve (two parts: a gentle start, a quick middle, a long soft landing),
     * for container transforms: a button growing into a screen and back. It never overshoots.
     */
    val EmphasizedPath: Easing = PathEasing(
        Path().apply {
            moveTo(0f, 0f)
            cubicTo(0.05f, 0f, 0.133333f, 0.06f, 0.166666f, 0.4f)
            cubicTo(0.208333f, 0.82f, 0.25f, 1f, 1f, 1f)
        },
    )

    /** Fade-through: how long the old content takes to go, and the new one to arrive after it. */
    const val FADE_OUT_MS = 90
    const val FADE_IN_MS = 210

    /** One duration for everything a predictive back gesture seeks through. */
    const val PREDICTIVE_MS = 450


    fun <T> fadeOutSpec(): FiniteAnimationSpec<T> = tween(FADE_OUT_MS, easing = EmphasizedAccelerate)
    fun <T> fadeInSpec(delay: Int = FADE_OUT_MS): FiniteAnimationSpec<T> = tween(FADE_IN_MS, delay, EmphasizedDecelerate)

    /** The outgoing half of a fade-through. */
    fun fadeThroughOut(): ExitTransition = fadeOut(fadeOutSpec())
    /** The incoming half of a fade-through: waits for the outgoing half, then fades in. */
    fun fadeThroughIn(delay: Int = FADE_OUT_MS): EnterTransition = fadeIn(fadeInSpec(delay))

    /** A linear part of a seekable (predictive back) timeline. */
    fun <T> seek(durationMs: Int = PREDICTIVE_MS, delayMs: Int = 0): FiniteAnimationSpec<T> = tween(durationMs, delayMs, LinearEasing)

    /** 0 → 1 over [from]..[to] of an animation's own progress: fade-through for hand-driven morphs. */
    fun window(progress: Float, from: Float, to: Float): Float = ((progress - from) / (to - from)).coerceIn(0f, 1f)
}

/** Something appearing in place (a notice, a row, a strip): it grows open and fades in. */
@Composable
fun revealIn(): EnterTransition =
    expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) +
        fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec())

/** The same going away: it folds shut and fades out, a little quicker. */
@Composable
fun revealOut(): ExitTransition =
    shrinkVertically(MaterialTheme.motionScheme.fastSpatialSpec()) +
        fadeOut(MaterialTheme.motionScheme.fastEffectsSpec())
