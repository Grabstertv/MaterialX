package com.grabsterstudios.materialx.ui.home

import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.model.TimelineItem
import com.grabsterstudios.materialx.ui.timeline.TimelineViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged

/** How long a post must stay on screen to count as seen (flicking past doesn't). */
private const val SEEN_AFTER_MS = 500L

/** While [showing], remembers which of the feed's posts were really on screen (D86). */
@Composable
internal fun TrackSeen(vm: TimelineViewModel, list: LazyListState, showing: Boolean) {
    val container = LocalAppContainer.current
    val foreground by container.foreground.collectAsStateWithLifecycle()
    LaunchedEffect(vm, list, showing && foreground) {
        if (!showing || !foreground) return@LaunchedEffect
        snapshotFlow { list.layoutInfo.mostlyVisibleKeys() }.distinctUntilChanged().collectLatest { keys ->
            delay(SEEN_AFTER_MS)
            container.sawInHome(postIds(vm.state.value.items, keys))
        }
    }
}

private fun LazyListLayoutInfo.mostlyVisibleKeys(): Set<Any> = visibleItemsInfo
    .filter { mostlyVisible(it.offset, it.size, viewportStartOffset + beforeContentPadding, viewportEndOffset - afterContentPadding) }
    .mapTo(HashSet()) { it.key }

/** At least half of it shows between [start] and [end], or it fills half of that space (a very tall post). */
internal fun mostlyVisible(offset: Int, size: Int, start: Int, end: Int): Boolean {
    val shown = minOf(offset + size, end) - maxOf(offset, start)
    return shown > 0 && shown * 2 >= minOf(size, end - start)
}

/** The posts behind [keys]: a repost counts for itself and for the post it shows. */
internal fun postIds(items: List<TimelineItem>, keys: Set<Any>): List<String> = items.filter { it.key in keys }.flatMap { item ->
    when (item) {
        is TimelineItem.PostItem -> listOfNotNull(item.post.id, item.post.repostOf?.id)
        is TimelineItem.Thread -> item.posts.map { it.id }
        else -> emptyList()
    }
}
