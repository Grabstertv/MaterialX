package com.grabsterstudios.materialx.ui.settings

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.ui.nav.Tab
import com.grabsterstudios.materialx.ui.post.CardPosition
import com.grabsterstudios.materialx.ui.post.cardShape
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val ROW_HEIGHT = 76.dp

/**
 * Choose what sits in the navigation bar and in which order: a live preview of the floating
 * toolbar, the current tabs (long-press the handle and drag to reorder), and everything else that
 * can be added. 2 to 5 tabs, so the bar always fits the cover screen.
 */
@Composable
fun NavBarSettingsScreen(onBack: () -> Unit) {
    val container = LocalAppContainer.current
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val saved by container.settings.tabs.collectAsState(null)
    val order = remember { mutableStateListOf<Tab>() }
    LaunchedEffect(saved) { saved?.let { if (order.isEmpty() || it != order.toList()) { order.clear(); order.addAll(it) } } }
    fun persist() = scope.launch { container.settings.setTabs(order.toList()) }

    var dragging by remember { mutableStateOf<Tab?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    val rowPx = with(LocalDensity.current) { (ROW_HEIGHT + 2.dp).toPx() }

    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text("Navigation bar") },
                subtitle = { Text("Your tabs, your order") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = {
                    TextButton(onClick = { order.clear(); order.addAll(Tab.DEFAULT_TABS); persist() }) { Text("Reset") }
                },
                scrollBehavior = scroll,
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            item("preview") { Preview(order) }
            item("inbar") { GroupLabel("In the bar · ${order.size} of ${Tab.MAX_TABS}") }
            itemsIndexed(order, key = { _, t -> "in-${t.name}" }) { i, t ->
                val isDragged = dragging == t
                val elevation by animateDpAsState(if (isDragged) 8.dp else 0.dp, label = "lift")
                val position = position(i, order.size)
                Surface(
                    color = if (isDragged) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                    shape = if (isDragged) MaterialTheme.shapes.extraLarge else cardShape(position, 28.dp),
                    shadowElevation = elevation,
                    modifier = Modifier.fillMaxWidth()
                        .then(if (isDragged) Modifier.zIndex(1f).graphicsLayer { translationY = dragOffset; scaleX = 1.02f; scaleY = 1.02f } else Modifier.animateItem()),
                ) {
                    Row(Modifier.heightIn(min = ROW_HEIGHT).padding(start = 4.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(48.dp).pointerInput(t) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { dragging = t; dragOffset = 0f; haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate) },
                                    onDragEnd = { dragging = null; dragOffset = 0f; persist() },
                                    onDragCancel = { dragging = null; dragOffset = 0f; persist() },
                                    onDrag = { change, amount ->
                                        change.consume()
                                        dragOffset += amount.y
                                        val from = order.indexOf(t)
                                        val to = (from + (dragOffset / rowPx).roundToInt()).coerceIn(0, order.lastIndex)
                                        if (to != from) {
                                            order.add(to, order.removeAt(from))
                                            dragOffset -= (to - from) * rowPx
                                            haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                                        }
                                    },
                                )
                            },
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Filled.DragIndicator, "Drag to reorder", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                        TabBadge(t, inBar = true)
                        Text(t.label, style = MaterialTheme.typography.titleMediumEmphasized, modifier = Modifier.weight(1f).padding(start = 16.dp))
                        Switch(
                            checked = true,
                            enabled = order.size > Tab.MIN_TABS,
                            onCheckedChange = { order.remove(t); haptics.performHapticFeedback(HapticFeedbackType.ToggleOff); persist() },
                        )
                    }
                }
            }
            val rest = Tab.entries.filter { it !in order }
            if (rest.isNotEmpty()) {
                item("more") {
                    GroupLabel(if (order.size >= Tab.MAX_TABS) "More · the bar is full, remove one to add" else "More destinations")
                }
                itemsIndexed(rest, key = { _, t -> "out-${t.name}" }) { i, t ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = cardShape(position(i, rest.size), 28.dp),
                        modifier = Modifier.fillMaxWidth().animateItem(),
                    ) {
                        Row(Modifier.heightIn(min = ROW_HEIGHT).padding(start = 16.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                            TabBadge(t, inBar = false)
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
            item("hint") {
                Text(
                    "Long-press the handle to drag. Back from any tab returns to the first one. Anything not in the bar stays in the drawer.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
                Spacer(Modifier.height(32.dp))
            }
        }
    }
}

private fun position(i: Int, size: Int) = when {
    size == 1 -> CardPosition.Single
    i == 0 -> CardPosition.First
    i == size - 1 -> CardPosition.Last
    else -> CardPosition.Middle
}

@Composable
private fun TabBadge(t: Tab, inBar: Boolean) {
    Surface(
        color = if (inBar) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = if (inBar) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.size(44.dp),
    ) { Box(contentAlignment = Alignment.Center) { Icon(t.icon, null) } }
}

/** The real floating toolbar, rendered with the current choice (first tab selected). */
@Composable
private fun Preview(order: List<Tab>) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.extraLarge, modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
        Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            HorizontalFloatingToolbar(
                expanded = true,
                floatingActionButton = {
                    FloatingToolbarDefaults.VibrantFloatingActionButton(onClick = {}) { Icon(Icons.Filled.Edit, null) }
                },
                colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors(),
            ) {
                order.forEachIndexed { i, t ->
                    FilledIconToggleButton(
                        checked = i == 0,
                        onCheckedChange = {},
                        shapes = IconButtonDefaults.toggleableShapes(),
                        colors = IconButtonDefaults.filledIconToggleButtonColors(
                            containerColor = Color.Transparent,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            checkedContainerColor = MaterialTheme.colorScheme.primary,
                            checkedContentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    ) { Icon(if (i == 0) t.selectedIcon else t.icon, t.label) }
                }
            }
        }
    }
}
