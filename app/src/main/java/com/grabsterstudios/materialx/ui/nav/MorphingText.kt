package com.grabsterstudios.materialx.ui.nav

import androidx.compose.animation.EnterExitState
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.core.animateFloat
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.util.lerp
import androidx.navigation3.ui.LocalNavAnimatedContentScope

/** Which copy of a post: the card's (in a list), a reply row's (on a post page) or the open post's. */
enum class TextSide { Card, Row, Page }

/**
 * The text morph between a post's card and its page (D68). The card's text is 16sp, the page's
 * 22sp, so their lines break in different places: no single picture of the text can turn into
 * the other. So each word moves on its own: from where it sits in the other copy, at that copy's
 * size, to where it sits in this one, on the same spring as the post, and the text grows while
 * words that change lines glide across to their new line. Nothing fades except words the card
 * never showed (past "Show more"), which grow in.
 *
 * Works with the shared element "post-text:<id>": the arriving copy is the one drawn, at bounds
 * moving from the other copy's text to its own; it keeps its own layout ([skipToLookaheadSize])
 * and draws each word at the right place inside those bounds. At rest it's plain text.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.morphingText(id: String, side: TextSide, layout: () -> TextLayoutResult?): Modifier {
    if (!morphs(id)) return this
    val shared = LocalSharedTransition.current ?: return this
    val scope = LocalNavAnimatedContentScope.current
    val transition = scope.transition
    val bounds = morphSpec<Rect>()
    // 0 = drawn like the other copy, 1 = like this one: in step with the bounds.
    val progress = rememberMorphProgress()
    val cache = remember { MorphCache() }
    val state = shared.rememberSharedContentState("post-text:$id")
    return with(shared) {
        this@morphingText
            .sharedElement(state, scope, boundsTransform = { _, _ -> bounds }, zIndexInOverlay = 1f, clipInOverlayDuringTransition = PartClip(id))
            .skipToLookaheadSize()
            .drawWithContent {
                val own = layout()
                // No other copy on screen (the page was scrolled past its post): plain text, never a
                // morph from a layout that isn't there (D69).
                val from = if (state.isMatchFound) TextMorphs.other(id, side) else null
                val p = progress.value
                if (!transition.isRunning || own == null || from == null || p >= 1f ||
                    from.layoutInput.text.text != own.layoutInput.text.text
                ) {
                    drawContent()
                    return@drawWithContent
                }
                drawMorph(cache.words(own, from), own, p)
            }
    }
}

/** Remembers each side's last text layout, so the copy arriving can find the one leaving. */
object TextMorphs {
    private val layouts = HashMap<String, Pair<TextLayoutResult, Long>>()
    private var clock = 0L
    fun put(id: String, side: TextSide, layout: TextLayoutResult) {
        // Only the latest few posts matter (a morph is always the post just opened or closed).
        if (layouts.size > 64) layouts.clear()
        layouts["$id|$side"] = layout to ++clock
    }
    /**
     * The copy [side] morphs with: the page's for a card or a row; for the page, the card or the reply
     * row, whichever was laid out last (it's the one on the page underneath).
     */
    fun other(id: String, side: TextSide): TextLayoutResult? =
        if (side != TextSide.Page) layouts["$id|${TextSide.Page}"]?.first
        else listOfNotNull(layouts["$id|${TextSide.Card}"], layouts["$id|${TextSide.Row}"]).maxByOrNull { it.second }?.first
}

/** One word: its box in this copy, where it starts in the other copy, and at what size. */
private class MorphWord(val own: Rect, val fromTopLeft: Offset?, val fromScale: Float, val movesLine: Boolean, val anchor: Int)

/** The words of a pair of layouts, worked out once per transition. */
private class MorphCache {
    private var key: Pair<TextLayoutResult, TextLayoutResult>? = null
    private var words: List<MorphWord> = emptyList()

    fun words(own: TextLayoutResult, from: TextLayoutResult): List<MorphWord> {
        val k = own to from
        if (key != k) { key = k; words = split(own, from) }
        return words
    }

