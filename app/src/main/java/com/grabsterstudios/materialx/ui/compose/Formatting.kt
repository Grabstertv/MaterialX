package com.grabsterstudios.materialx.ui.compose

import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.grabsterstudios.materialx.model.TextStyleSpan
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.ui.graphics.Color

/** Which formatting a span carries; spans in the composer hold exactly one. */
enum class Format { Bold, Italic }

private fun TextStyleSpan.has(f: Format) = if (f == Format.Bold) bold else italic
private fun span(a: Int, b: Int, f: Format) = TextStyleSpan(a, b, bold = f == Format.Bold, italic = f == Format.Italic)

/**
 * Premium formatting while writing: ranges of bold / italic over the text, kept in place as the
 * text is edited, toggled over a selection, or applied to what's typed next.
 */
object Formatting {

    /** Moves [spans] across an edit from [old] to [new] (one contiguous change, as typing makes). */
    fun shift(spans: List<TextStyleSpan>, old: String, new: String): List<TextStyleSpan> {
        if (old == new) return spans
        var p = 0
        val max = minOf(old.length, new.length)
        while (p < max && old[p] == new[p]) p++
        var s = 0
        while (s < max - p && old[old.length - 1 - s] == new[new.length - 1 - s]) s++
        val removedEnd = old.length - s
        val delta = new.length - old.length
        // Text typed right at a span edge stays outside it (typing formats cover new text).
        fun map(x: Int, isEnd: Boolean) = when {
            x < p || (isEnd && x == p) -> x
            x >= removedEnd -> x + delta
            else -> p
        }
        return normalize(spans.map { it.copy(start = map(it.start, false), end = map(it.end, true)) })
    }

    /** Text typed at [start, end) with [formats] on. */
    fun applyTyping(spans: List<TextStyleSpan>, start: Int, end: Int, formats: Set<Format>): List<TextStyleSpan> =
        if (end <= start || formats.isEmpty()) spans else normalize(spans + formats.map { span(start, end, it) })

    /** True when every character of [start, end) has [f]. */
    fun covers(spans: List<TextStyleSpan>, start: Int, end: Int, f: Format): Boolean {
        if (end <= start) return false
        var at = start
        for (sp in spans.filter { it.has(f) }.sortedBy { it.start }) {
            if (sp.start > at) return false
            if (sp.end > at) at = sp.end
            if (at >= end) return true
        }
        return at >= end
    }

    /** Turns [f] on over [start, end), or off if it's already on throughout. */
    fun toggle(spans: List<TextStyleSpan>, start: Int, end: Int, f: Format): List<TextStyleSpan> {
        if (end <= start) return spans
        return if (covers(spans, start, end, f)) normalize(remove(spans, start, end, f))
        else normalize(spans + span(start, end, f))
    }

    private fun remove(spans: List<TextStyleSpan>, start: Int, end: Int, f: Format): List<TextStyleSpan> =
        spans.flatMap { sp ->
            if (!sp.has(f) || sp.end <= start || sp.start >= end) listOf(sp)
            else listOfNotNull(
                sp.copy(end = start).takeIf { it.start < it.end },
                sp.copy(start = end).takeIf { it.start < it.end },
            )
        }

    /** Drops empty spans and merges touching or overlapping ones of the same kind. */
    fun normalize(spans: List<TextStyleSpan>): List<TextStyleSpan> = Format.entries.flatMap { f ->
        val merged = ArrayList<TextStyleSpan>()
        spans.filter { it.has(f) && it.end > it.start }.sortedBy { it.start }.forEach { sp ->
            val last = merged.lastOrNull()
            if (last != null && sp.start <= last.end) merged[merged.lastIndex] = last.copy(end = maxOf(last.end, sp.end))
            else merged += span(sp.start, sp.end, f)
        }
        merged
    }

    /** The spans for a post body that was trimmed from [text] (leading spaces removed, etc.). */
    fun forBody(spans: List<TextStyleSpan>, text: String): List<TextStyleSpan> {
        val lead = text.length - text.trimStart().length
        val len = text.trim().length
        return normalize(spans.map { it.copy(start = (it.start - lead).coerceIn(0, len), end = (it.end - lead).coerceIn(0, len)) })
    }

    /**
     * Draws the spans over the text in the composer's field without changing it, and colours
     * mentions, hashtags and links in [entityColor] as x.com's composer does. [spans] is read
     * when drawing, so formatting changes show at once.
     */
    fun output(spans: () -> List<TextStyleSpan>, entityColor: Color) =
        OutputTransformation {
            val text = asCharSequence().toString()
            ComposerText.entities(text).forEach { addStyle(SpanStyle(color = entityColor), it.start, it.end) }
            spans().filter { it.end <= text.length && it.start < it.end }.forEach {
                addStyle(
                    SpanStyle(
                        fontWeight = if (it.bold) FontWeight.Bold else null,
                        fontStyle = if (it.italic) FontStyle.Italic else null,
                    ),
                    it.start, it.end,
                )
            }
        }
}
