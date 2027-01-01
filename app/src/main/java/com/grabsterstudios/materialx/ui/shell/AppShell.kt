package com.grabsterstudios.materialx.ui.shell

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.mutableIntStateOf
import androidx.activity.compose.BackHandler
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.ViewModelStore
import androidx.compose.runtime.DisposableEffect
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.designsystem.Motion
import com.grabsterstudios.materialx.network.NotLoggedInException
import com.grabsterstudios.materialx.ui.media.MediaViewer
import com.grabsterstudios.materialx.ui.nav.HomeKey
import com.grabsterstudios.materialx.ui.nav.leavePage
import com.grabsterstudios.materialx.ui.nav.openPage
import com.grabsterstudios.materialx.ui.nav.KeyCursor
import com.grabsterstudios.materialx.ui.nav.SearchKey
import com.grabsterstudios.materialx.ui.nav.Shortcut
import com.grabsterstudios.materialx.ui.nav.LocalMediaViewer
import com.grabsterstudios.materialx.ui.nav.LocalNavigator
import com.grabsterstudios.materialx.ui.nav.LocalSharedTransition
import com.grabsterstudios.materialx.ui.nav.LocalTabReselect
import com.grabsterstudios.materialx.ui.nav.MediaViewerState
import com.grabsterstudios.materialx.ui.nav.Navigator
import com.grabsterstudios.materialx.ui.nav.NotificationsKey
import com.grabsterstudios.materialx.ui.nav.PostKey
import com.grabsterstudios.materialx.ui.nav.ProfileKey
import com.grabsterstudios.materialx.ui.nav.Tab
import com.grabsterstudios.materialx.ui.nav.WebKey
import com.grabsterstudios.materialx.ui.timeline.LocalRootViewModelOwner
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import android.app.Activity
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import com.grabsterstudios.materialx.data.send.SendEvent
import com.grabsterstudios.materialx.ui.common.BackgroundAccess
import com.grabsterstudios.materialx.ui.common.BackgroundAccessDialog
import com.grabsterstudios.materialx.ui.common.BackgroundAccessReason
import com.grabsterstudios.materialx.ui.common.GestureBackHandler
import com.grabsterstudios.materialx.ui.common.LocalDrawerOpen
import com.grabsterstudios.materialx.ui.compose.ComposeController
import com.grabsterstudios.materialx.ui.compose.ComposeSheet
import com.grabsterstudios.materialx.ui.compose.LocalCompose
import com.grabsterstudios.materialx.ui.compose.SendingPill
import com.grabsterstudios.materialx.ui.compose.openDraft
import com.grabsterstudios.materialx.ui.compose.scheduleLabel
import com.grabsterstudios.materialx.ui.nav.ChromeHost
import com.grabsterstudios.materialx.ui.nav.LocalChromeHost
import com.grabsterstudios.materialx.ui.nav.ProfileOrigin
import com.grabsterstudios.materialx.ui.nav.ReportKey
import com.grabsterstudios.materialx.ui.report.CurrentScreen
import com.grabsterstudios.materialx.ui.report.LocalReport
import com.grabsterstudios.materialx.ui.report.ReportController
import com.grabsterstudios.materialx.ui.slop.LocalSlopSheet
import com.grabsterstudios.materialx.ui.slop.SlopSheetHost
import com.grabsterstudios.materialx.data.SidebarItem
import com.grabsterstudios.materialx.ui.slop.SlopSheetState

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

    // The bar's destinations and the sidebar's come from settings, each with its own order; every
    // page keeps a stack so reordering or re-adding one later doesn't lose its place.
    val bar by container.settings.tabs.collectAsStateWithLifecycle(null)
    val side by container.settings.sidebar.collectAsStateWithLifecycle(null)
    // The same limit as the two columns in TabNavDisplay.
    val windowWidth = with(androidx.compose.ui.platform.LocalDensity.current) { androidx.compose.ui.platform.LocalWindowInfo.current.containerSize.width.toDp().value }
    val tabs = shellTabs(windowWidth >= 600, bar, side)
    // The open page can be one the bar doesn't show (the phone was folded on it, or it was just
    // switched off): it stays open with nothing marked, and back goes to the first one.
    var selected by rememberSaveable { mutableStateOf<Tab?>(null) }
    LaunchedEffect(bar != null && side != null) { if (bar != null && side != null && selected == null) selected = tabs.first() }
    val tab = selected ?: tabs.first()
    val currentTab = rememberUpdatedState(tab)
    val stacks: Map<Tab, NavBackStack<NavKey>> = Tab.entries.associateWith { rememberNavBackStack(it.root) }
    val stack = stacks.getValue(tab)
    val twoColumns = rememberUpdatedState(windowWidth >= 840)
    // The drawer is for the cover screen; a wide one has the sidebar. Unfolding puts it away.
    LaunchedEffect(windowWidth >= 600) { if (windowWidth >= 600 && drawer.isOpen) drawer.snapTo(DrawerValue.Closed) }
    var barVisible by remember { mutableStateOf(true) }
    // The compose button comes back whenever the screen changes (it only tucks away while scrolling).
    LaunchedEffect(tab, stacks.getValue(tab).size) { barVisible = true }

    LaunchedEffect(Unit) {
        // Opened without a connection: keep trying (5 s, then up to every minute) so the account
        // fills in once X is reachable again, instead of a spinner until the next launch.
        var wait = 5_000L
        while (true) {
            val r = runCatching { container.repo.viewer() }
            if (r.exceptionOrNull() !is java.io.IOException) {
                r.onSuccess { u ->
                    container.viewer.value = u
                    val a = container.accounts.state.value.active
                    if (u != null && a != null) container.accounts.updateProfile(a.id, u.name, u.handle, u.avatarUrl)
                }
            // X already ended this session: drop it here, but keep its offline posts for when it signs back in.
                .onFailure { e ->
                    if (e is NotLoggedInException) container.accounts.state.value.active?.id?.let { container.appScope.launch { container.signOut(it, expired = true) } }
                }
                break
            }
            kotlinx.coroutines.delay(wait)
            wait = (wait * 2).coerceAtMost(60_000L)
        }
    }
    LaunchedEffect(Unit) {
        container.interactions.errors.collect { e ->
            launch {
                val r = snackbar.showSnackbar(
                    e.text, actionLabel = e.retry?.let { "Retry" }, withDismissAction = e.retry != null,
                    duration = SnackbarDuration.Long,
                )
                if (r == SnackbarResult.ActionPerformed) e.retry?.invoke()
            }
        }
    }
    LaunchedEffect(stack.lastOrNull()) { if (stack.lastOrNull() is WebKey) barVisible = true }

    // Background access (D63): notifications and no battery limits, asked together once at
    // startup and again when a post is left for this phone to send. Also keeps the tab badge
    // fresh while the app is open, and opens whatever a tapped system notification points at.
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        if (BackgroundAccess.shouldAskAtStart(context)) {
            container.backgroundAccessAsk.value = BackgroundAccessReason.Startup
        }
    }
    container.backgroundAccessAsk.collectAsStateWithLifecycle().value?.let { reason ->
        BackgroundAccessDialog(reason) { container.backgroundAccessAsk.value = null }
    }
    LaunchedEffect(Unit) {
        while (true) {
            runCatching { container.notificationReads.check() }
            kotlinx.coroutines.delay(60_000)
        }
    }

    val navigator = remember {
        object : Navigator {
            override fun open(key: NavKey) {
                if (key is ProfileKey) ProfileOrigin.consume()
                stacks.getValue(currentTab.value).openPage(key, twoColumns.value); barVisible = true
            }
            override fun back() { stacks.getValue(currentTab.value).leavePage(twoColumns.value) }
            override fun openDrawer() { scope.launch { drawer.open() } }
            override fun showMessage(text: String, action: Pair<String, () -> Unit>?) {
                scope.launch {
                    snackbar.currentSnackbarData?.dismiss()
                    // With an action it waits longer, but still goes by itself (it used to stay until closed).
                    val result = snackbar.showSnackbar(
                        text, actionLabel = action?.first, withDismissAction = action != null,
                        duration = SnackbarDuration.Long,
                    )
                    if (result == SnackbarResult.ActionPerformed) action?.second?.invoke()
                }
            }
        }
    }
    val compose = remember { ComposeController() }
    val onCompose = { compose.openFrom(compose.fabBounds) }

    // Sending (D61): each part that goes out reaches open threads; the end says so, or that it
    // was kept as a failed draft.
    LaunchedEffect(Unit) {
        container.sender.events.collect { e ->
            when (e) {
                is SendEvent.Part -> container.createdPosts.tryEmit(e.post to e.replyTo)
                is SendEvent.Sent -> {
                    // An edit comes back as a new post: the old version goes from every list.
                    e.draft.editOf?.let { container.deletedPosts.value += it }
                    navigator.showMessage(
                    when { e.draft.editOf != null -> "Post updated"; e.draft.isThread -> "Thread posted"; e.draft.replyToId != null -> "Reply posted"; e.draft.quoteUrl != null -> "Quote posted"; else -> "Posted" } +
                        container.fromOther(e.draft.accountId),
                    action = e.first?.let { p -> "View" to { navigator.open(PostKey(p.id)) } },
                    )
                }
                is SendEvent.Scheduled -> navigator.showMessage(
                    "Scheduled for ${scheduleLabel(e.at)}${container.fromOther(e.draft.accountId)}. X will post it then.",
                )
                is SendEvent.Failed -> navigator.showMessage(
                    (if (e.draft.failure?.scheduledFor != null) "Couldn't schedule: " else "Couldn't post: ") + "${e.message}. Saved to Drafts.",
                    action = "Open" to { openDraft(container, compose, e.draft) },
                )
            }
        }
    }

    // Tab badge: exactly the ones not read yet, including those marked unread in the app (D98).
    val badge by container.notificationReads.count.collectAsStateWithLifecycle()

    // Reads the current tab through state, never a captured value: the modal rail can hold on to
    // an older copy of its item lambdas, and a stale "current tab" turned a switch back to Home
    // into a no-op re-tap.
    fun selectTab(t: Tab) {
        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        barVisible = true
        val before = currentTab.value
        selected = t
        if (t != before) return
        val s = stacks.getValue(t)
        if (s.size > 1) while (s.size > 1) s.removeAt(s.lastIndex) else reselect.tryEmit(t)
    }

    // Back, outermost first (inner handlers such as NavDisplay's predictive back, WebView history and
    // the media viewer win while they're enabled). The fallback always pops the current stack, so a
    // two-pane scene that reports no previous entries can't let back close the app mid-stack.
    // Rule: back closes the most recent layer: the right pane's top, then the right pane, then the list.
    LaunchedEffect(Unit) {
        container.deepLinks.collect { key ->
            @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
            container.deepLinks.resetReplayCache()
            when {
                key is NotificationsKey -> selectTab(Tab.Notifications)
                key is HomeKey -> selectTab(Tab.Home)
                else -> navigator.open(key)
            }
        }
    }

    // Last in the chain: back on the first tab's own page leaves the app. Leaving this way is a
    // fresh start, so every other tab goes back to its first page before the app steps aside
    // (Home itself is already there). Home or Recents still resume exactly where you were.
    val activity = context as? Activity
    BackHandler(!drawer.isOpen && stack.size == 1 && tab == tabs.first()) {
        stacks.forEach { (_, s) -> while (s.size > 1) s.removeAt(s.lastIndex) }
        barVisible = true
        activity?.moveTaskToBack(true)
    }
    BackHandler(!drawer.isOpen && stack.size == 1 && tab != tabs.first()) { selected = tabs.first() }
    BackHandler(!drawer.isOpen && stack.size > 1) { stack.removeAt(stack.lastIndex) }
    // The open drawer closes first, even over a page with its own Back handling (NavDisplay's pop,
    // the two-column detail): overlay priority wins over those whatever the registration order.
    GestureBackHandler(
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

    // Hardware keyboard shortcuts (D80).
    var shortcutHelp by remember { mutableStateOf(false) }
    var repostAsk by remember { mutableStateOf<com.grabsterstudios.materialx.model.Post?>(null) }
    val onShortcut = rememberUpdatedState<(Shortcut) -> Boolean> { s ->
        val page = stack.lastOrNull()
        // Something on top, or a web page: its keys are its own.
        if (compose.request != null || viewerState.isOpen || drawer.isOpen || page is WebKey || (page != null && isSettingsKey(page) && s.group == "Posts")) return@rememberUpdatedState false
        // The post under the ring, else the one whose page is open.
        fun onPost(act: (com.grabsterstudios.materialx.model.Post) -> Unit): Boolean {
            val p = KeyCursor.post() ?: (page as? PostKey)?.let { com.grabsterstudios.materialx.ui.post.PostCache[it.id] } ?: return false
            act(p); return true
        }
        when (s) {
            Shortcut.Next -> { scope.launch { KeyCursor.move(down = true) }; true }
            Shortcut.Previous -> { scope.launch { KeyCursor.move(down = false) }; true }
            Shortcut.Open -> KeyCursor.post()?.let { navigator.open(PostKey(it.id, inList = twoColumns.value)); true } ?: false
            Shortcut.Like -> onPost { container.interactions.toggleLike(it) }
            Shortcut.Bookmark -> onPost { container.interactions.toggleBookmark(it) }
            Shortcut.Reply -> onPost { compose.open(com.grabsterstudios.materialx.ui.compose.ComposeRequest(replyTo = it)) }
            Shortcut.Repost -> onPost { repostAsk = it }
            Shortcut.NewPost -> { onCompose(); true }
            Shortcut.Search -> { navigator.open(SearchKey("", edit = true)); true }
            Shortcut.Home -> { selectTab(Tab.Home); true }
            Shortcut.Explore -> { selectTab(Tab.Search); true }
            Shortcut.Notifications -> { selectTab(Tab.Notifications); true }
            Shortcut.Profile -> { selectTab(Tab.Profile); true }
            Shortcut.Help -> { shortcutHelp = true; true }
            Shortcut.Back -> false
        }
    }
    DisposableEffect(Unit) {
        val handler: (Shortcut) -> Boolean = { onShortcut.value(it) }
        KeyCursor.onShortcut = handler
        onDispose { if (KeyCursor.onShortcut === handler) KeyCursor.onShortcut = null; KeyCursor.postId = null }
    }
    if (shortcutHelp) ShortcutHelp { shortcutHelp = false }
    repostAsk?.let { p ->
        RepostChoice(
            reposted = container.interactions.stateOf(p).reposted,
            onRepost = { repostAsk = null; container.interactions.toggleRepost(p) },
            onQuote = { repostAsk = null; compose.open(com.grabsterstudios.materialx.ui.compose.ComposeRequest(quote = p)) },
            onDismiss = { repostAsk = null },
        )
    }

    val chromeHost = remember { ChromeHost() }
    val slopSheet = remember { SlopSheetState() }
    // Problem reports: the shell tells the report what's on screen.
    val report = remember { ReportController() }
    val viewerNow by container.viewer.collectAsStateWithLifecycle()
    report.ownHandle = viewerNow?.handle
    report.current = { currentTab.value.name to stacks.getValue(currentTab.value).toList() }
    CurrentScreen.route = "${tab.name}: " + (stack.lastOrNull()?.let { it::class.simpleName } ?: "")
    val rootView = LocalView.current
    fun startReport(subject: com.grabsterstudios.materialx.model.Post? = null) {
        scope.launch {
            if (drawer.isOpen) { drawer.close(); kotlinx.coroutines.delay(150) }
            kotlinx.coroutines.delay(120) // let menus and sheets finish closing
            report.capture(rootView, subject)
            navigator.open(ReportKey)
        }
    }
    report.start = { startReport(it) }
    SharedTransitionLayout {
        CompositionLocalProvider(
            LocalSharedTransition provides this,
            LocalMediaViewer provides viewerState,
            LocalNavigator provides navigator,
            com.grabsterstudios.materialx.ui.settings.LocalAddAccount provides onAddAccount,
            LocalTabReselect provides reselect,
            LocalRootViewModelOwner provides rootOwner,
            LocalNotificationBadge provides badge,
            LocalCompose provides compose,
            LocalChromeHost provides chromeHost,
            LocalSlopSheet provides slopSheet,
            LocalReport provides report,
        ) {
            ModalNavigationDrawer(
                drawerContent = {
                    AppDrawer(
                        // The drawer slides away first, then the page opens: building a page takes a
                        // long first frame, and the close animation ran out inside it, so the drawer
                        // just vanished for a frame.
                        onOpen = { key -> scope.launch { drawer.close(); navigator.open(key) } },
                        onLogout = { scope.launch { drawer.close() }; onLogout() },
                        onAddAccount = { scope.launch { drawer.close() }; onAddAccount() },
                        onReport = { startReport() },
                    )
                },
                drawerState = drawer,
                scrimColor = com.grabsterstudios.materialx.designsystem.scrimColor(),
                gesturesEnabled = drawer.isOpen || (windowWidth < 600 && tab == tabs.first() && stack.size == 1),
            ) {
                BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
                    val wide = maxWidth >= 600.dp
                    CompositionLocalProvider(
                        LocalWideShell provides wide,
                        LocalDrawerOpen provides (drawer.isOpen || drawer.targetValue == DrawerValue.Open),
                    ) {
                        if (wide) WideLayout(
                            tab, tabs, pinnedTabs(side), stacks, ::selectTab, onCompose, onOpen = navigator::open, permanent = windowWidth >= 1200,
                            onAddAccount = onAddAccount, onLogout = onLogout,
                        )
                        else CompactLayout(tab, tabs, stacks, barVisible, hideOnScroll, ::selectTab, onCompose)
                    }
                    // Messages, and under them the post being sent (D61), above the navigation.
                    Column(
                        Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = if (wide) 8.dp else 144.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        // Swipe a message away sideways.
                        SnackbarHost(snackbar) { data ->
                            com.grabsterstudios.materialx.designsystem.SwipeableSnackbar(data) { androidx.compose.material3.Snackbar(data) }
                        }
                        SendingPill()
                        // The Space playing (D72), above the navigation, on every page but its own.
                        com.grabsterstudios.materialx.ui.spaces.SpaceMiniPlayer(
                            onSpacePage = stack.lastOrNull() is com.grabsterstudios.materialx.ui.nav.SpaceKey,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            }
            MediaViewer(viewerState)
            ComposeSheet(compose)
            SlopSheetHost(slopSheet)
            com.grabsterstudios.materialx.ui.bookmarks.FolderPickerHost()
        }
    }
}

/** What the navigation shows: the sidebar's pages on a wide screen, the bar's on a phone. */
internal fun shellTabs(wide: Boolean, bar: List<Tab>?, side: List<SidebarItem>?): List<Tab> =
    if (wide && side != null) side.filter { it.on }.map { it.tab } else bar ?: Tab.DEFAULT_TABS

/** How many of a wide screen's pages, the first ones, always stay in view. */
internal fun pinnedTabs(side: List<SidebarItem>?): Int = side?.count { it.on && it.pinned } ?: Tab.DEFAULT_TABS.size

/** Length of the seekable back timeline; the gesture's progress picks the point on it. */
internal const val BACK_SEEK_MS = Motion.PREDICTIVE_MS
/** The leaving page is gone at 35 % of the swipe (guidelines' fade-through threshold). */
internal const val BACK_FADED_AT = BACK_SEEK_MS * 35 / 100
/** Release or button back: the rest of the fade-through. */
internal const val BACK_COMMIT_MS = 250
