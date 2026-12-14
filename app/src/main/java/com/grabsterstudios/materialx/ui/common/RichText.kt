package com.grabsterstudios.materialx.ui.common

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.unit.dp
import com.grabsterstudios.materialx.ui.slop.color
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.model.TextLink
import com.grabsterstudios.materialx.slop.BaitRules
import com.grabsterstudios.materialx.slop.BaitSpan
import com.grabsterstudios.materialx.ui.nav.Navigator
import com.grabsterstudios.materialx.ui.slop.LocalSlopSheet
import com.grabsterstudios.materialx.ui.slop.SlopTarget
import com.grabsterstudios.materialx.ui.web.nativeRouteFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val TOKEN = Regex("""(https?://[^\s]+)|(?<![\w@])@(\w{1,15})|(?<![\w#&])#(\w*\p{L}\w*)""")

/** What a tap on a link inside a post should do. */
interface LinkHandler {
    fun onMention(handle: String)
    fun onHashtag(tag: String)
}

/**
 * Post text with X-style links: mentions, hashtags and URLs are tinted and tappable. URLs show
 * without the scheme and are shortened like x.com (`example.com/very/long/pa…`).
 */
@Composable
fun RichText(
    text: String,
    links: LinkHandler,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyLarge,
    color: Color = MaterialTheme.colorScheme.onSurface,
    maxLines: Int = Int.MAX_VALUE,
    styles: List<com.grabsterstudios.materialx.model.TextStyleSpan> = emptyList(),
    /** Underline bait phrases (Zero Slop's "highlight bait phrases" option) in this text. */
    bait: Boolean = false,
    /** Told whether [maxLines] cut the text off, after each layout. */
    onOverflow: ((Boolean) -> Unit)? = null,
    /** Links over words that don't look like URLs (a note's shortened sources). */
    extraLinks: List<TextLink> = emptyList(),
    /** Told the text's layout after each one (the card ⇄ post text morph, D68). */
    onLayout: ((TextLayoutResult) -> Unit)? = null,
) {
    val uri = LocalUriHandler.current
    val linkColor = MaterialTheme.colorScheme.primary
    val container = LocalAppContainer.current
    val highlight = bait && container.zeroSlopSettings.collectAsStateWithLifecycle().value.let { it.enabled && it.highlightBait }
    val sheet = LocalSlopSheet.current
    val baitSpans = remember(text, highlight) { if (highlight) BaitRules.match(text) else emptyList() }
    val scope = rememberCoroutineScope()
    val annotated = remember(text, linkColor, styles, baitSpans, extraLinks) {
        annotate(text, linkColor, links, styles, baitSpans, extraLinks, onBait = { sheet.target = SlopTarget.OfBait(it) }) { url ->
            // x.com links to posts, profiles and communities stay in the app. A bare t.co link (a
            // note's sources) is looked up first, so an x.com one behind it opens here too.
            fun go(u: String) {
                val route = nativeRouteFor(u)
                if (route != null && links is Navigator) links.open(route) else uri.openUri(container.cleanLink(u))
            }
            if (TCO.matches(url)) scope.launch { go(resolveShortLink(container.http, url) ?: url) } else go(url)
        }
    }
    if (baitSpans.isEmpty()) {
        Text(
            annotated, modifier, style = style, color = color, maxLines = maxLines, overflow = TextOverflow.Ellipsis,
            onTextLayout = { onOverflow?.invoke(it.hasVisualOverflow); onLayout?.invoke(it) },
        )
        return
    }
    // Strong bait gets a red wavy underline (and a faint tint), weaker hype an amber dotted one.
    val red = com.grabsterstudios.materialx.slop.Tone.Red.color()
    val amber = com.grabsterstudios.materialx.slop.Tone.Amber.color()
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val density = LocalDensity.current
    Text(
        annotated,
        modifier.drawBehind {
            val l = layout ?: return@drawBehind
            val gap = with(density) { 2.dp.toPx() }
            val stroke = with(density) { 1.5.dp.toPx() }
            annotated.getStringAnnotations(BAIT_TAG, 0, annotated.length).forEach { a ->
                val strong = a.item.startsWith("s")
                val tint = if (strong) red else amber
                val end = a.end.coerceAtMost(l.layoutInput.text.length)
                if (a.start >= end) return@forEach
                val first = l.getLineForOffset(a.start)
                val last = l.getLineForOffset(end - 1)
                for (line in first..last) {
                    if (line >= l.lineCount) break
                    val x0 = if (line == first) l.getHorizontalPosition(a.start, true) else l.getLineLeft(line)
                    val x1 = if (line == last) l.getHorizontalPosition(end, true) else l.getLineRight(line)
                    val left = minOf(x0, x1); val right = maxOf(x0, x1)
                    val y = l.getLineBaseline(line) + gap * 1.5f
                    if (strong) {
                        drawRect(tint.copy(alpha = 0.10f), Offset(left, l.getLineTop(line)), Size(right - left, l.getLineBottom(line) - l.getLineTop(line)))
                        val path = Path()
                        val w = gap * 2
                        path.moveTo(left, y)
                        var x = left; var up = true
                        while (x < right) {
                            val nx = minOf(x + w, right)
                            path.quadraticTo((x + nx) / 2, if (up) y - gap else y + gap, nx, y)
                            x = nx; up = !up
                        }
                        drawPath(path, tint, style = Stroke(stroke))
                    } else {
                        drawLine(
                            tint, Offset(left, y), Offset(right, y), stroke,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(stroke, stroke * 2)),
                            cap = StrokeCap.Round,
                        )
                    }
                }
            }
        },
        style = style, color = color, maxLines = maxLines, overflow = TextOverflow.Ellipsis,
        onTextLayout = { layout = it; onOverflow?.invoke(it.hasVisualOverflow); onLayout?.invoke(it) },
    )
}

