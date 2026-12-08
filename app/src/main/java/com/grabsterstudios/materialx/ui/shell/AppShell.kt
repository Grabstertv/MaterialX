package com.grabsterstudios.materialx.ui.shell

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuOpen
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.WideNavigationRail
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.material3.WideNavigationRailValue
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.rememberWideNavigationRailState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.ui.layout.Layout
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.layoutId
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.ViewModelStore
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.designsystem.ThemeSettings
import com.grabsterstudios.materialx.network.NotLoggedInException
import com.grabsterstudios.materialx.ui.bookmarks.BookmarksScreen
import com.grabsterstudios.materialx.ui.home.HomeScreen
import com.grabsterstudios.materialx.ui.media.MediaViewer
import com.grabsterstudios.materialx.ui.nav.AdBlockKey
import com.grabsterstudios.materialx.ui.nav.AppSettingsKey
import com.grabsterstudios.materialx.ui.nav.LocalPaneRole
import com.grabsterstudios.materialx.ui.nav.LocalSelectedPostId
import com.grabsterstudios.materialx.ui.nav.PaneRole
import com.grabsterstudios.materialx.ui.nav.CommunitiesKey
import com.grabsterstudios.materialx.ui.nav.CommunityKey
import com.grabsterstudios.materialx.ui.communities.CommunitiesScreen
import com.grabsterstudios.materialx.ui.communities.CommunityScreen
import com.grabsterstudios.materialx.ui.nav.ListsKey
import com.grabsterstudios.materialx.ui.nav.NavBarSettingsKey
import com.grabsterstudios.materialx.ui.nav.SelfProfileKey
import com.grabsterstudios.materialx.ui.settings.AppSettingsScreen
import com.grabsterstudios.materialx.ui.settings.NavBarSettingsScreen
import com.grabsterstudios.materialx.ui.nav.AppearanceKey
import com.grabsterstudios.materialx.ui.nav.BookmarksKey
import com.grabsterstudios.materialx.ui.nav.HomeKey
import com.grabsterstudios.materialx.ui.nav.LocalBottomInset
import com.grabsterstudios.materialx.ui.nav.LocalMediaViewer
import com.grabsterstudios.materialx.ui.nav.LocalNavigator
import com.grabsterstudios.materialx.ui.nav.LocalSharedTransition
import com.grabsterstudios.materialx.ui.nav.LocalTabReselect
import com.grabsterstudios.materialx.ui.nav.MediaViewerState
import com.grabsterstudios.materialx.ui.nav.Navigator
import com.grabsterstudios.materialx.ui.nav.NotificationsKey
import com.grabsterstudios.materialx.ui.nav.PostKey
import com.grabsterstudios.materialx.ui.nav.ProfileKey
import com.grabsterstudios.materialx.ui.nav.SearchKey
import com.grabsterstudios.materialx.ui.nav.Tab
import com.grabsterstudios.materialx.ui.nav.WebKey
import com.grabsterstudios.materialx.ui.notifications.NotificationsScreen
import com.grabsterstudios.materialx.ui.post.PostDetailScreen
import com.grabsterstudios.materialx.ui.profile.ProfileScreen
import com.grabsterstudios.materialx.ui.search.SearchScreen
import com.grabsterstudios.materialx.ui.settings.AdBlockSettingsScreen
import com.grabsterstudios.materialx.ui.settings.ThemeSettingsScreen
import com.grabsterstudios.materialx.ui.timeline.LocalRootViewModelOwner
import com.grabsterstudios.materialx.ui.web.WebScreen
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first

/** Unread notifications shown on the Notifications tab. */
val LocalNotificationBadge = compositionLocalOf { 0 }

