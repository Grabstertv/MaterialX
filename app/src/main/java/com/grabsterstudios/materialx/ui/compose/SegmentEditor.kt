package com.grabsterstudios.materialx.ui.compose

import com.grabsterstudios.materialx.designsystem.Space
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.content.contentReceiver
import androidx.compose.foundation.content.consume
import androidx.compose.foundation.content.hasMediaType
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import com.grabsterstudios.materialx.ui.post.url
import kotlinx.coroutines.delay
import androidx.compose.foundation.layout.ime
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.ui.unit.IntSize
import com.grabsterstudios.materialx.data.drafts.DraftPoll
import com.grabsterstudios.materialx.designsystem.Motion
import com.grabsterstudios.materialx.model.User
import java.text.NumberFormat

/** One post of the thread: avatar and a connector to the next post, the text, and its media. */
@Composable
internal fun SegmentEditor(
    seg: Segment, index: Int, count: Int, viewer: User?, limit: Int,
    placeholder: String, onFocused: () -> Unit, onRemove: () -> Unit, onAlt: (Int) -> Unit,
    onMedia: (List<Pair<Uri, String>>) -> Unit, modifier: Modifier = Modifier,
    kept: Int = 0, onRemoveKept: () -> Unit = {}, keptUrls: List<String> = emptyList(),
    /** The accounts it can go out from; null = no choice here. */
    accounts: com.grabsterstudios.materialx.data.AccountsState? = null, onAccount: (String) -> Unit = {},
    /** The account may use bold and italic; without Premium X posts plain text, so that's what shows. */
    formatted: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    val line = scheme.outlineVariant
    // The post being written stays in view: when it gets the cursor, and again once the keyboard
    // has come up (which shrinks the list under it).
    val bring = remember { BringIntoViewRequester() }
    var focused by remember { mutableStateOf(false) }
    @OptIn(ExperimentalLayoutApi::class)
    val ime = WindowInsets.isImeVisible
    // With the room below it too, so the last post's "New thread" button stays above the keyboard.
    var rowSize by remember { mutableStateOf(IntSize.Zero) }
    val below = with(LocalDensity.current) { (if (index == count - 1) 88.dp else 12.dp).toPx() }
    LaunchedEffect(focused, ime) {
        if (focused) {
            delay(80)
            bring.bringIntoView(Rect(0f, 0f, rowSize.width.toFloat(), rowSize.height + below))
        }
    }
    Row(
        modifier.fillMaxWidth().bringIntoViewRequester(bring).onSizeChanged { rowSize = it }
            // The thread line runs from this avatar down to the next post's.
            .drawBehind {
                if (index < count - 1) {
                    val x = (Space.l + AVATAR / 2).toPx()
                    drawLine(line, Offset(x, (Space.m + AVATAR + Space.xs).toPx()), Offset(x, size.height + (Space.m - Space.xs).toPx()), 2.dp.toPx(), StrokeCap.Round)
                }
            }
            .padding(start = Space.l, end = if (index > 0) Space.flush else Space.l, top = Space.m),
    ) {
        PostAsAvatar(viewer, accounts, badge = index == 0, onPick = onAccount)
        Spacer(Modifier.width(Space.s))
        Column(Modifier.weight(1f)) {
            Box(Modifier.fillMaxWidth().heightIn(min = 72.dp)) {
                if (seg.text.isEmpty()) {
                    Text(placeholder, style = MaterialTheme.typography.headlineSmall, color = scheme.onSurfaceVariant)
                }
                BasicTextField(
                    state = seg.state,
                    inputTransformation = seg.input,
                    // Bold / italic and the highlighted mentions, hashtags and links, drawn over the text.
                    outputTransformation = remember(seg, scheme.primary, formatted) { Formatting.output({ if (formatted) seg.styles else emptyList() }, scheme.primary) },
                    textStyle = MaterialTheme.typography.headlineSmall.merge(TextStyle(color = scheme.onSurface)),
                    cursorBrush = SolidColor(scheme.primary),
                    modifier = Modifier.fillMaxWidth().focusRequester(seg.focus).onFocusChanged { focused = it.isFocused; if (it.isFocused) onFocused() }
                        // Photos, videos and GIFs from the keyboard or a paste land on this post.
                        .contentReceiver { content ->
                            if (!content.hasMediaType(androidx.compose.foundation.content.MediaType.Image) &&
                                !content.hasMediaType(androidx.compose.foundation.content.MediaType("video/*"))
                            ) return@contentReceiver content
                            val got = ArrayList<Pair<Uri, String>>()
                            val rest = content.consume { item ->
                                val uri = item.uri ?: return@consume false
                                val mime = content.clipEntry.clipData.description.let { d -> (0 until d.mimeTypeCount).map(d::getMimeType).firstOrNull(::isPostMedia) }
                                    ?: return@consume false
                                got += uri to mime; true
                            }
                            if (got.isNotEmpty()) onMedia(got)
                            rest
                        },
                )
            }
            if (seg.media.isNotEmpty()) {
                // Something attached: scroll it into view (a reply's post sits low, under the tools).
                val bring = remember { BringIntoViewRequester() }
                LaunchedEffect(seg.media.size) { delay(120); bring.bringIntoView() }
                MediaRow(
                    seg.media, onAlt = onAlt,
                    modifier = Modifier.padding(top = 8.dp).bringIntoViewRequester(bring),
                )
            }
            // Media already on X with a scheduled post: kept as they are, or removed together.
            if (kept > 0) KeptMedia(kept, keptUrls, onRemoveKept, Modifier.padding(top = 8.dp))
            // The poll grows in under the text and folds away when removed, like a thread's posts;
            // the last one is kept so it still draws while it folds away.
            val lastPoll = remember { arrayOfNulls<DraftPoll>(1) }
            seg.poll?.let { lastPoll[0] = it }
            AnimatedVisibility(
                visible = seg.poll != null,
                enter = expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec(), expandFrom = Alignment.Top) +
                    fadeIn(Motion.fadeInSpec(delay = 60)),
                exit = shrinkVertically(MaterialTheme.motionScheme.fastSpatialSpec(), shrinkTowards = Alignment.Top) +
                    fadeOut(Motion.fadeOutSpec()),
            ) {
                val poll = seg.poll ?: lastPoll[0] ?: return@AnimatedVisibility
                val bring = remember { BringIntoViewRequester() }
                LaunchedEffect(Unit) { delay(220); bring.bringIntoView() }
                PollEditor(
                    poll, onChange = { seg.poll = it }, onRemove = { seg.poll = null },
                    modifier = Modifier.padding(top = 8.dp).bringIntoViewRequester(bring),
                )
            }
            if (count > 1 && weightedLength(seg.text) > limit) {
                Text("Too long by ${weightedLength(seg.text) - limit}", color = scheme.error, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 4.dp))
            }
        }
        if (index > 0) {
            IconButton(onClick = onRemove, shapes = IconButtonDefaults.shapes()) { Icon(Icons.Filled.Close, "Remove this post") }
        }
    }
}

