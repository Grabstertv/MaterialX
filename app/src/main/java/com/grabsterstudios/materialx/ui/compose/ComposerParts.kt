package com.grabsterstudios.materialx.ui.compose

import com.grabsterstudios.materialx.designsystem.Space
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import com.grabsterstudios.materialx.network.Typeahead
import com.grabsterstudios.materialx.ui.post.Avatar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.webkit.MimeTypeMap
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.withFrameNanos
import androidx.core.content.FileProvider
import com.grabsterstudios.materialx.model.User
import java.io.File

/** A photo, video or GIF attached to a post being written. */
internal data class Attachment(val uri: Uri, val mime: String, val alt: String = "")

/** How many photos, videos and GIFs a post can have (X takes any mix of up to four). */
internal const val MAX_MEDIA = 4

/** Adds [a] if there's room (and it isn't there already). Returns false when it doesn't fit. */
internal fun SnapshotStateList<Attachment>.attach(a: Attachment): Boolean {
    if (any { it.uri == a.uri } || size >= MAX_MEDIA) return false
    add(a)
    return true
}

/**
 * Copies media shared from another app (pasted, dropped, from the keyboard) into the app's own
 * cache, so the post can still read it after the other app's permission lapses. Same folder the
 * camera writes to, served by the app's FileProvider.
 */
internal suspend fun importShared(context: android.content.Context, uri: Uri, mime: String): Uri? = withContext(Dispatchers.IO) {
    runCatching {
        val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime) ?: "bin"
        val dir = File(context.cacheDir, "camera").apply { mkdirs() }
        val file = File(dir, "shared-${System.currentTimeMillis()}-${uri.hashCode().toUInt()}.$ext")
        context.contentResolver.openInputStream(uri)!!.use { input -> file.outputStream().use { input.copyTo(it) } }
        FileProvider.getUriForFile(context, context.packageName + ".files", file)
    }.getOrNull()
}

/** True for the media types the composer takes. */
internal fun isPostMedia(mime: String?) = mime != null && (mime.startsWith("image/") || mime.startsWith("video/"))

private val THUMB = 132.dp
private val GAP = 8.dp

/**
 * The post's photos and video. Hold one and drag it sideways to reorder: it stays under the
 * finger, the others slide out of its way, the row scrolls when you reach an edge, and the post
 * is published in this order.
 *
 * The drag is tracked on the row (whose coordinates don't move), not on the thumbnail: a
 * thumbnail moves when it swaps places, and its own coordinates jumped with it, pulling it away
 * from the finger.
 */
@Composable
internal fun MediaRow(media: SnapshotStateList<Attachment>, onAlt: (Int) -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val haptics = LocalHapticFeedback.current
    val list = rememberLazyListState()
    val edge = with(LocalDensity.current) { 48.dp.toPx() }
    var held by remember { mutableStateOf<String?>(null) }
    // Finger position in the row, and where on the thumbnail it took hold.
    var finger by remember { mutableFloatStateOf(0f) }
    var grab by remember { mutableFloatStateOf(0f) }
    fun itemOf(key: String) = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }

    // Swap with a neighbour once the held thumbnail's centre passes theirs.
    fun reorder() {
        val key = held ?: return
        val me = itemOf(key) ?: return
        val centre = finger - grab + me.size / 2f
        val i = media.indexOfFirst { it.uri.toString() == key }
        if (i < 0) return
        val next = list.layoutInfo.visibleItemsInfo.firstOrNull { it.index == i + 1 }
        val prev = list.layoutInfo.visibleItemsInfo.firstOrNull { it.index == i - 1 }
        if (next != null && centre > next.offset + next.size / 2f) {
            media.add(i + 1, media.removeAt(i)); haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        } else if (prev != null && centre < prev.offset + prev.size / 2f) {
            media.add(i - 1, media.removeAt(i)); haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        }
    }
    // Near an edge while holding: keep scrolling that way, swapping as items pass under it.
    LaunchedEffect(held) {
        if (held == null) return@LaunchedEffect
        while (true) {
            withFrameNanos { }
            val width = list.layoutInfo.viewportSize.width
            val speed = when {
                finger < edge -> -(edge - finger) / 3f
                finger > width - edge -> (finger - (width - edge)) / 3f
                else -> 0f
            }
            if (speed != 0f) { list.scrollBy(speed); reorder() }
        }
    }
    LazyRow(
        modifier.pointerInput(Unit) {
            detectDragGesturesAfterLongPress(
                onDragStart = { at ->
                    val hit = list.layoutInfo.visibleItemsInfo.firstOrNull { at.x >= it.offset && at.x < it.offset + it.size }
                        ?: return@detectDragGesturesAfterLongPress
                    held = hit.key as String
                    finger = at.x
                    grab = at.x - hit.offset
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                },
                onDragEnd = { if (held != null) haptics.performHapticFeedback(HapticFeedbackType.GestureEnd); held = null },
                onDragCancel = { held = null },
            ) { change, amount ->
                if (held == null) return@detectDragGesturesAfterLongPress
                change.consume()
                finger += amount.x
                reorder()
            }
        },
        state = list,
        horizontalArrangement = Arrangement.spacedBy(GAP),
        userScrollEnabled = held == null,
    ) {
        itemsIndexed(media, key = { _, a -> a.uri.toString() }) { _, a ->
            val key = a.uri.toString()
            val isHeld = held == key
            val lift by animateFloatAsState(if (isHeld) 1f else 0f, motion.fastSpatialSpec(), label = "lift")
            Box(
                Modifier
                    // The held one is drawn exactly under the finger; the rest glide to their places.
                    .then(if (isHeld) Modifier.zIndex(1f) else Modifier.animateItem(placementSpec = motion.defaultSpatialSpec()))
                    .graphicsLayer {
                        if (isHeld) itemOf(key)?.let { translationX = finger - grab - it.offset }
                        val s = 1f + 0.06f * lift
                        scaleX = s; scaleY = s
                        shadowElevation = 12.dp.toPx() * lift
                        shape = RoundedCornerShape(20.dp)
                        clip = true
                    }
                    .size(THUMB)
                    .background(scheme.surfaceContainerHighest),
            ) {
                AsyncImage(a.uri, a.alt.ifBlank { null }, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                if (a.mime.startsWith("video")) {
                    Icon(
                        Icons.Filled.PlayArrow, "Video", tint = scheme.onPrimaryContainer,
                        modifier = Modifier.align(Alignment.Center).size(44.dp).background(scheme.primaryContainer, CircleShape).padding(8.dp),
                    )
                }
                FilledTonalIconButton(
                    onClick = { media.removeAll { it.uri == a.uri } },
                    modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(36.dp),
                ) { Icon(Icons.Filled.Close, "Remove", Modifier.size(18.dp)) }
                if (!a.mime.startsWith("video")) {
                    Surface(
                        onClick = { media.indexOfFirst { it.uri == a.uri }.takeIf { it >= 0 }?.let(onAlt) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (a.alt.isBlank()) scheme.surfaceContainerHighest else scheme.primaryContainer,
                        modifier = Modifier.align(Alignment.BottomStart).padding(Space.xs),
                    ) { Text("ALT", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = Space.s, vertical = Space.xs)) }
                }
            }
        }
    }
}