/** A tab's icon (filled when selected), with the unread badge on Notifications. */
@Composable
private fun TabIcon(t: Tab, selected: Boolean, badge: Boolean = true) {
    val count = if (t == Tab.Notifications && badge) LocalNotificationBadge.current else 0
    // A plain overlay, not BadgedBox: BadgedBox reads the badge text's baseline, and inside the
    // modal rail's lookahead animation that crashes Compose (NPE in getAlignmentLinesOwner).
    Box {
        Icon(if (selected) t.selectedIcon else t.icon, t.label)
        if (count > 0) {
            androidx.compose.material3.Badge(
                Modifier.align(Alignment.TopEnd).offset(x = 10.dp, y = (-6).dp)
                    .semantics { contentDescription = "$count unread" },
            ) { Text(if (count > 99) "99+" else count.toString()) }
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

/** True when the navigation rail is showing (unfolded Fold, tablets): the account avatar lives in the rail then. */
val LocalWideShell = compositionLocalOf { false }

/**
 * The signed-in app. Compact width: a floating M3E toolbar with the five tabs and a vibrant
 * compose FAB, collapsing on scroll. Wide: an expandable navigation rail, and Home becomes a
 * multi-column deck. Each tab keeps its own back stack.
 */
@Composable
fun AppShell(onLogout: () -> Unit, onAddAccount: () -> Unit) {
    val container = LocalAppContainer.current
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val snackbar = remember { SnackbarHostState() }
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val viewerState = remember { MediaViewerState() }
    val reselect = remember { MutableSharedFlow<Tab>(extraBufferCapacity = 1) }
    // Root timelines live here, not in the activity: they belong to this account (AppShell is keyed by it).
    val rootOwner = remember { object : ViewModelStoreOwner { override val viewModelStore = ViewModelStore() } }
    DisposableEffect(Unit) { onDispose { rootOwner.viewModelStore.clear() } }

    // The bar's destinations come from settings; every destination keeps a stack so reordering
    // or re-adding one later doesn't lose its place.
    val tabs by container.settings.tabs.collectAsState(Tab.DEFAULT_TABS)
    var selected by rememberSaveable { mutableStateOf(Tab.Home) }
    val tab = if (selected in tabs) selected else tabs.first()
    val currentTab = androidx.compose.runtime.rememberUpdatedState(tab)
    val stacks: Map<Tab, NavBackStack<NavKey>> = Tab.entries.associateWith { rememberNavBackStack(it.root) }
    val stack = stacks.getValue(tab)
    var barVisible by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        runCatching { container.repo.viewer() }
            .onSuccess { u ->
                container.viewer.value = u
                val a = container.accounts.state.value.active
                if (u != null && a != null) container.accounts.updateProfile(a.id, u.name, u.handle, u.avatarUrl)
            }
            .onFailure { if (it is NotLoggedInException) onLogout() }
    }
    LaunchedEffect(Unit) { container.interactions.errors.collect { snackbar.showSnackbar(it) } }
    LaunchedEffect(stack.lastOrNull()) { if (stack.lastOrNull() is WebKey) barVisible = true }

    // Notifications: ask for the permission once, keep the tab badge fresh while the app is open,
    // and open whatever a tapped system notification points at.
    val context = androidx.compose.ui.platform.LocalContext.current
    val askPermission = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
    ) { }
    LaunchedEffect(Unit) {
        val flags = context.getSharedPreferences("flags", android.content.Context.MODE_PRIVATE)
        if (!com.grabsterstudios.materialx.data.XNotifications.canPost(context) && !flags.getBoolean("asked_notifications", false) &&
            container.settings.pushNotifications.first()
        ) {
            flags.edit().putBoolean("asked_notifications", true).apply()
            askPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    LaunchedEffect(Unit) {
        while (true) {
            runCatching { container.repo.badgeCounts() }.onSuccess { container.unreadNotifications.value = it.notifications }
            kotlinx.coroutines.delay(60_000)
        }
    }

    val navigator = remember {
        object : Navigator {
            override fun open(key: NavKey) {
                val st = stacks.getValue(currentTab.value)
                // Picking another post in the list column replaces the thread on the right
                // instead of stacking threads up behind it.
                if (key is PostKey && key.inList) {
                    val listIndex = st.indexOfLast { isListKey(it) }
                    while (listIndex >= 0 && st.size > listIndex + 1) st.removeAt(st.lastIndex)
                }
                if (key is ProfileKey) com.grabsterstudios.materialx.ui.nav.ProfileOrigin.consume()
                st.add(key); barVisible = true
            }
            override fun back() { stacks.getValue(currentTab.value).let { if (it.size > 1) it.removeAt(it.lastIndex) } }
            override fun openDrawer() { scope.launch { drawer.open() } }
            override fun showMessage(text: String, action: Pair<String, () -> Unit>?) {
                scope.launch {
                    snackbar.currentSnackbarData?.dismiss()
                    val result = snackbar.showSnackbar(text, actionLabel = action?.first, withDismissAction = action != null)
                    if (result == androidx.compose.material3.SnackbarResult.ActionPerformed) action?.second?.invoke()
                }
            }
        }
    }
    val compose = remember { com.grabsterstudios.materialx.ui.compose.ComposeController() }
    val onCompose = { compose.open(from = compose.fabCenter) }

    // Tab badge: X's unread count, minus what was already there when the tab was last opened.
    val unread by container.unreadNotifications.collectAsState()
    var dismissed by rememberSaveable { mutableStateOf(0) }
    LaunchedEffect(tab, unread) { if (tab == Tab.Notifications || unread < dismissed) dismissed = unread }
    val badge = (unread - dismissed).coerceAtLeast(0)

    // Reads the current tab through state, never a captured value: the modal rail can hold on to
    // an older copy of its item lambdas, and a stale "current tab" turned a switch back to Home
    // into a no-op re-tap.
    fun selectTab(t: Tab) {
        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        barVisible = true
        if (t != currentTab.value) { selected = t; return }
        val s = stacks.getValue(t)
        if (s.size > 1) while (s.size > 1) s.removeAt(s.lastIndex) else reselect.tryEmit(t)
    }

    // Back, outermost first (inner handlers such as NavDisplay's predictive back, WebView history and
    // the media viewer win while they're enabled). The fallback always pops the current stack, so a
    // two-pane scene that reports no previous entries can't let back close the app mid-stack.
    // Rule: back closes the most recent layer: the right pane's top, then the right pane, then the list.
    LaunchedEffect(tabs) {
        container.deepLinks.collect { key ->
            container.deepLinks.resetReplayCache()
            if (key is NotificationsKey) { if (Tab.Notifications in tabs) selectTab(Tab.Notifications) }
            else navigator.open(key)
        }
    }

    BackHandler(!drawer.isOpen && stack.size == 1 && tab != tabs.first()) { selected = tabs.first() }
    BackHandler(!drawer.isOpen && stack.size > 1) { stack.removeAt(stack.lastIndex) }
    BackHandler(drawer.isOpen) { scope.launch { drawer.close() } }

    val hideOnScroll = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                // Web pages (Chat, Grok) keep the bar: their own scrolling and loading would
                // otherwise hide it and leave no quick way to another tab.
                if (stacks.getValue(currentTab.value).lastOrNull() is WebKey) { barVisible = true; return Offset.Zero }
                if (available.y < -6f) barVisible = false else if (available.y > 6f) barVisible = true
                return Offset.Zero
            }
        }
    }

    val chromeHost = remember { com.grabsterstudios.materialx.ui.nav.ChromeHost() }
    SharedTransitionLayout {
        CompositionLocalProvider(
            LocalSharedTransition provides this,
            LocalMediaViewer provides viewerState,
            LocalNavigator provides navigator,
            LocalTabReselect provides reselect,
            LocalRootViewModelOwner provides rootOwner,
            LocalNotificationBadge provides badge,
            com.grabsterstudios.materialx.ui.compose.LocalCompose provides compose,
            com.grabsterstudios.materialx.ui.nav.LocalChromeHost provides chromeHost,
        ) {
            ModalNavigationDrawer(
                drawerContent = {
                    AppDrawer(
                        onOpen = { key -> scope.launch { drawer.close() }; navigator.open(key) },
                        onLogout = { scope.launch { drawer.close() }; onLogout() },
                        onAddAccount = { scope.launch { drawer.close() }; onAddAccount() },
                    )
                },
                drawerState = drawer,
                gesturesEnabled = drawer.isOpen || (tab == tabs.first() && stack.size == 1),
            ) {
                BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
                    val wide = maxWidth >= 600.dp
                    CompositionLocalProvider(LocalWideShell provides wide) {
                        if (wide) WideLayout(tab, tabs, stacks, ::selectTab, onCompose, onAvatar = navigator::openDrawer)
                        else CompactLayout(tab, tabs, stacks, barVisible, hideOnScroll, ::selectTab, onCompose)
                    }
                    SnackbarHost(
                        snackbar,
                        Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = if (wide) 8.dp else 96.dp),
                    )
                }
            }
            MediaViewer(viewerState)
            com.grabsterstudios.materialx.ui.compose.ComposeSheet(compose)
        }
    }
}

