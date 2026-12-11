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
import androidx.compose.ui.layout.onSizeChanged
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

/**
 * The compact bottom navigation bar: one surface-container band with a little air above the
 * items. Shared with the Navigation bar settings preview, so the preview is the real thing.
 */
@Composable
fun BottomNavBar(tabs: List<Tab>, selected: Tab?, onSelect: (Tab) -> Unit, modifier: Modifier = Modifier, preview: Boolean = false) {
    // A little air above the items so the bar doesn't feel pressed against the list.
    Column(modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer)) {
        Spacer(Modifier.size(8.dp))
        androidx.compose.material3.ShortNavigationBar(
            containerColor = androidx.compose.ui.graphics.Color.Transparent,
            // The preview sits mid-page, so it leaves out the system navigation bar's inset.
            windowInsets = if (preview) androidx.compose.foundation.layout.WindowInsets(0) else androidx.compose.material3.ShortNavigationBarDefaults.windowInsets,
        ) {
            tabs.forEach { t ->
                androidx.compose.material3.ShortNavigationBarItem(
                    selected = t == selected,
                    onClick = { onSelect(t) },
                    icon = { TabIcon(t, t == selected, badge = !preview) },
                    label = { Text(t.label, maxLines = 1) },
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
    // The compose button comes back whenever the screen changes (it only tucks away while scrolling).
    LaunchedEffect(tab, stacks.getValue(tab).size) { barVisible = true }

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
    val onCompose = { compose.openFrom(compose.fabBounds) }

    // Tab badge: X's unread count, minus what was already there when the tab was last opened.
    val unread by container.unreadNotifications.collectAsState()
    var dismissed by rememberSaveable { mutableStateOf(0) }
    LaunchedEffect(tab, unread) { if (tab == Tab.Notifications || unread < dismissed) dismissed = unread }
    // Plus the ones marked unread in the app: they stay counted until opened or marked read.
    val localUnread by container.localUnread.collectAsState()
    val badge = (unread - dismissed).coerceAtLeast(0) + localUnread.size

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
            when {
                key is NotificationsKey -> if (Tab.Notifications in tabs) selectTab(Tab.Notifications)
                key is com.grabsterstudios.materialx.ui.nav.HomeKey -> if (Tab.Home in tabs) selectTab(Tab.Home)
                else -> navigator.open(key)
            }
        }
    }

    // Last in the chain: back on the first tab's own page leaves the app. Leaving this way is a
    // fresh start, so every other tab goes back to its first page before the app steps aside
    // (Home itself is already there). Home or Recents still resume exactly where you were.
    val activity = context as? android.app.Activity
    BackHandler(!drawer.isOpen && stack.size == 1 && tab == tabs.first()) {
        stacks.forEach { (_, s) -> while (s.size > 1) s.removeAt(s.lastIndex) }
        barVisible = true
        activity?.moveTaskToBack(true)
    }
    BackHandler(!drawer.isOpen && stack.size == 1 && tab != tabs.first()) { selected = tabs.first() }
    BackHandler(!drawer.isOpen && stack.size > 1) { stack.removeAt(stack.lastIndex) }
    // The open drawer closes first, even over a page with its own Back handling (NavDisplay's pop,
    // the two-column detail): overlay priority wins over those whatever the registration order.
    com.grabsterstudios.materialx.ui.common.GestureBackHandler(
        enabled = drawer.isOpen,
        onProgress = {}, onCancel = {},
        onBack = { scope.launch { drawer.close() } },
        overlay = true,
    )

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
    val slopSheet = remember { com.grabsterstudios.materialx.ui.slop.SlopSheetState() }
    // Problem reports: the shell tells the report what's on screen.
    val report = remember { com.grabsterstudios.materialx.ui.report.ReportController() }
    val viewerNow by container.viewer.collectAsState()
    report.ownHandle = viewerNow?.handle
    report.current = { currentTab.value.name to stacks.getValue(currentTab.value).toList() }
    com.grabsterstudios.materialx.ui.report.CurrentScreen.route = "${tab.name}: " + (stack.lastOrNull()?.let { it::class.simpleName } ?: "")
    val rootView = androidx.compose.ui.platform.LocalView.current
    fun startReport(subject: com.grabsterstudios.materialx.model.Post? = null) {
        scope.launch {
            if (drawer.isOpen) { drawer.close(); kotlinx.coroutines.delay(150) }
            kotlinx.coroutines.delay(120) // let menus and sheets finish closing
            report.capture(rootView, subject)
            navigator.open(com.grabsterstudios.materialx.ui.nav.ReportKey)
        }
    }
    report.start = { startReport(it) }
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
            com.grabsterstudios.materialx.ui.slop.LocalSlopSheet provides slopSheet,
            com.grabsterstudios.materialx.ui.report.LocalReport provides report,
        ) {
            ModalNavigationDrawer(
                drawerContent = {
                    AppDrawer(
                        onOpen = { key -> scope.launch { drawer.close() }; navigator.open(key) },
                        onLogout = { scope.launch { drawer.close() }; onLogout() },
                        onAddAccount = { scope.launch { drawer.close() }; onAddAccount() },
                        onReport = { startReport() },
                    )
                },
                drawerState = drawer,
                gesturesEnabled = drawer.isOpen || (tab == tabs.first() && stack.size == 1),
            ) {
                BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
                    val wide = maxWidth >= 600.dp
                    CompositionLocalProvider(
                        LocalWideShell provides wide,
                        com.grabsterstudios.materialx.ui.common.LocalDrawerOpen provides (drawer.isOpen || drawer.targetValue == DrawerValue.Open),
                    ) {
                        if (wide) WideLayout(tab, tabs, stacks, ::selectTab, onCompose, onAvatar = navigator::openDrawer)
                        else CompactLayout(tab, tabs, stacks, barVisible, hideOnScroll, ::selectTab, onCompose)
                    }
                    SnackbarHost(
                        snackbar,
                        Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = if (wide) 8.dp else 144.dp),
                    )
                }
            }
            MediaViewer(viewerState)
            com.grabsterstudios.materialx.ui.compose.ComposeSheet(compose)
            com.grabsterstudios.materialx.ui.slop.SlopSheetHost(slopSheet)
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
                        modifier = Modifier.onGloballyPositioned { compose.fabBounds = it.boundsInWindow() },
                        containerColor = com.grabsterstudios.materialx.designsystem.LocalBrandInk.current?.fab ?: MaterialTheme.colorScheme.primaryContainer,
                        contentColor = com.grabsterstudios.materialx.designsystem.LocalBrandInk.current?.onFab ?: MaterialTheme.colorScheme.onPrimaryContainer,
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
    // Chat may hide the bar inside a conversation, but only while Chat is what's on screen.
    val top = stacks.getValue(tab).lastOrNull()
    val chromeless = (top != null && isSettingsKey(top)) ||
        (top is WebKey && top.root && com.grabsterstudios.materialx.ui.nav.LocalChromeHost.current.hidden)
    val shared = LocalSharedTransition.current
    val motion = MaterialTheme.motionScheme
    val density = androidx.compose.ui.platform.LocalDensity.current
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
            androidx.compose.animation.AnimatedVisibility(
                visible = !chromeless && barVisible,
                enter = scaleIn(motion.defaultSpatialSpec(), initialScale = 0.4f) + fadeIn(motion.defaultEffectsSpec()),
                exit = androidx.compose.animation.scaleOut(motion.fastSpatialSpec(), targetScale = 0.4f) + fadeOut(motion.fastEffectsSpec()),
            ) {
                val compose = com.grabsterstudios.materialx.ui.compose.LocalCompose.current
                androidx.compose.material3.FloatingActionButton(
                    onClick = onCompose,
                    modifier = Modifier.padding(end = 16.dp, bottom = 16.dp)
                        .onGloballyPositioned { compose.fabBounds = it.boundsInWindow() },
                    containerColor = com.grabsterstudios.materialx.designsystem.LocalBrandInk.current?.fab ?: MaterialTheme.colorScheme.primaryContainer,
                    contentColor = com.grabsterstudios.materialx.designsystem.LocalBrandInk.current?.onFab ?: MaterialTheme.colorScheme.onPrimaryContainer,
                ) { Icon(Icons.Filled.Edit, "Post") }
            }
            androidx.compose.animation.AnimatedVisibility(
                visible = !chromeless,
                enter = androidx.compose.animation.slideInVertically(motion.defaultSpatialSpec()) { it } + fadeIn(motion.defaultEffectsSpec()),
                exit = androidx.compose.animation.slideOutVertically(motion.fastSpatialSpec()) { it } + fadeOut(motion.fastEffectsSpec()),
            ) {
                BottomNavBar(tabs, tab, onSelect, Modifier.onSizeChanged { barHeight = with(density) { it.height.toDp() } })
            }
        }
    }
}

