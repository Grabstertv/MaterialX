package com.grabsterstudios.materialx.ui.common

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
) {
    val uri = LocalUriHandler.current
    val linkColor = MaterialTheme.colorScheme.primary
    val container = com.grabsterstudios.materialx.LocalAppContainer.current
    val annotated = remember(text, linkColor) { annotate(text, linkColor, links) { url ->
        // x.com links to posts, profiles and communities stay in the app.
        val route = com.grabsterstudios.materialx.ui.web.nativeRouteFor(url)
        if (route != null && links is com.grabsterstudios.materialx.ui.nav.Navigator) links.open(route) else uri.openUri(container.cleanLink(url))
    } }
    Text(annotated, modifier, style = style, color = color, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
}

private fun annotate(text: String, color: Color, links: LinkHandler, openUrl: (String) -> Unit): AnnotatedString =
    buildAnnotatedString {
        val styles = TextLinkStyles(SpanStyle(color = color))
        var last = 0
        for (m in TOKEN.findAll(text)) {
            append(text, last, m.range.first)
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
            last = m.range.last + 1
        }
        append(text, last, text.length)
    }

fun displayUrl(url: String): String {
    val s = url.removePrefix("https://").removePrefix("http://").removePrefix("www.")
    return if (s.length > 30) s.take(29) + "…" else s
}
