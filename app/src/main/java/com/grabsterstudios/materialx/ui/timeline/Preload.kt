package com.grabsterstudios.materialx.ui.timeline

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import coil3.SingletonImageLoader
import coil3.request.Disposable
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.data.PhotoSizes
import com.grabsterstudios.materialx.model.Media
import com.grabsterstudios.materialx.model.MediaSizing
import com.grabsterstudios.materialx.model.PhotoQuality
import com.grabsterstudios.materialx.model.Post
import com.grabsterstudios.materialx.model.TimelineItem
import kotlinx.coroutines.flow.distinctUntilChanged

/** How many posts ahead their pictures load: fewer when data counts, none on Data saver. */
internal fun preloadCount(quality: PhotoQuality, metered: Boolean): Int = when {
    quality == PhotoQuality.Saver -> 0
    metered -> 2
    else -> 4
}

/**
 * The next [count] entries' pictures after [from] (before it when scrolling up), nearest first.
 * Collapsed and sensitive posts load nothing until they're opened.
 */
internal fun picturesAhead(items: List<TimelineItem>, from: Int, down: Boolean, count: Int, collapsed: Set<String>): List<Media> {
    if (from < 0) return emptyList()
    val ahead = if (down) items.drop(from + 1).take(count) else items.take(from).takeLast(count).reversed()
    fun Post.shown() = (repostOf ?: this).let { p ->
        if (id in collapsed || p.id in collapsed || p.sensitive) emptyList() else p.media.take(MAX_PER_POST).ifEmpty { p.quoted?.takeUnless { it.sensitive }?.media?.take(1).orEmpty() }
    }
    return ahead.flatMap { item ->
        when (item) {
            is TimelineItem.PostItem -> item.post.shown()
            is TimelineItem.Thread -> item.posts.flatMap { it.shown() }
            else -> emptyList()
        }
    }
}

/** Loads the pictures of the posts about to scroll in; turning around drops the ones not needed. */
@Composable
internal fun PreloadPictures(list: LazyListState, items: List<TimelineItem>, collapsed: Set<String>) {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val now by rememberUpdatedState(items to collapsed)
    LaunchedEffect(list, container) {
        val loader = SingletonImageLoader.get(context)
        val running = HashMap<String, Disposable>()
        try {
            snapshotFlow {
                val visible = list.layoutInfo.visibleItemsInfo
                Triple(visible.firstOrNull()?.key, visible.lastOrNull()?.key, list.lastScrolledBackward) to now
            }.distinctUntilChanged().collect { (view, content) ->
                val (first, last, up) = view
                val count = preloadCount(container.photoQuality.value, container.metered.value)
                val edge = if (up) first else last
                val from = content.first.indexOfFirst { it.key == edge }
                val next = if (count == 0) emptyList() else picturesAhead(content.first, from, !up, count, content.second)
                val keep = next.mapTo(HashSet()) { it.previewUrl }
                running.entries.removeAll { (url, job) -> (url !in keep).also { if (it) job.dispose() } }
                val width = list.layoutInfo.viewportSize.width - with(density) { CARD_INSETS.roundToPx() }
                if (width <= 0) return@collect
                next.forEach { m ->
                    if (m.previewUrl in running) return@forEach
                    val height = (width / (MediaSizing.ratio(m) ?: (16f / 9)).coerceIn(0.8f, 1.9f)).toInt()
                    running[m.previewUrl] = loader.enqueue(PhotoSizes.request(context, m).size(width, height).build())
                }
            }
        } finally {
            running.values.forEach { it.dispose() }
        }
    }
}

private const val MAX_PER_POST = 2

/** The card's outer and inner margins: what's left is the picture's width. */
private val CARD_INSETS = 56.dp