@Composable
private fun WideLayout(
    tab: Tab, tabs: List<Tab>, stacks: Map<Tab, NavBackStack<NavKey>>, onSelect: (Tab) -> Unit, onCompose: () -> Unit,
    onAvatar: () -> Unit,
) {
    val rail = rememberWideNavigationRailState(WideNavigationRailValue.Collapsed)
    val scope = rememberCoroutineScope()
    val expanded = rail.targetValue == WideNavigationRailValue.Expanded
    val viewer by LocalAppContainer.current.viewer.collectAsState()
    val colors = androidx.compose.material3.WideNavigationRailDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    val itemColors = androidx.compose.material3.WideNavigationRailItemDefaults.colors(
        selectedIndicatorColor = MaterialTheme.colorScheme.secondaryContainer,
        selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
    )
    Row(Modifier.fillMaxSize()) {
        // Modal while expanded: the labelled rail slides over the content instead of resizing it
        // (re-laying out every timeline each frame was the delay and frame drops when expanding).
        androidx.compose.material3.ModalWideNavigationRail(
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
                            viewer?.let { com.grabsterstudios.materialx.ui.post.Avatar(it, 40.dp, clickable = false) }
                                ?: Icon(Icons.Filled.AccountCircle, "Account")
                        }
                    }
                    Box(Modifier.size(56.dp), contentAlignment = Alignment.Center) {
                        IconButton(onClick = { scope.launch { rail.toggle() } }, shapes = IconButtonDefaults.shapes()) {
                            Icon(if (expanded) Icons.AutoMirrored.Filled.MenuOpen else Icons.Filled.Menu, if (expanded) "Collapse" else "Expand")
                        }
                    }
                    val compose = com.grabsterstudios.materialx.ui.compose.LocalCompose.current
                    ExtendedFloatingActionButton(
                        onClick = { scope.launch { rail.collapse() }; onCompose() }, expanded = expanded,
                        modifier = Modifier.onGloballyPositioned { compose.fabCenter = it.boundsInWindow().center },
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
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
                    label = { Text(t.label) },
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
private fun CompactLayout(
    tab: Tab, tabs: List<Tab>, stacks: Map<Tab, NavBackStack<NavKey>>, barVisible: Boolean,
    hideOnScroll: NestedScrollConnection, onSelect: (Tab) -> Unit, onCompose: () -> Unit,
) {
    val navBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    // Settings pages are full-screen on the cover screen: no bar, no compose button.
    val chromeless = stacks.getValue(tab).lastOrNull().let { it != null && isSettingsKey(it) } ||
        com.grabsterstudios.materialx.ui.nav.LocalChromeHost.current.hidden
    val motion = MaterialTheme.motionScheme
    val barProgress = remember { androidx.compose.animation.core.Animatable(if (barVisible && !chromeless) 1f else 0f) }
    LaunchedEffect(barVisible, chromeless) {
        barProgress.animateTo(if (barVisible && !chromeless) 1f else 0f, motion.defaultSpatialSpec())
    }
    Box(Modifier.fillMaxSize().nestedScroll(hideOnScroll)) {
        // Lists scroll underneath the floating toolbar, so they pad by its footprint.
        CompositionLocalProvider(LocalBottomInset provides if (chromeless) navBar else navBar + FloatingToolbarDefaults.ContainerSize + 24.dp) {
            TabContent(tab, stacks)
        }
        // The toolbar is centred for symmetry and the compose button sits at the edge, where a
        // thumb expects it. If both don't fit, the toolbar slides left just enough to clear it.
        Layout(
            content = {
                // Each slot is always present (an empty box while hidden) so measuring never misses one.
                // The bar grows out of the compose button beside it on the expressive spring (a
                // little overshoot), and tucks back into it on scroll.
                Box(Modifier.layoutId("bar").graphicsLayer {
                    val p = barProgress.value
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f, 0.5f)
                    scaleX = 0.35f + 0.65f * p
                    scaleY = 0.75f + 0.25f * p
                    translationX = (1f - p) * 48.dp.toPx()
                    alpha = (p * 1.6f).coerceIn(0f, 1f)
                }) {
                    HorizontalFloatingToolbar(
                        expanded = true,
                        colors = FloatingToolbarDefaults.standardFloatingToolbarColors(toolbarContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                    ) {
                        tabs.forEach { t ->
                            Box {
                                FilledIconToggleButton(
                                    checked = t == tab,
                                    onCheckedChange = { onSelect(t) },
                                    shapes = IconButtonDefaults.toggleableShapes(),
                                    colors = IconButtonDefaults.filledIconToggleButtonColors(
                                        containerColor = androidx.compose.ui.graphics.Color.Transparent,
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        checkedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        checkedContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    ),
                                ) { TabIcon(t, t == tab, badge = false) }
                                TabBadge(t, Modifier.align(Alignment.TopEnd).offset(x = (-4).dp, y = 4.dp))
                            }
                        }
                    }
                }
                Box(Modifier.layoutId("fab")) { androidx.compose.animation.AnimatedVisibility(
                    visible = !chromeless,
                    enter = scaleIn(motion.defaultSpatialSpec()) + fadeIn(motion.defaultEffectsSpec()),
                    exit = androidx.compose.animation.scaleOut(motion.defaultSpatialSpec()) + fadeOut(motion.fastEffectsSpec()),
                ) {
                    val compose = com.grabsterstudios.materialx.ui.compose.LocalCompose.current
                    androidx.compose.material3.FloatingActionButton(
                        onClick = onCompose,
                        modifier = Modifier.onGloballyPositioned { compose.fabCenter = it.boundsInWindow().center },
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ) { Icon(Icons.Filled.Edit, "Post") }
                } }
            },
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(bottom = 12.dp).zIndex(1f),
        ) { measurables, constraints ->
            val loose = constraints.copy(minWidth = 0, minHeight = 0)
            val bar = measurables.first { it.layoutId == "bar" }.measure(loose)
            val barShown = barProgress.value > 0.02f
            val fab = measurables.first { it.layoutId == "fab" }.measure(loose)
            val w = constraints.maxWidth
            val margin = 16.dp.roundToPx()
            val gap = 8.dp.roundToPx()
            val fabX = w - margin - fab.width
            var barX = (w - bar.width) / 2
            if (fab.width > 0 && barX + bar.width > fabX - gap) barX = maxOf(margin, fabX - gap - bar.width)
            val h = maxOf(bar.height, fab.height)
            layout(w, h) {
                // Tucked away, it isn't placed at all, so it can't catch taps.
                if (barShown) bar.place(barX, (h - bar.height) / 2)
                fab.place(fabX, (h - fab.height) / 2)
            }
        }
    }
}

/** The current tab's back stack. Tab switches fade and scale through; pushes slide on the shared X axis. */
@Composable
private fun TabContent(tab: Tab, stacks: Map<Tab, NavBackStack<NavKey>>) {
    val holder = rememberSaveableStateHolder()
    val motion = MaterialTheme.motionScheme
    AnimatedContent(
        targetState = tab,
        transitionSpec = {
            (fadeIn(motion.defaultEffectsSpec()) + scaleIn(motion.defaultSpatialSpec(), initialScale = 0.96f)) togetherWith
                fadeOut(motion.fastEffectsSpec())
        },
        label = "tab",
    ) { t ->
        holder.SaveableStateProvider(t.name) {
            TabNavDisplay(stacks.getValue(t))
        }
    }
}

@Composable
private fun TabNavDisplay(stack: NavBackStack<NavKey>) {
    val container = LocalAppContainer.current
    val nav = LocalNavigator.current
    // Two columns from 840dp (the unfolded Fold is ~860dp wide); below that a split is too cramped.
    val widthDp = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp
    // One scene per list entry: the right column slides in and out without a scene change (D31).
    val saved by container.settings.splitFraction.collectAsState(0.5f)
    val scope = rememberCoroutineScope()
    val split = remember { SplitState(saved) { f -> scope.launch { container.settings.setSplitFraction(f) } } }
    LaunchedEffect(saved) { split.fraction = saved }
    val listDetail = remember(widthDp >= 840) { TwoPaneStrategy<NavKey>(enabled = widthDp >= 840, split = split) }
    val twoPane = widthDp >= 840
    // The post open on the right (if it came from the list) is highlighted in the list.
    val selectedPost = if (twoPane) stack.lastOrNull { it is PostKey && it.inList }?.let { (it as PostKey).id } else null
    val listRole = if (twoPane) PaneRole.List else PaneRole.Single
    val detailRole = if (twoPane) PaneRole.Detail else PaneRole.Single
    @Composable fun Pane(role: PaneRole, content: @Composable () -> Unit) {
        CompositionLocalProvider(LocalPaneRole provides role, LocalSelectedPostId provides selectedPost) {
            // With nothing open on the right the list has the whole width: keep it at a readable measure.
            if (role == PaneRole.List) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    Box(Modifier.widthIn(max = 720.dp).fillMaxSize()) { content() }
                }
            } else content()
        }
    }
    // Opening a post on compact is a container transform (shared bounds), so the page fades
    // through instead of sliding; the detail stays on top while it shrinks back into its card.
    val postTransitions = NavDisplay.transitionSpec {
        fadeIn(androidx.compose.animation.core.tween(300, delayMillis = 60)) togetherWith
            fadeOut(androidx.compose.animation.core.tween(350, delayMillis = 150))
    } + NavDisplay.popTransitionSpec {
        (fadeIn(androidx.compose.animation.core.tween(250)) togetherWith fadeOut(androidx.compose.animation.core.tween(300, delayMillis = 100)))
            .apply { targetContentZIndex = -1f }
    }
    val motion = MaterialTheme.motionScheme
    // Profiles expand out of wherever they were opened from (the tapped avatar) and shrink back
    // into it; plain pages keep the shared-axis slide below.
    val expandScale = motion.defaultSpatialSpec<Float>()
    val profileTransitions = NavDisplay.transitionSpec {
        (scaleIn(expandScale, initialScale = 0.2f, transformOrigin = com.grabsterstudios.materialx.ui.nav.ProfileOrigin.pivot) +
            fadeIn(motion.fastEffectsSpec())) togetherWith fadeOut(motion.defaultEffectsSpec())
    } + NavDisplay.popTransitionSpec {
        (fadeIn(motion.fastEffectsSpec()) togetherWith
            (androidx.compose.animation.scaleOut(expandScale, targetScale = 0.2f, transformOrigin = com.grabsterstudios.materialx.ui.nav.ProfileOrigin.pivot) +
                fadeOut(motion.defaultEffectsSpec())))
            .apply { targetContentZIndex = -1f }
    }
    val offset = motion.defaultSpatialSpec<IntOffset>()
    val fadeSpec = motion.defaultEffectsSpec<Float>()
    val push = slideInHorizontally(offset) { it / 3 } + fadeIn(fadeSpec) togetherWith slideOutHorizontally(offset) { -it / 6 } + fadeOut(fadeSpec)
    val pop = slideInHorizontally(offset) { -it / 6 } + fadeIn(fadeSpec) togetherWith slideOutHorizontally(offset) { it / 3 } + fadeOut(fadeSpec)

    NavDisplay(
        backStack = stack,
        onBack = { if (stack.size > 1) stack.removeAt(stack.lastIndex) },
        entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator(), rememberViewModelStoreNavEntryDecorator()),
        sceneStrategies = listOf(listDetail),
        transitionSpec = { push },
        popTransitionSpec = { pop },
        predictivePopTransitionSpec = { edge -> predictivePop(edge) },
        entryProvider = entryProvider {
            // On wide screens Home's second column is the deck until a post or profile takes its place.
            entry<HomeKey>(metadata = TwoPaneStrategy.list()) { Pane(listRole) { HomeScreen() } }
            entry<SearchKey>(metadata = TwoPaneStrategy.list()) { Pane(listRole) { SearchScreen(it.query, isRoot = it.query == null) } }
            entry<NotificationsKey>(metadata = TwoPaneStrategy.list()) { Pane(listRole) { NotificationsScreen() } }
            entry<PostKey>(metadata = TwoPaneStrategy.detail() + postTransitions) {
                Pane(detailRole) { PostDetailScreen(it.id, heroVisible = !(twoPane && it.inList)) }
            }
            entry<ProfileKey>(metadata = TwoPaneStrategy.detail() + profileTransitions) { Pane(detailRole) { ProfileScreen(it.handle) } }
            entry<BookmarksKey>(metadata = TwoPaneStrategy.list()) { Pane(listRole) { BookmarksScreen() } }
            entry<com.grabsterstudios.materialx.ui.nav.EditProfileKey> { com.grabsterstudios.materialx.ui.profile.EditProfileScreen() }
            // A list in its own right: a profile tapped from it opens beside it.
            entry<com.grabsterstudios.materialx.ui.nav.FollowListKey>(metadata = TwoPaneStrategy.list()) {
                Pane(listRole) {
                    com.grabsterstudios.materialx.ui.profile.FollowListScreen(
                        it.userId, it.handle, com.grabsterstudios.materialx.network.XRepository.FollowKind.valueOf(it.kind),
                    )
                }
            }
            entry<WebKey> { WebScreen(it) }
            entry<AdBlockKey> { AdBlockSettingsScreen(onBack = nav::back) }
            entry<AppSettingsKey> { AppSettingsScreen(onOpen = nav::open, onBack = nav::back) }
            entry<NavBarSettingsKey> { NavBarSettingsScreen(onBack = nav::back) }
            entry<com.grabsterstudios.materialx.ui.nav.LicensesKey> { com.grabsterstudios.materialx.ui.settings.LicensesScreen(onBack = nav::back) }
            entry<SelfProfileKey>(metadata = TwoPaneStrategy.list()) {
                val me by container.viewer.collectAsState()
                Pane(listRole) { me?.let { ProfileScreen(it.handle, isRoot = stack.firstOrNull() == SelfProfileKey) } ?: CenteredLoading() }
            }
            entry<ListsKey> {
                val me by container.viewer.collectAsState()
                me?.let { WebScreen(WebKey("https://x.com/${it.handle}/lists", "Lists", root = stack.firstOrNull() == ListsKey)) } ?: CenteredLoading()
            }
            entry<CommunitiesKey>(metadata = TwoPaneStrategy.list()) {
                Pane(listRole) { CommunitiesScreen(isRoot = stack.firstOrNull() == CommunitiesKey) }
            }
            entry<CommunityKey>(metadata = TwoPaneStrategy.detail()) { Pane(detailRole) { CommunityScreen(it.id) } }
            entry<AppearanceKey> {
                val theme by container.settings.theme.collectAsState(ThemeSettings())
                val scope = rememberCoroutineScope()
                ThemeSettingsScreen(theme, onChange = { f -> scope.launch { container.settings.updateTheme(f) } }, onBack = nav::back)
            }
        },
    )
}

