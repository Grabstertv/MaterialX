package com.grabsterstudios.materialx.ui.home

import com.grabsterstudios.materialx.designsystem.Space
import android.os.SystemClock
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.animation.core.spring
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ListAlt
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.grabsterstudios.materialx.AppContainer
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.model.TimelinePage
import com.grabsterstudios.materialx.model.XList
import com.grabsterstudios.materialx.network.XRepository.HomeAsk
import com.grabsterstudios.materialx.network.XRepository.HomeFeed
import com.grabsterstudios.materialx.network.listPosts
import com.grabsterstudios.materialx.ui.nav.ListKey
import com.grabsterstudios.materialx.ui.nav.ListsKey
import com.grabsterstudios.materialx.ui.nav.LocalBottomInset
import com.grabsterstudios.materialx.ui.nav.LocalNavigator
import com.grabsterstudios.materialx.ui.nav.LocalTabReselect
import com.grabsterstudios.materialx.ui.nav.Tab as NavTab
import com.grabsterstudios.materialx.ui.post.Avatar
import com.grabsterstudios.materialx.ui.shell.LocalWideShell
import com.grabsterstudios.materialx.ui.timeline.NewPostsPill
import com.grabsterstudios.materialx.ui.timeline.TimelineList
import com.grabsterstudios.materialx.ui.timeline.fastScrollToTop
import com.grabsterstudios.materialx.ui.timeline.rememberTimeline
import com.grabsterstudios.materialx.ui.timeline.showPendingAndJump
import kotlinx.coroutines.launch
import com.grabsterstudios.materialx.designsystem.fadingEdges

/** How long you must have been away before coming back to Home asks X for newer posts. */
private const val NEW_POSTS_AWAY_MS = 5 * 60_000L

/** One page of Home: For you, Following, or a list pinned on X (D66). */
private sealed interface HomeTab {
    /** Also the feed's ViewModel key ("home-ForYou" as before, so feeds keep their place). */
    val key: String
    val label: String
    suspend fun load(container: AppContainer, cursor: String?): TimelinePage
    /** What's above [cursor], the newest position the tab has. */
    suspend fun newer(container: AppContainer, cursor: String): TimelinePage = load(container, cursor)

    data class Feed(val feed: HomeFeed) : HomeTab {
        override val key get() = feed.name
        override val label get() = if (feed == HomeFeed.ForYou) "For you" else "Following"
        override suspend fun load(container: AppContainer, cursor: String?) =
            container.homePage(feed, cursor, if (cursor == null) HomeAsk.Open else HomeAsk.Older)
        override suspend fun newer(container: AppContainer, cursor: String) = container.homePage(feed, cursor, HomeAsk.Refresh)
    }

    data class Pinned(val list: XList) : HomeTab {
        override val key get() = "list-${list.id}"
        override val label get() = list.name
        override suspend fun load(container: AppContainer, cursor: String?) = container.repo.listPosts(list.id, cursor)
    }
}

/**
 * Home: one header row (D66) with the account avatar (opens the drawer) and swipeable pill chips,
 * For you, Following, then the lists pinned on X, and a "+" to pin more. The row tucks away while
 * scrolling down and comes back on a small scroll up; the feeds swipe under it.
 * [onShowTrends] brings back the hidden trending column on a wide screen; null when there's none to show.
 */
