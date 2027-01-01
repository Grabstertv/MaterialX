package com.grabsterstudios.materialx.ui.compose

import androidx.compose.ui.geometry.Rect

/**
 * Where the composer sits on a screen of [width] x [height] (D95), all in dp. Null: full screen, on
 * the cover screen and in windows too low to float in. Its top never moves, so it doesn't jump
 * when the keyboard ([keyboard] high) comes up: only its lower edge goes up with it.
 */
internal fun composerWindow(width: Float, height: Float, statusBar: Float, navBar: Float, keyboard: Float): Rect? {
    if (width < MIN_WIDTH || height < MIN_HEIGHT) return null
    val w = minOf(MAX_WIDTH, width - 2 * MARGIN)
    val left = (width - w) / 2
    val top = statusBar + MARGIN
    val bottom = minOf(top + height * MAX_SHARE, height - maxOf(navBar, keyboard) - MARGIN)
    // A very tall keyboard: rather up to the status bar than too low to write in.
    return Rect(left, minOf(top, maxOf(statusBar, bottom - LEAST_HEIGHT)), left + w, bottom)
}

private const val MIN_WIDTH = 600f
private const val MIN_HEIGHT = 480f
private const val MAX_WIDTH = 640f
private const val MAX_SHARE = 0.85f
private const val MARGIN = 16f
private const val LEAST_HEIGHT = 240f
