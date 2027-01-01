package com.grabsterstudios.materialx.ui.settings

import com.grabsterstudios.materialx.ui.post.positionOf
import com.grabsterstudios.materialx.designsystem.Space
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.ui.nav.Tab
import com.grabsterstudios.materialx.ui.post.cardShape
import kotlinx.coroutines.launch
import androidx.compose.foundation.lazy.rememberLazyListState
import com.grabsterstudios.materialx.ui.shell.BottomNavBar

/**
 * Choose what sits in the navigation bar and in which order: a live preview of the bar, the current tabs (long-press the handle and drag to reorder), and everything else that
 * can be added. 2 to 5 tabs, so the bar always fits the cover screen.
 */
@Composable
fun NavBarSettingsScreen(onBack: () -> Unit) {
    val container = LocalAppContainer.current
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val saved by container.settings.tabs.collectAsStateWithLifecycle(null)
    val order = remember { mutableStateListOf<Tab>() }
    fun persist() = scope.launch { container.settings.setTabs(order.toList()) }

    val rowPx = with(LocalDensity.current) { (ROW_HEIGHT + Space.xxs).toPx() }
    val listState = rememberLazyListState()
    val reorder = remember(rowPx) { Reorder(order, listState, { _, i -> i * rowPx }, { persist() }) }
    LaunchedEffect(saved) { saved?.let { if (reorder.dragged == null && it != order.toList()) { order.clear(); order.addAll(it) } } }
    ScrollAtEdges(reorder, listState)

    SettingsPage(
        "Navigation bar", "Your tabs, your order", onBack,
        actions = { TextButton(onClick = { order.clear(); order.addAll(Tab.DEFAULT_TABS); persist() }) { Text("Reset") } },
        // The page holds still while a row is dragged (no scrolling under the finger).
        state = listState, scrolls = reorder.dragged == null,
    ) {
        item("preview") { Preview(order) }
        item("inbar") { GroupLabel("In the bar · ${order.size} of ${Tab.MAX_TABS}") }
        itemsIndexed(order, key = { _, t -> rowKey(t) }) { i, t ->
            ReorderRow(reorder, t, positionOf(i, order.size), canSwitch = order.size > Tab.MIN_TABS) { order.remove(t); persist() }
        }
        val rest = Tab.entries.filter { it.inBar && it !in order }
        if (rest.isNotEmpty()) {
            item("more") {
                GroupLabel(if (order.size >= Tab.MAX_TABS) "More · the bar is full, remove one to add" else "More destinations")
            }
            itemsIndexed(rest, key = { _, t -> "out-${t.name}" }) { i, t ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = cardShape(positionOf(i, rest.size), 28.dp),
                    modifier = Modifier.fillMaxWidth().animateItem(),
                ) {
                    Row(Modifier.heightIn(min = ROW_HEIGHT).padding(start = 16.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        PageBadge(t, on = false)
                        Text(t.label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).padding(start = 16.dp))
                        Switch(
                            checked = false,
                            enabled = order.size < Tab.MAX_TABS,
                            onCheckedChange = { order.add(t); haptics.performHapticFeedback(HapticFeedbackType.ToggleOn); persist() },
                        )
                    }
                }
            }
        }
    }
}

/** The real navigation bar, rendered with the current choice (first tab selected). */
@Composable
private fun Preview(order: List<Tab>) {
    BottomNavBar(
        tabs = order, selected = order.firstOrNull(), onSelect = {}, preview = true,
        modifier = Modifier.padding(bottom = 8.dp).clip(MaterialTheme.shapes.extraLarge),
    )
}
