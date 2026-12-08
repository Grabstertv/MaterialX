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
import androidx.compose.material3.adaptive.navigation3.ListDetailSceneStrategy
import androidx.compose.material3.adaptive.navigation3.rememberListDetailSceneStrategy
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
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.size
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
import com.grabsterstudios.materialx.ui.home.HomeSideDeck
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

/** True when the window is wide enough for the multi-column deck (unfolded Fold, tablets). */
val LocalDeckLayout = compositionLocalOf { false }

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
                st.add(key); barVisible = true
            }
            override fun back() { stacks.getValue(currentTab.value).let { if (it.size > 1) it.removeAt(it.lastIndex) } }
            override fun openDrawer() { scope.launch { drawer.open() } }
            override fun showMessage(text: String) { scope.launch { snackbar.currentSnackbarData?.dismiss(); snackbar.showSnackbar(text) } }
        }
    }
    val onCompose = { navigator.showMessage("Compose arrives in Phase 6") }

    fun selectTab(t: Tab) {
        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        barVisible = true
        if (t != tab) { selected = t; return }
        val s = stacks.getValue(t)
        if (s.size > 1) while (s.size > 1) s.removeAt(s.lastIndex) else reselect.tryEmit(t)
    }

    BackHandler(drawer.isOpen) { scope.launch { drawer.close() } }
    BackHandler(!drawer.isOpen && stack.size == 1 && tab != tabs.first()) { selected = tabs.first() }

    val hideOnScroll = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < -6f) barVisible = false else if (available.y > 6f) barVisible = true
                return Offset.Zero
            }
        }
    }

    SharedTransitionLayout {
        CompositionLocalProvider(
            LocalSharedTransition provides this,
            LocalMediaViewer provides viewerState,
            LocalNavigator provides navigator,
            LocalTabReselect provides reselect,
            LocalRootViewModelOwner provides rootOwner,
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
                    CompositionLocalProvider(LocalDeckLayout provides (maxWidth >= 720.dp)) {
                        if (wide) WideLayout(tab, tabs, stacks, ::selectTab, onCompose)
                        else CompactLayout(tab, tabs, stacks, barVisible, hideOnScroll, ::selectTab, onCompose)
                    }
                    SnackbarHost(
                        snackbar,
                        Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = if (wide) 8.dp else 96.dp),
                    )
                }
            }
            MediaViewer(viewerState)
        }
    }
}