/** Room for the compose button (56dp + its 16dp margin + a little air) above the navigation bar. */
private val CompactFabClearance = 88.dp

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
    // Opening a post on compact: the card flies into the page's hero (shared bounds, see
    // sharedPost) while the page fades in over the list, which stays fully drawn underneath.
    // Back: the page fades off the list while the hero lands back in its card.
    // Timed fades: the effects springs finish in a couple of frames, which made the page blink out.
    val postFadeIn = androidx.compose.animation.core.tween<Float>(250, easing = androidx.compose.animation.core.LinearOutSlowInEasing)
    val postFadeOut = androidx.compose.animation.core.tween<Float>(com.grabsterstudios.materialx.ui.common.BACK_EXIT_MS, easing = androidx.compose.animation.core.FastOutLinearInEasing)
    val postTransitions = NavDisplay.transitionSpec {
        fadeIn(postFadeIn) togetherWith androidx.compose.animation.ExitTransition.KeepUntilTransitionsFinished
    } + NavDisplay.popTransitionSpec {
        (androidx.compose.animation.EnterTransition.None togetherWith fadeOut(postFadeOut))
            .apply { targetContentZIndex = -1f }
    } + NavDisplay.predictivePopTransitionSpec {
        // The gesture seeks the shared-bounds shrink back into the card, so the page itself only
        // cross-fades, late, on the same timeline (no extra slide fighting the container transform).
        (fadeIn(androidx.compose.animation.core.tween(PREDICTIVE_MS)) togetherWith
            fadeOut(androidx.compose.animation.core.tween(PREDICTIVE_MS / 3, delayMillis = PREDICTIVE_MS * 2 / 3)))
            .apply { targetContentZIndex = -1f }
    }
    val motion = MaterialTheme.motionScheme
    // Profiles expand out of wherever they were opened from (the tapped avatar) and shrink back
    // into it; plain pages keep the shared-axis slide below.
    // Only a tapped avatar has somewhere to expand from; names, mentions and the drawer open the
    // profile with the ordinary page slide. The list underneath stays fully drawn (no crossfade
    // with a half-transparent profile), and on the way back the profile's content is gone within
    // the first stretch while its avatar flies home.
    val expandScale = motion.defaultSpatialSpec<Float>()
    val pageOffset = motion.defaultSpatialSpec<IntOffset>()
    // Page fades are timed: the effects springs settle in two or three frames, so pages blinked
    // out instead of sliding and fading (the "janky back").
    val pageFade = androidx.compose.animation.core.tween<Float>(PAGE_FADE_MS)
    val fromAvatar = { com.grabsterstudios.materialx.ui.nav.ProfileOrigin.avatarId != null }
    val profileTransitions = NavDisplay.transitionSpec {
        if (!fromAvatar()) slideInHorizontally(pageOffset) { it / 3 } + fadeIn(pageFade) togetherWith slideOutHorizontally(pageOffset) { -it / 6 } + fadeOut(pageFade)
        else (scaleIn(expandScale, initialScale = 0.2f, transformOrigin = com.grabsterstudios.materialx.ui.nav.ProfileOrigin.pivot) +
            fadeIn(androidx.compose.animation.core.tween(120))) togetherWith androidx.compose.animation.ExitTransition.KeepUntilTransitionsFinished
    } + NavDisplay.popTransitionSpec {
        // The leaving page stays on top while it slides and fades (with the page underneath on top
        // it vanished in a frame).
        if (!fromAvatar()) (slideInHorizontally(pageOffset) { -it / 6 } + fadeIn(pageFade) togetherWith slideOutHorizontally(pageOffset) { it / 3 } + fadeOut(pageFade)).apply { targetContentZIndex = -1f }
        // From an avatar: the profile shrinks toward it and fades on one timed curve while the
        // avatar flies home (a spring scale to 0.2 left the page gone in a frame).
        else (androidx.compose.animation.EnterTransition.None togetherWith
            (androidx.compose.animation.scaleOut(androidx.compose.animation.core.tween(PAGE_FADE_MS), targetScale = 0.8f, transformOrigin = com.grabsterstudios.materialx.ui.nav.ProfileOrigin.pivot) +
                fadeOut(androidx.compose.animation.core.tween(PAGE_FADE_MS))))
            .apply { targetContentZIndex = -1f }
    } + NavDisplay.predictivePopTransitionSpec {
        // Following the gesture, the profile shrinks back toward the avatar it came from, on one
        // timeline so seeking keeps every part together; it fades only in the last stretch.
        (fadeIn(androidx.compose.animation.core.tween(PREDICTIVE_MS)) togetherWith
            (androidx.compose.animation.scaleOut(androidx.compose.animation.core.tween(PREDICTIVE_MS), targetScale = 0.2f, transformOrigin = com.grabsterstudios.materialx.ui.nav.ProfileOrigin.pivot) +
                fadeOut(androidx.compose.animation.core.tween(PREDICTIVE_MS / 3, delayMillis = PREDICTIVE_MS * 2 / 3))))
            .apply { targetContentZIndex = -1f }
    }
    val offset = motion.defaultSpatialSpec<IntOffset>()
    val fadeSpec = androidx.compose.animation.core.tween<Float>(PAGE_FADE_MS)
    val push = slideInHorizontally(offset) { it / 3 } + fadeIn(fadeSpec) togetherWith slideOutHorizontally(offset) { -it / 6 } + fadeOut(fadeSpec)
    val pop = (slideInHorizontally(offset) { -it / 6 } + fadeIn(fadeSpec) togetherWith slideOutHorizontally(offset) { it / 3 } + fadeOut(fadeSpec))
        .apply { targetContentZIndex = -1f }

    // Which post's card and page morph into each other right now: the post being opened, or the
    // one being closed. Other cards with the same post (it can be in Home and on a profile at
    // once) stay put instead of flying between pages.
    val previousTop = remember { arrayOfNulls<NavKey>(1) }
    val morphing = remember { arrayOfNulls<String>(1) }
    val top = stack.lastOrNull()
    if (top !== previousTop[0]) {
        val prev = previousTop[0]
        val popped = prev != null && prev !in stack
        morphing[0] = when {
            popped && prev is PostKey -> prev.id
            top is PostKey -> top.id
            else -> null
        }
        previousTop[0] = top
    }

    CompositionLocalProvider(com.grabsterstudios.materialx.ui.nav.LocalMorphingPost provides morphing[0]) {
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
                Pane(detailRole) {
                    com.grabsterstudios.materialx.ui.common.PredictiveBackPage(!twoPane && stack.size > 1, nav::back) {
                        PostDetailScreen(it.id, heroVisible = !(twoPane && it.inList))
                    }
                }
            }
            entry<ProfileKey>(metadata = TwoPaneStrategy.detail() + profileTransitions) {
                Pane(detailRole) { com.grabsterstudios.materialx.ui.common.PredictiveBackPage(!twoPane && stack.size > 1, nav::back) { ProfileScreen(it.handle) } }
            }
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
            entry<com.grabsterstudios.materialx.ui.nav.ReportKey> { com.grabsterstudios.materialx.ui.report.ReportScreen(onBack = nav::back) }
            entry<com.grabsterstudios.materialx.ui.nav.ZeroSlopKey> { com.grabsterstudios.materialx.ui.settings.ZeroSlopSettingsScreen(onBack = nav::back) }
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
}

