package com.grabsterstudios.materialx.ui.shell

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuOpen
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.material3.WideNavigationRailValue
import androidx.compose.material3.rememberWideNavigationRailState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material.icons.filled.AccountCircle
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.ui.nav.LocalBottomInset
import com.grabsterstudios.materialx.ui.nav.LocalSharedTransition
import com.grabsterstudios.materialx.ui.nav.Tab
import com.grabsterstudios.materialx.ui.nav.WebKey
import kotlinx.coroutines.launch
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.ModalWideNavigationRail
import androidx.compose.material3.WideNavigationRailDefaults
import androidx.compose.material3.WideNavigationRailItemDefaults
import androidx.compose.ui.platform.LocalDensity
import com.grabsterstudios.materialx.designsystem.LocalBrandInk
import com.grabsterstudios.materialx.ui.compose.LocalCompose
import com.grabsterstudios.materialx.ui.nav.LocalChromeHost
import com.grabsterstudios.materialx.ui.post.Avatar

@Composable
internal fun WideLayout(
    tab: Tab, tabs: List<Tab>, stacks: Map<Tab, NavBackStack<NavKey>>, onSelect: (Tab) -> Unit, onCompose: () -> Unit,
    onAvatar: () -> Unit,
) {
    val rail = rememberWideNavigationRailState(WideNavigationRailValue.Collapsed)
    val scope = rememberCoroutineScope()
    val expanded = rail.targetValue == WideNavigationRailValue.Expanded
    val viewer by LocalAppContainer.current.viewer.collectAsStateWithLifecycle()
    val colors = WideNavigationRailDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    val itemColors = WideNavigationRailItemDefaults.colors(
        selectedIndicatorColor = MaterialTheme.colorScheme.secondaryContainer,
        selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
    )
    Row(Modifier.fillMaxSize()) {
        // Modal while expanded: the labelled rail slides over the content instead of resizing it
        // (re-laying out every timeline each frame was the delay and frame drops when expanding).
        ModalWideNavigationRail(
            state = rail,
            hideOnCollapse = false,
            colors = colors,
            header = {
                // Every header control is 56dp wide so their centres line up with the item indicators.
                // Collapsed: centred in the 96dp rail like the item icons. Expanded: lined up with the items' start.
                Column(
                    if (expanded) Modifier.padding(start = 20.dp) else Modifier.width(96.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = if (expanded) Alignment.Start else Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.size(56.dp), contentAlignment = Alignment.Center) {
                        IconButton(onClick = { scope.launch { rail.collapse() }; onAvatar() }, modifier = Modifier.size(48.dp)) {
                            viewer?.let { Avatar(it, 40.dp, clickable = false) }
                                ?: Icon(Icons.Filled.AccountCircle, "Account")
                        }
                    }
                    Box(Modifier.size(56.dp), contentAlignment = Alignment.Center) {
                        IconButton(onClick = { scope.launch { rail.toggle() } }, shapes = IconButtonDefaults.shapes()) {
                            Icon(if (expanded) Icons.AutoMirrored.Filled.MenuOpen else Icons.Filled.Menu, if (expanded) "Collapse" else "Expand")
                        }
                    }
                    val compose = LocalCompose.current
                    ExtendedFloatingActionButton(
                        onClick = { scope.launch { rail.collapse() }; onCompose() }, expanded = expanded,
                        modifier = Modifier.onGloballyPositioned { compose.fabBounds = it.boundsInWindow() },
                        containerColor = LocalBrandInk.current?.fab ?: MaterialTheme.colorScheme.primaryContainer,
                        contentColor = LocalBrandInk.current?.onFab ?: MaterialTheme.colorScheme.onPrimaryContainer,
                        icon = { Icon(Icons.Filled.Edit, "Post") }, text = { Text("Post") },
                    )
                    Spacer(Modifier.size(8.dp))
                }
            },
        ) {
            tabs.forEach { t ->
                WideNavigationRailItem(
                    selected = t == tab,
                    onClick = { onSelect(t); scope.launch { rail.collapse() } },
                    icon = { TabIcon(t, t == tab) },
                    label = { TabLabel(t.label) },
                    railExpanded = expanded,
                    colors = itemColors,
                )
            }
        }
        val navBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        Box(Modifier.weight(1f).fillMaxHeight()) {
            CompositionLocalProvider(LocalBottomInset provides navBar + 8.dp) { TabContent(tab, stacks) }
        }
    }
}

@Composable
internal fun CompactLayout(
    tab: Tab, tabs: List<Tab>, stacks: Map<Tab, NavBackStack<NavKey>>, barVisible: Boolean,
    hideOnScroll: NestedScrollConnection, onSelect: (Tab) -> Unit, onCompose: () -> Unit,
) {
    val navBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    // Settings pages are full-screen on the cover screen: no bar, no compose button.
    // Chat may hide the bar inside a conversation, but only while Chat is what's on screen.
    val top = stacks.getValue(tab).lastOrNull()
    val chromeless = (top != null && isSettingsKey(top)) ||
        (top is WebKey && top.root && LocalChromeHost.current.hidden)
    val shared = LocalSharedTransition.current
    val motion = MaterialTheme.motionScheme
    val density = LocalDensity.current
    var barHeight by remember { mutableStateOf(0.dp) }
    Box(Modifier.fillMaxSize().nestedScroll(hideOnScroll)) {
        // Lists scroll underneath the bar and the compose button, so they pad by both.
        val inset = if (chromeless) navBar else barHeight + CompactFabClearance
        CompositionLocalProvider(LocalBottomInset provides inset) { TabContent(tab, stacks) }
        // Above the pages even while a post or profile flies between them (shared elements are
        // drawn in the transition overlay, which otherwise covers the bar).
        val overlay = shared?.let { with(it) { Modifier.renderInSharedTransitionScopeOverlay(zIndexInOverlay = 2f) } } ?: Modifier
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().zIndex(1f).then(overlay), horizontalAlignment = Alignment.End) {
            // The compose button tucks away while scrolling down and springs back (with a little
            // overshoot) when scrolling up.
            AnimatedVisibility(
                visible = !chromeless && barVisible,
                enter = scaleIn(motion.defaultSpatialSpec(), initialScale = 0.4f) + fadeIn(motion.defaultEffectsSpec()),
                exit = scaleOut(motion.fastSpatialSpec(), targetScale = 0.4f) + fadeOut(motion.fastEffectsSpec()),
            ) {
                val compose = LocalCompose.current
                FloatingActionButton(
                    onClick = onCompose,
                    modifier = Modifier.padding(end = 16.dp, bottom = 16.dp)
                        .onGloballyPositioned { compose.fabBounds = it.boundsInWindow() },
                    containerColor = LocalBrandInk.current?.fab ?: MaterialTheme.colorScheme.primaryContainer,
                    contentColor = LocalBrandInk.current?.onFab ?: MaterialTheme.colorScheme.onPrimaryContainer,
                ) { Icon(Icons.Filled.Edit, "Post") }
            }
            AnimatedVisibility(
                visible = !chromeless,
                enter = slideInVertically(motion.defaultSpatialSpec()) { it } + fadeIn(motion.defaultEffectsSpec()),
                exit = slideOutVertically(motion.fastSpatialSpec()) { it } + fadeOut(motion.fastEffectsSpec()),
            ) {
                BottomNavBar(tabs, tab, onSelect, Modifier.onSizeChanged { barHeight = with(density) { it.height.toDp() } })
            }
        }
    }
}

/** Room for the compose button (56dp + its 16dp margin + a little air) above the navigation bar. */
private val CompactFabClearance = 88.dp
