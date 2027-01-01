package com.grabsterstudios.materialx.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.data.SidebarItem
import com.grabsterstudios.materialx.designsystem.Space
import com.grabsterstudios.materialx.ui.nav.Tab
import com.grabsterstudios.materialx.ui.post.positionOf
import com.grabsterstudios.materialx.ui.shell.LocalWideShell
import com.grabsterstudios.materialx.ui.shell.pinnedRoom
import kotlinx.coroutines.launch

/**
 * Which pages the sidebar of a wide screen shows and in which order, apart from the phone's bar
 * (D103, D104). The ones above the line always stay in view; the ones below it scroll.
 */
@Composable
fun SidebarSettingsScreen(onBack: () -> Unit) {
    val container = LocalAppContainer.current
    val scope = rememberCoroutineScope()
    val saved by container.settings.sidebar.collectAsStateWithLifecycle(null)
    // Null is the line.
    val rows = remember { mutableStateListOf<Tab?>() }
    val off = remember { mutableStateListOf<Tab>() }
    fun persist() {
        val items = sidebarItems(rows, off)
        scope.launch { container.settings.setSidebar(items) }
    }

    val gap = with(LocalDensity.current) { Space.xxs.toPx() }
    val rowPx = with(LocalDensity.current) { ROW_HEIGHT.toPx() } + gap
    val linePx = with(LocalDensity.current) { LINE_HEIGHT.toPx() } + gap
    val list = rememberLazyListState()
    val reorder = remember(rowPx, linePx) { Reorder(rows, list, { order, i -> rowTop(order, i, rowPx, linePx) }, ::persist) }
    LaunchedEffect(saved) {
        val items = saved ?: return@LaunchedEffect
        if (reorder.dragged != null || items == sidebarItems(rows, off)) return@LaunchedEffect
        val (pinned, more) = items.partition { it.pinned }
        rows.clear(); rows.addAll(pinned.map { it.tab }); rows.add(null); rows.addAll(more.map { it.tab })
        off.clear(); off.addAll(items.filter { !it.on }.map { it.tab })
    }
    ScrollAtEdges(reorder, list)

    val line = rows.indexOf(null)
    val shown = rows.size - 1 - off.size
    // Folded there's no sidebar to measure.
    val room = if (LocalWideShell.current) pinnedRoom() else rows.size
    val tooMany = line >= 0 && rows.take(line).count { it !in off } > room
    SettingsPage(
        "Sidebar", "Its pages, your order", onBack,
        actions = { TextButton(onClick = { scope.launch { container.settings.setSidebar(null) } }) { Text("Reset") } },
        state = list, scrolls = reorder.dragged == null,
    ) {
        item("note") { SettingsNote("Hold a handle to drag a page. Pinned pages always stay visible, the others scroll. This is only for large screens; the phone's navigation bar has its own order.") }
        if (line < 0) return@SettingsPage
        item("pinned") { GroupLabel(if (tooMany) "Pinned · this screen has room for $room" else "Pinned") }
        fun group(from: Int, to: Int) = itemsIndexed(rows.subList(from, to).filterNotNull(), key = { _, t -> rowKey(t) }) { i, t ->
            val on = t !in off
            ReorderRow(reorder, t, positionOf(i, to - from), on, canSwitch = !on || shown > Tab.MIN_TABS) { now ->
                if (now) off.remove(t) else off.add(t)
                persist()
            }
        }
        group(0, line)
        item("line") { PinLine(Modifier.animateItem()) }
        group(line + 1, rows.size)
    }
}

/** What's saved of the list: the pages before the line are pinned. */
internal fun sidebarItems(rows: List<Tab?>, off: List<Tab>): List<SidebarItem> {
    val line = rows.indexOf(null)
    return rows.mapIndexedNotNull { i, t -> t?.let { SidebarItem(it, it !in off, pinned = i < line) } }
}

/** Where row [i] starts: the line (null) is lower than a page. */
internal fun rowTop(rows: List<Tab?>, i: Int, row: Float, line: Float): Float =
    if (rows.indexOf(null) in 0..<i) (i - 1) * row + line else i * row

@Composable
private fun PinLine(modifier: Modifier) = Row(
    modifier.fillMaxWidth().height(LINE_HEIGHT).padding(horizontal = Space.m),
    horizontalArrangement = Arrangement.spacedBy(Space.m), verticalAlignment = Alignment.CenterVertically,
) {
    Text(
        "Scrolls", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
        maxLines = 1, overflow = TextOverflow.Ellipsis,
    )
    HorizontalDivider(Modifier.weight(1f))
}

private val LINE_HEIGHT = 48.dp