/**
 * Predictive back (M3): the page being left shrinks toward the swipe edge and stays fully opaque
 * while the gesture is in progress, with the previous page waiting underneath. It only fades in the
 * last stretch, i.e. once the gesture commits. Every part shares one duration so seeking by gesture
 * progress moves them together (mixing springs of different lengths made the page vanish early).
 */
private fun androidx.compose.animation.AnimatedContentTransitionScope<*>.predictivePop(edge: Int): androidx.compose.animation.ContentTransform {
    val d = PREDICTIVE_MS
    val towardEdge = if (edge == androidx.navigationevent.NavigationEvent.EDGE_RIGHT) -1 else 1
    val enter = slideInHorizontally(androidx.compose.animation.core.tween(d)) { -it / 10 }
    val exit = androidx.compose.animation.scaleOut(androidx.compose.animation.core.tween(d), targetScale = 0.88f) +
        slideOutHorizontally(androidx.compose.animation.core.tween(d)) { towardEdge * it / 12 } +
        fadeOut(androidx.compose.animation.core.tween(d / 4, delayMillis = d * 3 / 4))
    return (enter togetherWith exit).apply { targetContentZIndex = -1f }
}

/** One timeline for every predictive-back animation, so gesture seeking moves all parts together. */
private const val PREDICTIVE_MS = 450

/** Cross-fade of pages sliding in and out. */
private const val PAGE_FADE_MS = 220

@Composable
private fun CenteredLoading() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { androidx.compose.material3.LoadingIndicator() }
}

/** App settings pages: shown full-screen on the cover screen. */
private fun isSettingsKey(k: NavKey) = k is AppSettingsKey || k is AppearanceKey || k is NavBarSettingsKey || k is AdBlockKey ||
    k is com.grabsterstudios.materialx.ui.nav.LicensesKey || k is com.grabsterstudios.materialx.ui.nav.ZeroSlopKey ||
    k is com.grabsterstudios.materialx.ui.nav.ReportKey ||
    (k is WebKey && !k.root && k.url.startsWith(com.grabsterstudios.materialx.ui.settings.X_SETTINGS_URL))

/** Keys whose screens sit in the list column of the two-pane layout. */
private fun isListKey(k: NavKey) = k is HomeKey || k is SearchKey || k is NotificationsKey || k is BookmarksKey || k is SelfProfileKey ||
    k is CommunitiesKey || k is com.grabsterstudios.materialx.ui.nav.FollowListKey
