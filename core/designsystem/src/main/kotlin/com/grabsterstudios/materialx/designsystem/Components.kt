package com.grabsterstudios.materialx.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.TabIndicatorScope
import androidx.compose.material3.TabPosition
import androidx.compose.ui.graphics.Color

/**
 * M3 Expressive *connected button group* (replaces segmented buttons): single-select, equal widths,
 * shape morph on press/check, a haptic tick on change.
 */
@Composable
fun <T> ConnectedChoiceGroup(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: (T) -> String,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        options.forEachIndexed { i, option ->
            ToggleButton(
                checked = option == selected,
                onCheckedChange = {
                    if (option != selected) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    onSelect(option)
                },
                modifier = Modifier.weight(1f).semantics { role = Role.RadioButton },
                shapes = when (i) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                // Unchecked buttons need their own fill so they read as buttons on container surfaces.
                colors = ToggleButtonDefaults.colors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            ) { Text(label(option), maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
    }
}

/**
 * A horizontally scrolling row of M3E toggle buttons, for choices too many for a connected group
 * (search result types, profile sections). Checked = filled and squarer; unchecked = tonal pill.
 */
@Composable
fun <T> ChoiceChipsRow(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: (T) -> String,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = Space.text, vertical = Space.s),
) {
    val haptics = LocalHapticFeedback.current
    LazyRow(modifier.fillMaxWidth(), contentPadding = contentPadding, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        itemsIndexed(options) { _, option ->
            ToggleButton(
                checked = option == selected,
                onCheckedChange = {
                    if (option != selected) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    onSelect(option)
                },
                colors = ToggleButtonDefaults.colors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
                modifier = Modifier.heightIn(min = 44.dp).semantics { role = Role.RadioButton },
            ) { Text(label(option), maxLines = 1) }
        }
    }
}

/**
 * Tabs for switching between content panes (feeds, profile sections, result types). Primary
 * tabs with a rounded indicator under the label; with a [pager] the indicator follows the swipe.
 * [scrollable] for more options than fit (search result types).
 */
@Composable
fun <T> ContentTabs(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: (T) -> String,
    modifier: Modifier = Modifier,
    pager: PagerState? = null,
    scrollable: Boolean = false,
    containerColor: Color = MaterialTheme.colorScheme.surface,
) {
    val haptics = LocalHapticFeedback.current
    val index = options.indexOf(selected).coerceAtLeast(0)
    val color = MaterialTheme.colorScheme.primary
    val indicator: @Composable TabIndicatorScope.() -> Unit = {
        val shape = RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp)
        // Scrollable rows: Material places it (its tab positions there don't match our own maths,
        // which put the line right of the label); it glides to the new tab once a swipe settles.
        val base = if (pager == null || scrollable) Modifier.tabIndicatorOffset(index, matchContentSize = true)
        else Modifier.tabIndicatorLayout { measurable, constraints, positions ->
            // Between two pages the indicator sits between their tabs, sized like both.
            val p = (pager.currentPage + pager.currentPageOffsetFraction).coerceIn(0f, positions.lastIndex.toFloat())
            val i = p.toInt().coerceIn(0, positions.lastIndex)
            val j = (i + 1).coerceAtMost(positions.lastIndex)
            val f = p - i
            val a = positions[i]; val b = positions[j]
            fun start(t: TabPosition) = t.left + (t.width - t.contentWidth) / 2
            val w = (a.contentWidth + (b.contentWidth - a.contentWidth) * f).roundToPx()
            val x = (start(a) + (start(b) - start(a)) * f).roundToPx()
            val placeable = measurable.measure(constraints.copy(minWidth = w, maxWidth = w))
            layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(x, constraints.maxHeight - placeable.height) }
        }
        Box(
            base.height(3.dp).background(color, shape),
        )
    }
    val tabs: @Composable () -> Unit = {
        options.forEachIndexed { i, option ->
            androidx.compose.material3.Tab(
                selected = i == index,
                onClick = {
                    if (option != selected) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    onSelect(option)
                },
                text = { Text(label(option), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall) },
                // x.com labels the selected tab in its ink; the underline stays the accent.
                selectedContentColor = LocalBrandInk.current?.selectedTab ?: MaterialTheme.colorScheme.primary,
                unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.heightIn(min = 48.dp),
            )
        }
    }
    if (scrollable) {
        PrimaryScrollableTabRow(
            selectedTabIndex = index, modifier = modifier, containerColor = containerColor,
            edgePadding = 8.dp, indicator = indicator, tabs = tabs,
        )
    } else {
        PrimaryTabRow(
            selectedTabIndex = index, modifier = modifier, containerColor = containerColor,
            indicator = indicator, tabs = tabs,
        )
    }
}