@Composable
fun HomeScreen(onShowTrends: (() -> Unit)? = null) {
    val container = LocalAppContainer.current
    val nav = LocalNavigator.current
    val viewer by container.viewer.collectAsStateWithLifecycle()
    val pins by container.lists.pinned.collectAsStateWithLifecycle()
    val tabs = remember(pins) { HomeFeed.entries.map { HomeTab.Feed(it) } + pins.map { HomeTab.Pinned(it) } }
    // Which tab is showing is remembered by key, so pins arriving or going don't jump to another feed.
    var selectedKey by rememberSaveable { mutableStateOf(tabs.first().key) }
    val initial = tabs.indexOfFirst { it.key == selectedKey }.coerceAtLeast(0)
    val pager = rememberPagerState(initialPage = initial) { tabs.size }
    val scope = rememberCoroutineScope()
    val scroll = TopAppBarDefaults.enterAlwaysScrollBehavior()
    val wideShell = LocalWideShell.current
    val haptics = LocalHapticFeedback.current

    val vms = tabs.map { t ->
        key(t.key) {
            rememberTimeline(
                "home-${t.key}", root = true,
                newer = { cursor -> t.newer(container, cursor) },
                // For you is ranked, not by time: what X adds goes on top, as on x.com (D86).
                refreshAdds = t == HomeTab.Feed(HomeFeed.ForYou),
            ) { cursor -> t.load(container, cursor) }
        }
    }
    val lists = tabs.map { t -> key(t.key) { rememberLazyListState() } }

    LaunchedEffect(pager) { snapshotFlow { pager.settledPage }.collect { p -> tabs.getOrNull(p)?.let { selectedKey = it.key } } }
    // Pins changed: stay on the same feed (or go back to the first if its list was unpinned).
    LaunchedEffect(tabs) {
        val i = tabs.indexOfFirst { it.key == selectedKey }
        if (i < 0) { selectedKey = tabs.first().key; pager.scrollToPage(0) }
        else if (i != pager.currentPage) pager.scrollToPage(i)
    }

    // Like x.com, no checking on a timer: when you come back to Home after a while away, it asks
    // X once for posts newer than the feed (telling it which ones you've seen, as the web does).
    // Only what X returns that you don't have yet waits behind the "new posts" pill.
    val foreground by container.foreground.collectAsStateWithLifecycle()
    val newPostsOn by container.settings.newPostsButton.collectAsStateWithLifecycle(true)
    LaunchedEffect(foreground, newPostsOn) {
        if (!foreground || !newPostsOn) return@LaunchedEffect
        val page = pager.currentPage
        val vm = vms.getOrNull(page) ?: return@LaunchedEffect
        if (SystemClock.elapsedRealtime() - vm.lastNewerCheck < NEW_POSTS_AWAY_MS) return@LaunchedEffect
        vm.checkNewer()
    }

    // Tapping Home again: scroll to top, and refresh if already there.
    val reselect = LocalTabReselect.current
    LaunchedEffect(reselect) {
        reselect.collect { tab ->
            if (tab != NavTab.Home) return@collect
            val list = lists.getOrNull(pager.currentPage) ?: return@collect
            val vm = vms[pager.currentPage]
            if (vm.state.value.pending.isNotEmpty()) showPendingAndJump(vm, list)
            else if (list.firstVisibleItemIndex == 0 && list.firstVisibleItemScrollOffset == 0) vm.refresh()
            else list.fastScrollToTop()
            scroll.state.heightOffset = 0f
        }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = {
                    FeedChips(
                        tabs, selected = pager.targetPage,
                        onSelect = { i ->
                            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            if (pager.currentPage == i) scope.launch { lists[i].fastScrollToTop() }
                            else scope.launch { pager.animateScrollToPage(i) }
                        },
                        onAdd = { nav.open(ListsKey) },
                    )
                },
                navigationIcon = {
                    if (!wideShell) {
                        // In line with the avatars of the posts below.
                        IconButton(onClick = nav::openDrawer, modifier = Modifier.padding(start = Space.xs)) {
                            viewer?.let { Avatar(it, 32.dp, clickable = false) }
                                ?: Icon(Icons.Filled.AccountCircle, "Account")
                        }
                    }
                },
                actions = {
                    // Keeps its last action while it fades, so the chips take the room over smoothly.
                    val show = remember { arrayOfNulls<() -> Unit>(1) }
                    if (onShowTrends != null) show[0] = onShowTrends
                    androidx.compose.animation.AnimatedVisibility(onShowTrends != null) {
                        IconButton(onClick = { show[0]?.invoke() }, shapes = androidx.compose.material3.IconButtonDefaults.shapes()) {
                            Icon(Icons.AutoMirrored.Outlined.TrendingUp, "Show trending")
                        }
                    }
                },
                scrollBehavior = scroll,
                contentPadding = Space.bar,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
        contentWindowInsets = WindowInsets(0),
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
            // Pins can change under the pager (and a restored page can outlive them): never index past them.
            HorizontalPager(pager, Modifier.fillMaxSize(), beyondViewportPageCount = 1, key = { tabs.getOrNull(it)?.key ?: "gone-$it" }) { page ->
                val tab = tabs.getOrNull(page) ?: return@HorizontalPager
                if (tab is HomeTab.Feed) TrackSeen(vms[page], lists[page], showing = pager.settledPage == page)
                TimelineList(
                    vms[page], lists[page],
                    contentPadding = PaddingValues(bottom = LocalBottomInset.current),
                    emptyText = when {
                        tab is HomeTab.Pinned -> "No posts from this list yet."
                        page == 1 -> "Posts from accounts you follow show up here."
                        else -> "Nothing to see here yet."
                    },
                    ownPosts = tab is HomeTab.Feed,
                )
            }
            val page = pager.currentPage.coerceIn(0, vms.lastIndex)
            NewPostsPill(
                vms[page], lists[page],
                Modifier.align(Alignment.TopCenter).padding(top = Space.s),
                onShow = { scroll.state.heightOffset = 0f },
            )
        }
    }
}