/**
 * Remaining characters as a ring that fills up, turns amber near the end and red when over.
 * With [showText] (a setting, on by default) the count left sits beside it.
 */
@Composable
internal fun CharacterRing(used: Int, limit: Int, showText: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val fraction by animateFloatAsState((used.toFloat() / limit).coerceIn(0f, 1f), MaterialTheme.motionScheme.fastSpatialSpec(), label = "ring")
    val left = limit - used
    val color = when { left < 0 -> scheme.error; left <= 20 -> scheme.tertiary; else -> scheme.primary }
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (showText) {
            Text(
                NumberFormat.getIntegerInstance().format(left),
                color = if (left <= 20) color else scheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(end = 8.dp).semantics { contentDescription = "$left characters left" },
            )
        }
        Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(progress = { fraction }, color = color, trackColor = scheme.surfaceContainerHighest, strokeWidth = 3.dp, modifier = Modifier.size(28.dp))
        }
    }
}

/**
 * X's counting: links count as 23, and characters outside the Latin/basic punctuation ranges
 * (CJK, most emoji) count double.
 */
fun weightedLength(text: String): Int {
    val url = Regex("""https?://\S+""")
    var total = url.findAll(text).count() * 23
    val rest = url.replace(text, "")
    var i = 0
    while (i < rest.length) {
        val cp = rest.codePointAt(i)
        total += if (cp in 0..4351 || cp in 8192..8205 || cp in 8208..8223 || cp in 8242..8247) 1 else 2
        i += Character.charCount(cp)
    }
    return total
}

private val AVATAR = 40.dp
/** Where what you write starts: beside your picture, as a name does in the feed. */
internal val WRITING_START = Space.l + AVATAR + Space.s