private const val BAIT_TAG = "bait"

private fun annotate(
    text: String, color: Color, links: LinkHandler,
    formatting: List<com.grabsterstudios.materialx.model.TextStyleSpan> = emptyList(),
    bait: List<BaitSpan> = emptyList(),
    extra: List<TextLink> = emptyList(),
    onBait: (BaitSpan) -> Unit = {},
    openUrl: (String) -> Unit,
): AnnotatedString =
    buildAnnotatedString {
        val styles = TextLinkStyles(SpanStyle(color = color))
        // Source → output positions: links are shortened on screen, so formatting ranges (given
        // over the source text) are moved across each token.
        val tokens = ArrayList<IntArray>() // srcStart, srcEnd, outStart, outEnd
        var last = 0
        // Explicit links (kept as written) and the URLs, mentions and hashtags found in the text,
        // in order; a found token inside an explicit link is left to the link.
        val explicit = extra.filter { it.start >= 0 && it.end <= text.length && it.start < it.end }
        val found = TOKEN.findAll(text).filter { m -> explicit.none { it.start <= m.range.last && m.range.first < it.end } }
            .map { it.range.first to it as Any }.toList()
        val all = (explicit.map { it.start to it as Any } + found).sortedBy { it.first }
        for ((_, item) in all) {
            if (item is TextLink) {
                if (item.start < last) continue
                append(text, last, item.start)
                withLink(LinkAnnotation.Clickable("url", styles) { openUrl(item.url) }) { append(text, item.start, item.end) }
                last = item.end
                continue
            }
            val m = item as MatchResult
            if (m.range.first < last) continue
            append(text, last, m.range.first)
            val outStart = length
            val (url, handle, tag) = m.destructured
            when {
                url.isNotEmpty() -> {
                    val clean = url.trimEnd('.', ',', ')', '!', '?', '…')
                    withLink(LinkAnnotation.Clickable("url", styles) { openUrl(clean) }) { append(displayUrl(clean)) }
                    append(url.substring(clean.length))
                }
                handle.isNotEmpty() -> withLink(LinkAnnotation.Clickable("mention", styles) { links.onMention(handle) }) { append("@$handle") }
                else -> withLink(LinkAnnotation.Clickable("tag", styles) { links.onHashtag(tag) }) { append("#$tag") }
            }
            tokens += intArrayOf(m.range.first, m.range.last + 1, outStart, length)
            last = m.range.last + 1
        }
        append(text, last, text.length)
        fun out(i: Int): Int {
            var delta = 0
            for (t in tokens) {
                if (i <= t[0]) break
                if (i >= t[1]) { delta = t[3] - t[1]; continue }
                return t[3] // inside a shortened link: snap to its end
            }
            return (i + delta).coerceIn(0, length)
        }
        bait.forEach { b ->
            val a = out(b.start); val z = out(b.end)
            if (a >= z) return@forEach
            addStringAnnotation(BAIT_TAG, (if (b.strong) "s" else "w") + b.label, a, z)
            // Tappable for its reason, unless it overlaps a link (the link keeps the tap).
            if (tokens.none { t -> t[2] < z && a < t[3] }) {
                addLink(LinkAnnotation.Clickable("bait", TextLinkStyles(SpanStyle())) { onBait(b) }, a, z)
            }
        }
        formatting.forEach { f ->
            val a = out(f.start); val b = out(f.end)
            if (a < b) addStyle(
                SpanStyle(
                    fontWeight = if (f.bold) FontWeight.Bold else null,
                    fontStyle = if (f.italic) FontStyle.Italic else null,
                ), a, b,
            )
        }
    }

private val TCO = Regex("""^https?://t\.co/\w+$""")

/** Where a t.co link points (its redirect), without following it; null if that can't be read. */
private suspend fun resolveShortLink(http: okhttp3.OkHttpClient, url: String): String? =
    withContext(Dispatchers.IO) {
        runCatching {
            http.newBuilder().followRedirects(false).followSslRedirects(false).build()
                .newCall(okhttp3.Request.Builder().url(url).head().build()).execute()
                .use { r -> r.header("Location")?.takeIf { it.startsWith("http") } }
        }.getOrNull()
    }

fun displayUrl(url: String): String {
    val s = url.removePrefix("https://").removePrefix("http://").removePrefix("www.")
    return if (s.length > 30) s.take(29) + "…" else s
}
