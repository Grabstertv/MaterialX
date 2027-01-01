package com.grabsterstudios.materialx.ui.settings

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.grabsterstudios.materialx.designsystem.Space
import com.grabsterstudios.materialx.ui.nav.Tab
import com.grabsterstudios.materialx.ui.post.CardPosition
import com.grabsterstudios.materialx.ui.post.cardShape
import kotlin.math.abs

/**
 * Pages in an order of your own: hold a row's handle and drag it. Shared by the navigation bar's
 * settings and the sidebar's, where a null among the [rows] is a line pages can be dragged across.
 * [topOf]: where a row of a list starts, in pixels from the first one.
 */
internal class Reorder<T : Tab?>(
    val rows: SnapshotStateList<T>, private val list: LazyListState,
    private val topOf: (List<T>, Int) -> Float, private val onDone: () -> Unit,
) {
    var dragged by mutableStateOf<Tab?>(null)
        private set
    /** How far the row in hand is from its place. */
    var offset by mutableFloatStateOf(0f)
        private set

    fun start(tab: Tab) { dragged = tab; offset = 0f }

    fun end() { dragged = null; offset = 0f; onDone() }

    /** The row in hand went [dy] further. True when it took another one's place. */
    fun drag(dy: Float): Boolean {
        val tab = dragged ?: return false
        offset += dy
        val from = rows.indexOfFirst { it == tab }
        val to = nearestRow(rows, from, offset, topOf)
        if (to == from) return false
        val before = topOf(rows, from)
        keepScroll()
        rows.add(to, rows.removeAt(from))
        offset -= topOf(rows, to) - before
        return true
    }

    /** One step up or down, for screen readers. */
    fun step(tab: Tab, by: Int): Boolean {
        val from = rows.indexOfFirst { it == tab }
        val to = from + by
        if (from < 0 || to !in rows.indices) return false
        keepScroll()
        rows.add(to, rows.removeAt(from))
        onDone()
        return true
    }

    /** A moved row would otherwise drag the scroll position along (the list holds on to its first row). */
    private fun keepScroll() = list.requestScrollToItem(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset)
}

/** The place whose start is closest to where the row from [from], moved by [offset], is now. */
internal fun <T> nearestRow(rows: List<T>, from: Int, offset: Float, topOf: (List<T>, Int) -> Float): Int {
    val at = topOf(rows, from) + offset
    return rows.indices.minByOrNull { abs(topOf(rows, it) - at) } ?: from
}

/** Scrolls while a row is held near the top or bottom of the page. */
@Composable
internal fun ScrollAtEdges(reorder: Reorder<*>, list: LazyListState, haptics: HapticFeedback = LocalHapticFeedback.current) {
    val edge = with(LocalDensity.current) { Space.xxl.toPx() }
    val step = with(LocalDensity.current) { 8.dp.toPx() }
    val held = reorder.dragged
    LaunchedEffect(held) {
        if (held == null) return@LaunchedEffect
        while (true) {
            withFrameNanos { }
            val row = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == rowKey(held) } ?: continue
            val top = row.offset + reorder.offset
            val over = when {
                top < edge -> (top - edge) / edge
                top + row.size > list.layoutInfo.viewportEndOffset - edge -> (top + row.size - list.layoutInfo.viewportEndOffset + edge) / edge
                else -> continue
            }
            val moved = list.scrollBy(step * over.coerceIn(-1f, 1f))
            if (moved != 0f && reorder.drag(moved)) haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
        }
    }
}

internal fun rowKey(tab: Tab) = "in-${tab.name}"

/** A page with its handle and its switch. [on] false: it keeps its place but doesn't show. */
@Composable
internal fun LazyItemScope.ReorderRow(
    reorder: Reorder<*>, tab: Tab, position: CardPosition, on: Boolean = true, canSwitch: Boolean, onSwitch: (Boolean) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val held = reorder.dragged == tab
    val lift by animateDpAsState(if (held) 8.dp else 0.dp, MaterialTheme.motionScheme.fastSpatialSpec(), label = "lift")
    val current by rememberUpdatedState(reorder)
    Surface(
        color = if (held) scheme.secondaryContainer else if (on) scheme.surfaceContainer else scheme.surfaceContainerLow,
        shape = if (held) MaterialTheme.shapes.extraLarge else cardShape(position, 28.dp),
        shadowElevation = lift,
        modifier = Modifier.fillMaxWidth()
            .then(if (held) Modifier.zIndex(1f).graphicsLayer { translationY = reorder.offset; scaleX = 1.02f; scaleY = 1.02f } else Modifier.animateItem()),
    ) {
        Row(Modifier.heightIn(min = ROW_HEIGHT).padding(start = Space.xs, end = Space.m), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(48.dp)
                    .semantics {
                        customActions = listOf(
                            CustomAccessibilityAction("Move ${tab.label} up") { current.step(tab, -1) },
                            CustomAccessibilityAction("Move ${tab.label} down") { current.step(tab, 1) },
                        )
                    }
                    .pointerInput(tab) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { current.start(tab); haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate) },
                            onDragEnd = { current.end() },
                            onDragCancel = { current.end() },
                            onDrag = { change, amount ->
                                change.consume()
                                if (current.drag(amount.y)) haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                            },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.DragIndicator, "Drag to reorder ${tab.label}", tint = scheme.onSurfaceVariant) }
            PageBadge(tab, on)
            Text(
                tab.label, style = MaterialTheme.typography.titleMediumEmphasized, color = if (on || held) scheme.onSurface else scheme.onSurfaceVariant,
                modifier = Modifier.weight(1f).padding(start = Space.m),
            )
            Switch(
                checked = on, enabled = canSwitch,
                onCheckedChange = {
                    haptics.performHapticFeedback(if (it) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
                    onSwitch(it)
                },
            )
        }
    }
}

/** A page's icon; brighter while it shows. */
@Composable
internal fun PageBadge(tab: Tab, on: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        color = if (on) scheme.primaryContainer else scheme.surfaceContainerHighest,
        contentColor = if (on) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.size(48.dp),
    ) { Box(contentAlignment = Alignment.Center) { Icon(tab.icon, null) } }
}