/**
 * The feed switcher: pill chips in a row you can swipe. The selected one fills with the primary
 * colour and morphs to a squarer shape on the expressive spring (as M3 Expressive toggle buttons
 * do); a press squeezes it. It scrolls into view when the feed changes. A list's chip, held,
 * offers Open list and Unpin.
 */
@Composable
private fun FeedChips(tabs: List<HomeTab>, selected: Int, onSelect: (Int) -> Unit, onAdd: () -> Unit) {
    val row = rememberLazyListState()
    LaunchedEffect(selected) { scrollIntoView(row, selected) }
    LazyRow(
        state = row,
        modifier = Modifier.fadingEdges(row),
        horizontalArrangement = Arrangement.spacedBy(Space.s),
        contentPadding = PaddingValues(end = Space.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        itemsIndexed(tabs, key = { _, t -> t.key }) { i, t ->
            FeedChip(t, selected = i == selected, onClick = { onSelect(i) }, modifier = Modifier.animateItem())
        }
        item("add") {
            val interaction = remember { MutableInteractionSource() }
            Surface(
                onClick = onAdd,
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                interactionSource = interaction,
                modifier = Modifier.size(48.dp).padding(Space.xs),
            ) { Box(contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Add, "Pin a list") } }
        }
    }
}

/** Brings chip [i] fully into view (a little of its neighbour showing, so the row reads as swipeable). */
private suspend fun scrollIntoView(row: LazyListState, i: Int) {
    val info = row.layoutInfo
    val item = info.visibleItemsInfo.firstOrNull { it.index == i }
    if (item == null) { row.animateScrollToItem(i); return }
    val peek = 48
    val start = info.viewportStartOffset
    val end = info.viewportEndOffset
    when {
        item.offset < start + peek -> row.animateScrollBy((item.offset - start - peek).toFloat(), spring(stiffness = 700f))
        item.offset + item.size > end - peek -> row.animateScrollBy((item.offset + item.size - end + peek).toFloat(), spring(stiffness = 700f))
    }
}


@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FeedChip(tab: HomeTab, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val container = LocalAppContainer.current
    val nav = LocalNavigator.current
    val haptics = LocalHapticFeedback.current
    val motion = MaterialTheme.motionScheme
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    // Round (pill) when idle, squarer when chosen, squeezed while pressed: M3E's toggle shapes.
    val corner by animateDpAsState(
        when { pressed -> 8.dp; selected -> 12.dp; else -> 20.dp }, motion.fastSpatialSpec(), label = "chipCorner",
    )
    val bg by animateColorAsState(if (selected) colors.primary else colors.surfaceContainerHigh, motion.defaultEffectsSpec(), label = "chipBg")
    val fg by animateColorAsState(if (selected) colors.onPrimary else colors.onSurfaceVariant, motion.defaultEffectsSpec(), label = "chipFg")
    var menu by remember { mutableStateOf(false) }
    val list = (tab as? HomeTab.Pinned)?.list

    Box(modifier.heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
        Surface(
            shape = RoundedCornerShape(corner),
            color = bg,
            contentColor = fg,
            modifier = Modifier
                .height(40.dp)
                .widthIn(max = 200.dp)
                .semantics { role = Role.Tab; this.selected = selected }
                .combinedClickableShape(corner, interaction, onClick, onLongClick = list?.let { { haptics.performHapticFeedback(HapticFeedbackType.LongPress); menu = true } }),
        ) {
            Box(Modifier.padding(horizontal = Space.m), contentAlignment = Alignment.Center) {
                Text(
                    tab.label,
                    style = if (selected) MaterialTheme.typography.labelLargeEmphasized else MaterialTheme.typography.labelLarge,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (list != null) {
            DropdownMenu(menu, { menu = false }, shape = MaterialTheme.shapes.large) {
                DropdownMenuItem(
                    text = { Text("Open list") }, leadingIcon = { Icon(Icons.AutoMirrored.Outlined.ListAlt, null) },
                    onClick = { menu = false; nav.open(ListKey(list.id)) },
                )
                DropdownMenuItem(
                    text = { Text("Unpin from Home") }, leadingIcon = { Icon(Icons.Outlined.PushPin, null) },
                    onClick = {
                        menu = false
                        container.lists.setPinned(list, false) { nav.showMessage(it) }
                        nav.showMessage("Unpinned ${list.name}")
                    },
                )
            }
        }
    }
}

/** Click + long-click with the ripple clipped to the chip's current shape. */
@OptIn(ExperimentalFoundationApi::class)
private fun Modifier.combinedClickableShape(
    corner: androidx.compose.ui.unit.Dp,
    interaction: MutableInteractionSource,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
): Modifier = this
    .clip(RoundedCornerShape(corner))
    .combinedClickable(
        interactionSource = interaction,
        indication = androidx.compose.material3.ripple(),
        onClick = onClick,
        onLongClick = onLongClick,
    )