/**
 * Suggestions for the @mention or #hashtag being typed, in a strip above the tools: people with
 * their avatar, name and handle, or hashtags. Tapping one completes the word.
 */
@Composable
internal fun SuggestionStrip(token: Token?, results: Typeahead?, onPick: (String) -> Unit, modifier: Modifier = Modifier) {
    val motion = MaterialTheme.motionScheme
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val users = if (token?.sigil == '@') results?.users.orEmpty().take(8) else emptyList()
    val tags = if (token?.sigil == '#') results?.hashtags.orEmpty().take(10) else emptyList()
    // Kept while the strip slides away, so it doesn't empty first.
    val last = remember { arrayOfNulls<Pair<List<User>, List<String>>>(1) }
    val visible = users.isNotEmpty() || tags.isNotEmpty()
    if (visible) last[0] = users to tags
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(motion.defaultSpatialSpec()) + fadeIn(motion.defaultEffectsSpec()),
        exit = shrinkVertically(motion.fastSpatialSpec()) + fadeOut(motion.fastEffectsSpec()),
        modifier = modifier,
    ) {
        val (shownUsers, shownTags) = last[0] ?: (emptyList<User>() to emptyList())
        LazyRow(
            Modifier.fillMaxWidth().padding(vertical = Space.s),
            contentPadding = PaddingValues(horizontal = Space.l),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(shownUsers, key = { "u" + it.id }) { u ->
                Surface(
                    onClick = { haptics.performHapticFeedback(HapticFeedbackType.Confirm); onPick("@" + u.handle) },
                    shape = CircleShape, color = scheme.secondaryContainer, contentColor = scheme.onSecondaryContainer,
                    modifier = Modifier.heightIn(min = 52.dp).animateItem(),
                ) {
                    Row(Modifier.padding(start = Space.s, end = Space.m, top = Space.s, bottom = Space.s), verticalAlignment = Alignment.CenterVertically) {
                        Avatar(u, 40.dp, clickable = false)
                        Spacer(Modifier.width(Space.s))
                        Column(Modifier.widthIn(max = 180.dp)) {
                            Text(u.name, style = MaterialTheme.typography.titleSmallEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("@" + u.handle, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            items(shownTags, key = { "t$it" }) { tag ->
                Surface(
                    onClick = { haptics.performHapticFeedback(HapticFeedbackType.Confirm); onPick(tag) },
                    shape = CircleShape, color = scheme.secondaryContainer, contentColor = scheme.onSecondaryContainer,
                    modifier = Modifier.heightIn(min = 48.dp).animateItem(),
                ) {
                    Box(Modifier.padding(horizontal = Space.m, vertical = Space.s), contentAlignment = Alignment.Center) {
                        Text(tag, style = MaterialTheme.typography.titleSmallEmphasized)
                    }
                }
            }
        }
    }
}

/** A file extension for [mime] ("jpg", "mp4"…), for copies of picked media. */
internal fun mediaExtension(mime: String): String =
    MimeTypeMap.getSingleton().getExtensionFromMimeType(mime) ?: "bin"