/**
 * Predictive back (M3): the page being left shrinks toward the swipe edge and stays fully opaque
 * while the gesture is in progress, with the previous page waiting underneath. It only fades in the
 * last stretch, i.e. once the gesture commits. Every part shares one duration so seeking by gesture
 * progress moves them together (mixing springs of different lengths made the page vanish early).
 */
private fun androidx.compose.animation.AnimatedContentTransitionScope<*>.predictivePop(edge: Int): androidx.compose.animation.ContentTransform {
    val d = 450
    val towardEdge = if (edge == androidx.navigationevent.NavigationEvent.EDGE_RIGHT) -1 else 1
    val enter = slideInHorizontally(androidx.compose.animation.core.tween(d)) { -it / 10 }
    val exit = androidx.compose.animation.scaleOut(androidx.compose.animation.core.tween(d), targetScale = 0.88f) +
        slideOutHorizontally(androidx.compose.animation.core.tween(d)) { towardEdge * it / 12 } +
        fadeOut(androidx.compose.animation.core.tween(d / 4, delayMillis = d * 3 / 4))
    return (enter togetherWith exit).apply { targetContentZIndex = -1f }
}

@Composable
private fun CenteredLoading() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { androidx.compose.material3.LoadingIndicator() }
}

/** App settings pages: shown full-screen on the cover screen. */
private fun isSettingsKey(k: NavKey) = k is AppSettingsKey || k is AppearanceKey || k is NavBarSettingsKey || k is AdBlockKey ||
    k is com.grabsterstudios.materialx.ui.nav.LicensesKey ||
    (k is WebKey && !k.root && k.url.startsWith(com.grabsterstudios.materialx.ui.settings.X_SETTINGS_URL))

/** Keys whose screens sit in the list column of the two-pane layout. */
private fun isListKey(k: NavKey) = k is HomeKey || k is SearchKey || k is NotificationsKey || k is BookmarksKey || k is SelfProfileKey ||
    k is CommunitiesKey || k is com.grabsterstudios.materialx.ui.nav.FollowListKey
