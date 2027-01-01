package com.grabsterstudios.materialx.ui.shell

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.util.lerp
import com.grabsterstudios.materialx.designsystem.scrimColor
import com.grabsterstudios.materialx.ui.common.GestureBackHandler
import com.grabsterstudios.materialx.ui.common.rememberGestureProgress
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.ui.common.scrollsListOnScreen
import com.grabsterstudios.materialx.ui.nav.AppSettingsKey
import com.grabsterstudios.materialx.ui.settings.SignOutDialog
import com.grabsterstudios.materialx.ui.nav.LocalBottomInset
import com.grabsterstudios.materialx.ui.nav.LocalSharedTransition
import com.grabsterstudios.materialx.ui.nav.Tab
import com.grabsterstudios.materialx.ui.nav.WebKey
import kotlinx.coroutines.launch
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.ui.platform.LocalDensity
import com.grabsterstudios.materialx.ui.compose.LocalCompose
import com.grabsterstudios.materialx.ui.nav.LocalChromeHost

/**
 * A wide screen: the sidebar and the pages (D93, D96). Opened, the sidebar slides over the pages
 * instead of resizing them (re-laying out every timeline each frame dropped frames, D26).
 * [permanent]: very wide, so it opens beside them and stays as you left it.
 */
@Composable
internal fun WideLayout(
    tab: Tab, tabs: List<Tab>, pinned: Int, stacks: Map<Tab, NavBackStack<NavKey>>, onSelect: (Tab) -> Unit, onCompose: () -> Unit,
    onOpen: (NavKey) -> Unit, permanent: Boolean, onAddAccount: () -> Unit, onLogout: () -> Unit,
) {
    val container = LocalAppContainer.current
    val scope = rememberCoroutineScope()
    val spec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val keepOpen by container.settings.sidebarExpanded.collectAsStateWithLifecycle(false)
    // Where the sidebar is (0 collapsed, 1 open): one value for its edge, its labels and the dimming.
    val open = rememberGestureProgress()
    var opened by rememberSaveable { mutableStateOf(false) }
    val expanded = if (permanent) keepOpen else opened
    LaunchedEffect(expanded) { open.animateTo(if (expanded) 1f else 0f, spec) }
    LaunchedEffect(permanent) { if (permanent) opened = false }
    /** Goes the rest of the way from wherever a finger left it. */
    fun settle(to: Boolean) {
        if (to == opened) open.animateTo(if (to) 1f else 0f, spec) else opened = to
    }
    fun away() { if (!permanent) opened = false }
    val over = !permanent && opened
    GestureBackHandler(
        enabled = over,
        onProgress = { open.follow(1f - it * 0.35f) },
        onCancel = { settle(true) },
        onBack = { settle(false) },
    )
    val stack = stacks.getValue(tab)
    var signingOut by remember { mutableStateOf(false) }
    if (signingOut) SignOutDialog(container.accounts.state.collectAsStateWithLifecycle().value.active?.handle, onDismiss = { signingOut = false }) {
        signingOut = false; onLogout()
    }
    val insets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
    val edge = insets.only(WindowInsetsSides.Start).asPaddingValues().calculateStartPadding(LocalLayoutDirection.current)
    val collapsed = SIDEBAR_COLLAPSED + edge
    val full = sidebarWidth() + edge
    Box(Modifier.fillMaxSize()) {
        val navBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        Box(
            Modifier.fillMaxSize()
                .layout { measurable, constraints ->
                    val start = if (permanent) lerp(collapsed.toPx(), full.toPx(), open.value).roundToInt() else collapsed.roundToPx()
                    val w = (constraints.maxWidth - start).coerceAtLeast(0)
                    val p = measurable.measure(constraints.copy(minWidth = w, maxWidth = w))
                    layout(constraints.maxWidth, p.height) { p.place(start, 0) }
                }
                // Out of a screen reader's reach while the sidebar is over them.
                .then(if (over) Modifier.clearAndSetSemantics {} else Modifier),
        ) {
            CompositionLocalProvider(LocalBottomInset provides navBar + 8.dp) { TabContent(tab, stacks) }
        }
        val showing by remember { derivedStateOf { open.value > 0.001f } }
        if (!permanent && (over || showing)) {
            val scrim = scrimColor()
            Box(
                Modifier.fillMaxSize()
                    .then(
                        if (!over) Modifier else Modifier.pointerInput(Unit) { detectTapGestures { away() } }
                            .semantics { contentDescription = "Close"; onClick { away(); true } },
                    )
                    .drawBehind { drawRect(scrim, alpha = scrim.alpha * open.value.coerceIn(0f, 1f)) },
            )
        }
        val span = with(LocalDensity.current) { (full - collapsed).toPx() }
        Box(
            Modifier.fillMaxHeight()
                // A drag up or down on the collapsed sidebar scrolls the timeline (D94); sideways, it opens and closes it.
                .then(if (over) Modifier else Modifier.scrollsListOnScreen())
                .draggable(
                    rememberDraggableState { dx -> open.follow((open.value + dx / span).coerceIn(0f, 1f)) },
                    Orientation.Horizontal, enabled = !permanent,
                    onDragStopped = { v -> settle(if (abs(v) > FLING) v > 0 else open.value > 0.5f) },
                )
                // Outside the full-width content: these follow the edge.
                .clipToBounds()
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .layout { measurable, constraints ->
                    val p = measurable.measure(constraints.copy(minWidth = full.roundToPx(), maxWidth = full.roundToPx()))
                    layout(lerp(collapsed.toPx(), full.toPx(), open.value).roundToInt(), p.height) { p.place(0, 0) }
                }
                .semantics { isTraversalGroup = true }
                // Its own taps: never through to the page under it.
                .pointerInput(Unit) { detectTapGestures { } }
                .windowInsetsPadding(insets.only(WindowInsetsSides.Start)),
        ) {
            SidebarContent(
                { open.value }, expanded, tabs, pinned, tab, settingsOpen = stack.lastOrNull()?.let(::isSettingsKey) == true,
                onToggle = { if (permanent) scope.launch { container.settings.setSidebarExpanded(!expanded) } else settle(!opened) },
                onSelect = { onSelect(it); away() },
                // Already in there: back to its first page.
                onSettings = {
                    away()
                    onOpen(AppSettingsKey)
                },
                onCompose = { away(); onCompose() },
                onAddAccount = { away(); onAddAccount() },
                onSignOut = { away(); signingOut = true },
            )
        }
    }
}

/** A sideways flick faster than this (px/s) decides for itself which way the sidebar goes. */
private const val FLING = 600f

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
                // On a post's page it answers that post (D90), unless X says this account can't.
                val open = (top as? com.grabsterstudios.materialx.ui.nav.PostKey)?.id
                val replyTo = open?.let { LocalCompose.current.openPosts[it] ?: com.grabsterstudios.materialx.ui.post.PostCache[it] }?.takeIf { it.canReply }
                com.grabsterstudios.materialx.ui.post.PostOrReplyButton(
                    replyTo, expanded = true, onPost = onCompose, main = true,
                    modifier = Modifier.padding(end = 16.dp, bottom = 16.dp),
                )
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