    private fun split(own: TextLayoutResult, from: TextLayoutResult): List<MorphWord> {
        val text = own.layoutInput.text.text
        val ownSize = own.layoutInput.style.fontSize.value
        val fromSize = from.layoutInput.style.fontSize.value
        val scale = if (ownSize > 0f && fromSize > 0f) fromSize / ownSize else 1f
        // The other copy may stop early (the card's "Show more"): words past it have no start.
        val fromEnd = if (from.lineCount == 0) 0 else from.getLineEnd(from.lineCount - 1, visibleEnd = true)
        val out = ArrayList<MorphWord>()
        for (line in 0 until own.lineCount) {
            val start = own.getLineStart(line)
            val end = own.getLineEnd(line, visibleEnd = true)
            val top = own.getLineTop(line)
            val bottom = own.getLineBottom(line)
            // The other copy's line of this line's first word: words that sat on another line there
            // are the ones that change lines (compared by line, not height: the copies' sizes differ).
            var lineRef = -1
            var anchor = -1
            var i = start
            while (i < end) {
                while (i < end && text[i].isWhitespace()) i++
                if (i >= end) break
                var j = i
                while (j < end && !text[j].isWhitespace()) j++
                val x0 = own.getHorizontalPosition(i, true)
                val x1 = own.getHorizontalPosition(j, true)
                val box = Rect(minOf(x0, x1), top, maxOf(x0, x1), bottom)
                val origin = if (i < fromEnd) {
                    val fl = from.getLineForOffset(i)
                    // Where this word's left edge sits in the other copy (right edge when right-to-left).
                    val fx = from.getHorizontalPosition(i, true)
                    val fx1 = from.getHorizontalPosition(minOf(j, from.getLineEnd(fl, true)), true)
                    Offset(minOf(fx, fx1), from.getLineTop(fl))
                } else null
                // Scaled to the word's real width in the other copy: the two copies' letter spacing
                // differs, so the font-size ratio alone made words too wide and swallowed the spaces.
                val wordScale = if (i < fromEnd && j <= from.getLineEnd(from.getLineForOffset(i), true)) {
                    val fw = kotlin.math.abs(from.getHorizontalPosition(j, true) - from.getHorizontalPosition(i, true))
                    if (box.width > 0f && fw > 0f) fw / box.width else scale
                } else scale
                val fromLine = if (i < fromEnd) from.getLineForOffset(i) else -1
                if (lineRef < 0 && fromLine >= 0) { lineRef = fromLine; anchor = out.size }
                out += MorphWord(box, origin, wordScale, movesLine = fromLine >= 0 && fromLine != lineRef, anchor = anchor)
                i = j
            }
        }
        return out
    }
}

/** Draws every word from this copy's layout, moved and scaled between the two copies by [p]. */
private fun DrawScope.drawMorph(words: List<MorphWord>, own: TextLayoutResult, p: Float) {
    // A hair of room so glyphs that lean past their box (italics, accents) aren't clipped.
    val slack = 2f
    for (w in words) {
        val start = w.fromTopLeft
        if (start == null) {
            // Never shown in the other copy: grows in where it lands.
            val s = lerp(0.85f, 1f, p)
            withTransform({
                scale(s, s, pivot = w.own.center)
                clipRect(w.own.left - slack, w.own.top - slack, w.own.right + slack, w.own.bottom + slack)
            }) { drawText(own, alpha = p.coerceIn(0f, 1f)) }
            continue
        }
        val s = lerp(w.fromScale, 1f, p)
        // A word that changes lines would sweep across the words of both lines (it read as a jumble),
        // so it fades out where it was and in where it lands, growing or shrinking with the rest.
        // Words that stay on their line slide along it.
        if (w.movesLine) {
            val out = 1f - ((p - 0.1f) / 0.4f).coerceIn(0f, 1f)
            val inn = ((p - 0.4f) / 0.45f).coerceIn(0f, 1f)
            if (out > 0f) drawWord(own, w, start.x, start.y, s, out, slack)
            // It arrives beside its new neighbours as they are now (the line's first word), not
            // where they'll end up, so it never touches them on the way.
            val a = words.getOrNull(w.anchor)?.takeIf { it.fromTopLeft != null }
            if (inn > 0f) {
                if (a == null) drawWord(own, w, w.own.left, w.own.top, s, inn, slack)
                else {
                    val ax = lerp(a.fromTopLeft!!.x, a.own.left, p)
                    val ay = lerp(a.fromTopLeft.y, a.own.top, p)
                    val sa = lerp(a.fromScale, 1f, p)
                    drawWord(own, w, ax + (w.own.left - a.own.left) * sa, ay + (w.own.top - a.own.top) * sa, s, inn, slack)
                }
            }
            continue
        }
        drawWord(own, w, lerp(start.x, w.own.left, p), lerp(start.y, w.own.top, p), s, 1f, slack)
    }
}

/** One word of [own], drawn with its top-left at ([left], [top]) at [s] times its size. */
private fun DrawScope.drawWord(own: TextLayoutResult, w: MorphWord, left: Float, top: Float, s: Float, alpha: Float, slack: Float) {
    withTransform({
        translate(left, top)
        scale(s, s, pivot = Offset.Zero)
        translate(-w.own.left, -w.own.top)
        clipRect(w.own.left - slack, w.own.top - slack, w.own.right + slack, w.own.bottom + slack)
    }) { drawText(own, alpha = alpha) }
}
