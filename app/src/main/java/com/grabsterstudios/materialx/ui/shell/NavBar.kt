package com.grabsterstudios.materialx.ui.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import com.grabsterstudios.materialx.ui.nav.Tab
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarDefaults
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.ui.graphics.Color

/** Unread notifications shown on the Notifications tab. */
val LocalNotificationBadge = compositionLocalOf { 0 }

/** A tab's icon (filled when selected), with the unread badge on Notifications. */
@Composable
internal fun TabIcon(t: Tab, selected: Boolean, badge: Boolean = true, described: Boolean = true) {
    val count = if (t == Tab.Notifications && badge) LocalNotificationBadge.current else 0
    // A plain overlay, not BadgedBox: BadgedBox reads the badge text's baseline, and inside the
    // modal rail's lookahead animation that crashes Compose (NPE in getAlignmentLinesOwner).
    Box {
        Icon(if (selected) t.selectedIcon else t.icon, if (described) t.label else null)
        if (count > 0) {
            androidx.compose.material3.Badge(
                Modifier.align(Alignment.TopEnd).offset(x = 10.dp, y = (-6).dp)
                    .semantics { contentDescription = "$count unread" },
            ) { Text(if (count > 99) "99+" else count.toString()) }
        }
    }
}

/**
 * The compact bottom navigation bar: one surface-container band with a little air above the
 * items. Shared with the Navigation bar settings preview, so the preview is the real thing.
 */
@Composable
fun BottomNavBar(tabs: List<Tab>, selected: Tab?, onSelect: (Tab) -> Unit, modifier: Modifier = Modifier, preview: Boolean = false) {
    // A little air above the items so the bar doesn't feel pressed against the list.
    Column(modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer)) {
        Spacer(Modifier.size(8.dp))
        ShortNavigationBar(
            containerColor = Color.Transparent,
            // The preview sits mid-page, so it leaves out the system navigation bar's inset.
            windowInsets = if (preview) WindowInsets(0) else ShortNavigationBarDefaults.windowInsets,
        ) {
            tabs.forEach { t ->
                ShortNavigationBarItem(
                    selected = t == selected,
                    onClick = { onSelect(t) },
                    icon = { TabIcon(t, t == selected, badge = !preview) },
                    label = { TabLabel(t.label) },
                )
            }
        }
    }
}

/** The unread count for [t], drawn over (not inside) a toolbar button so its shape doesn't crop it. */
@Composable
private fun TabBadge(t: Tab, modifier: Modifier = Modifier) {
    val count = if (t == Tab.Notifications) LocalNotificationBadge.current else 0
    if (count > 0) {
        androidx.compose.material3.Badge(modifier.semantics { contentDescription = "$count unread" }) {
            Text(if (count > 99) "99+" else count.toString())
        }
    }
}

/** A tab's name. Large system text stops growing here, where "Notifications" would break in two. */
@Composable
internal fun TabLabel(text: String) {
    val density = androidx.compose.ui.platform.LocalDensity.current
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalDensity provides
            androidx.compose.ui.unit.Density(density.density, density.fontScale.coerceAtMost(TAB_LABEL_MAX_SCALE)),
    ) { Text(text, maxLines = 1, softWrap = false) }
}

private const val TAB_LABEL_MAX_SCALE = 1.15f
