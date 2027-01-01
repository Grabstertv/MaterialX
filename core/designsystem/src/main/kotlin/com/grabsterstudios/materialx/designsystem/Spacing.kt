package com.grabsterstudios.materialx.designsystem

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The app's spacing (D100). One scale, nothing in between: SpacingScaleTest reads the sources and
 * fails on any other value.
 *
 * - 2: cards of one group. 4 or 8: an icon and its text, parts of a post, separate cards.
 * - 16: inside every card, a picture and the text beside it.
 * - 24: between sections, inside sheets and dialogs. 32: the end of a page.
 *
 * Every page has two edges: cards start at [page], and all text, in a card or not, at [text].
 */
object Space {
    val xxs = 2.dp
    val xs = 4.dp
    val s = 8.dp
    val m = 16.dp
    val l = 24.dp
    val xl = 32.dp
    val xxl = 48.dp
    val xxxl = 64.dp

    /** Where cards start, from the edge of their column. */
    val page = s
    /** Where text outside a card starts: in line with the text inside one. */
    val text = page + m
    /** Between two columns, so their cards are [l] apart. It holds the drag handle. */
    val gutter = l - page - page
    /** Nothing you read or tap gets wider than this. */
    val maxWidth = 720.dp

    /** Beside a text or icon button: its own 12dp bring what you see to the [text] edge. */
    val flush = page + xs

    /** For top bars, whose own 4dp doesn't reach [text]: their icons and titles line up with it. */
    val bar = PaddingValues(horizontal = flush)
}

/**
 * Extra room at the sides of the window, on top of [Space.page]. By the window and not the column,
 * so nothing jumps while the divider is dragged. None where columns are as narrow as a phone.
 */
fun outerMargin(windowWidth: Dp): Dp = when {
    windowWidth < 600.dp -> 0.dp
    windowWidth < 840.dp -> Space.s
    windowWidth < 1200.dp -> 0.dp
    else -> Space.s
}