@Composable
private fun WideLayout(tab: Tab, tabs: List<Tab>, stacks: Map<Tab, NavBackStack<NavKey>>, onSelect: (Tab) -> Unit, onCompose: () -> Unit) {
    val rail = rememberWideNavigationRailState(WideNavigationRailValue.Collapsed)
    val scope = rememberCoroutineScope()
    val expanded = rail.targetValue == WideNavigationRailValue.Expanded
    Row(Modifier.fillMaxSize()) {
        WideNavigationRail(
            state = rail,
            header = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    IconButton(onClick = { scope.launch { rail.toggle() } }, shapes = IconButtonDefaults.shapes()) {
                        Icon(if (expanded) Icons.AutoMirrored.Filled.MenuOpen else Icons.Filled.Menu, "Toggle labels")
                    }
                    ExtendedFloatingActionButton(
                        onClick = onCompose, expanded = expanded,
                        icon = { Icon(Icons.Filled.Edit, "Post") }, text = { Text("Post") },
                    )
                }
            },
        ) {
            tabs.forEach { t ->
                WideNavigationRailItem(
                    selected = t == tab,
                    onClick = { onSelect(t) },
                    icon = { Icon(if (t == tab) t.selectedIcon else t.icon, t.label) },
                    label = { Text(t.label) },
                    railExpanded = expanded,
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
    Box(Modifier.fillMaxSize().nestedScroll(hideOnScroll)) {
        // Lists scroll underneath the floating toolbar, so they pad by its footprint.
        CompositionLocalProvider(LocalBottomInset provides navBar + FloatingToolbarDefaults.ContainerSize + 24.dp) {
            TabContent(tab, stacks)
        }
        HorizontalFloatingToolbar(
            expanded = barVisible,
            floatingActionButton = {
                FloatingToolbarDefaults.VibrantFloatingActionButton(onClick = onCompose) { Icon(Icons.Filled.Edit, "Post") }
            },
            colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors(),
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 12.dp).zIndex(1f),
        ) {
            tabs.forEach { t ->
                FilledIconToggleButton(
                    checked = t == tab,
                    onCheckedChange = { onSelect(t) },
                    shapes = IconButtonDefaults.toggleableShapes(),
                    colors = IconButtonDefaults.filledIconToggleButtonColors(
                        containerColor = androidx.compose.ui.graphics.Color.Transparent,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        checkedContainerColor = MaterialTheme.colorScheme.primary,
                        checkedContentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) { Icon(if (t == tab) t.selectedIcon else t.icon, t.label) }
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
    val base = androidx.compose.material3.adaptive.layout.calculatePaneScaffoldDirective(androidx.compose.material3.adaptive.currentWindowAdaptiveInfo())
    val directive = remember(base, widthDp) {
        base.copy(maxHorizontalPartitions = if (widthDp >= 840) 2 else 1, horizontalPartitionSpacerSize = 0.dp)
    }
    val listDetail = rememberListDetailSceneStrategy<NavKey>(directive = directive)
    val twoPane = widthDp >= 840
    // The post open on the right (if it came from the list) is highlighted in the list.
    val selectedPost = if (twoPane) stack.lastOrNull { it is PostKey && it.inList }?.let { (it as PostKey).id } else null
    val listRole = if (twoPane) PaneRole.List else PaneRole.Single
    val detailRole = if (twoPane) PaneRole.Detail else PaneRole.Single
    @Composable fun Pane(role: PaneRole, content: @Composable () -> Unit) {
        CompositionLocalProvider(LocalPaneRole provides role, LocalSelectedPostId provides selectedPost, content = content)
    }
    val placeholder: @Composable androidx.compose.material3.adaptive.layout.ThreePaneScaffoldScope.() -> Unit = { DetailPlaceholder() }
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
            entry<HomeKey>(metadata = ListDetailSceneStrategy.listPane(detailPlaceholder = { Pane(detailRole) { HomeSideDeck() } })) { Pane(listRole) { HomeScreen() } }
            entry<SearchKey>(metadata = ListDetailSceneStrategy.listPane(detailPlaceholder = placeholder)) { Pane(listRole) { SearchScreen(it.query, isRoot = it.query == null) } }
            entry<NotificationsKey>(metadata = ListDetailSceneStrategy.listPane(detailPlaceholder = placeholder)) { Pane(listRole) { NotificationsScreen() } }
            entry<PostKey>(metadata = ListDetailSceneStrategy.detailPane() + postTransitions) {
                Pane(detailRole) { PostDetailScreen(it.id, heroVisible = !(twoPane && it.inList)) }
            }
            entry<ProfileKey>(metadata = ListDetailSceneStrategy.detailPane()) { Pane(detailRole) { ProfileScreen(it.handle) } }
            entry<BookmarksKey>(metadata = ListDetailSceneStrategy.listPane(detailPlaceholder = placeholder)) { Pane(listRole) { BookmarksScreen() } }
            entry<WebKey> { WebScreen(it) }
            entry<AdBlockKey> { AdBlockSettingsScreen(onBack = nav::back) }
            entry<AppSettingsKey> { AppSettingsScreen(onOpen = nav::open, onBack = nav::back) }
            entry<NavBarSettingsKey> { NavBarSettingsScreen(onBack = nav::back) }
            entry<SelfProfileKey>(metadata = ListDetailSceneStrategy.listPane(detailPlaceholder = placeholder)) {
                val me by container.viewer.collectAsState()
                Pane(listRole) { me?.let { ProfileScreen(it.handle, isRoot = stack.firstOrNull() == SelfProfileKey) } ?: CenteredLoading() }
            }
            entry<ListsKey> {
                val me by container.viewer.collectAsState()
                me?.let { WebScreen(WebKey("https://x.com/${it.handle}/lists", "Lists", root = stack.firstOrNull() == ListsKey)) } ?: CenteredLoading()
            }
            entry<CommunitiesKey>(metadata = ListDetailSceneStrategy.listPane(detailPlaceholder = placeholder)) {
                Pane(listRole) { CommunitiesScreen(isRoot = stack.firstOrNull() == CommunitiesKey) }
            }
            entry<CommunityKey>(metadata = ListDetailSceneStrategy.detailPane()) { Pane(detailRole) { CommunityScreen(it.id) } }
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

/** Keys whose screens sit in the list column of the two-pane layout. */
private fun isListKey(k: NavKey) = k is HomeKey || k is SearchKey || k is NotificationsKey || k is BookmarksKey || k is SelfProfileKey ||
    k is CommunitiesKey

/** An empty detail column: a gently spinning cookie shape instead of a blank pane. */
@Composable
private fun DetailPlaceholder() {
    val spin = androidx.compose.animation.core.rememberInfiniteTransition(label = "spin")
    val angle by spin.animateFloat(
        0f, 360f,
        androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween<Float>(16000, easing = androidx.compose.animation.core.LinearEasing)),
        label = "angle",
    )
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.padding(16.dp).size(112.dp)
                    .graphicsLayer { rotationZ = angle }
                    .clip(MaterialShapes.Cookie9Sided.toShape())
                    .background(MaterialTheme.colorScheme.primaryContainer),
            )
            Text("Pick something to open it here", style = MaterialTheme.typography.titleMediumEmphasized, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
