package com.grabsterstudios.materialx.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material.icons.filled.Search
import androidx.compose.foundation.layout.widthIn
import com.grabsterstudios.materialx.ui.nav.SearchKey
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.designsystem.ConnectedChoiceGroup
import com.grabsterstudios.materialx.network.XRepository.HomeFeed
import com.grabsterstudios.materialx.network.XRepository.NotificationTab
import com.grabsterstudios.materialx.ui.nav.LocalBottomInset
import com.grabsterstudios.materialx.ui.nav.LocalNavigator
import com.grabsterstudios.materialx.ui.nav.LocalTabReselect
import com.grabsterstudios.materialx.ui.nav.Tab as NavTab
import com.grabsterstudios.materialx.ui.post.Avatar
import com.grabsterstudios.materialx.ui.timeline.TimelineList
import com.grabsterstudios.materialx.ui.timeline.fastScrollToTop
import com.grabsterstudios.materialx.ui.timeline.rememberTimeline
import com.grabsterstudios.materialx.ui.timeline.topPostIds
import kotlinx.coroutines.launch

/** How long you must have been away before coming back to Home asks X for newer posts. */
private const val NEW_POSTS_AWAY_MS = 5 * 60_000L

private fun HomeFeed.label() = if (this == HomeFeed.ForYou) "For you" else "Following"

/**
 * Home: a big emphasized title with the account avatar (opens the drawer), a connected button
 * group to pick the feed, and swipeable feeds. The title bar tucks away while scrolling.
 */
@Composable
fun HomeScreen() {
    val container = LocalAppContainer.current
    val nav = LocalNavigator.current
    val viewer by container.viewer.collectAsState()
    val pager = rememberPagerState { HomeFeed.entries.size }
    val scope = rememberCoroutineScope()
    val scroll = TopAppBarDefaults.enterAlwaysScrollBehavior()
    val wideShell = com.grabsterstudios.materialx.ui.shell.LocalWideShell.current

    val vms = HomeFeed.entries.map { feed ->
        rememberTimeline("home-${feed.name}", root = true) { cursor -> container.repo.home(feed, cursor) }
    }
    val lists = HomeFeed.entries.map { rememberLazyListState() }

    // Like x.com, no checking on a timer: when you come back to Home after a while away, it asks
    // X once for posts newer than the feed (telling it which ones you've seen, as the web does).
    // Only what X returns that you don't have yet waits behind the "new posts" pill.
    val foreground by container.foreground.collectAsState()
    val newPostsOn by container.settings.newPostsButton.collectAsState(true)
    LaunchedEffect(foreground, newPostsOn) {
        if (!foreground || !newPostsOn) return@LaunchedEffect
        val page = pager.currentPage
        val vm = vms[page]
        if (android.os.SystemClock.elapsedRealtime() - vm.lastNewerCheck < NEW_POSTS_AWAY_MS) return@LaunchedEffect
        val feed = HomeFeed.entries[page]
        val seen = vm.state.value.topPostIds()
        vm.checkNewer { cursor -> container.repo.home(feed, cursor, seen) }
    }

    // Tapping Home again: scroll to top, and refresh if already there.
    val reselect = LocalTabReselect.current
    LaunchedEffect(reselect) {
        reselect.collect { tab ->
            if (tab != NavTab.Home) return@collect
            val list = lists[pager.currentPage]
            val vm = vms[pager.currentPage]
            if (vm.state.value.pending.isNotEmpty()) com.grabsterstudios.materialx.ui.timeline.showPendingAndJump(vm, list)
            else if (list.firstVisibleItemIndex == 0 && list.firstVisibleItemScrollOffset == 0) vm.refresh()
            else list.fastScrollToTop()
            scroll.state.heightOffset = 0f
        }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        // The bar (account · title) tucks away on scroll; the feed tabs under it stay. With the rail
        // showing, the avatar lives in the rail instead. Search is a navigation tab, not a bar action.
        topBar = { Column(Modifier.background(MaterialTheme.colorScheme.surface)) {
            CenterAlignedTopAppBar(
                title = { Text("Home", style = MaterialTheme.typography.titleLargeEmphasized) },
                navigationIcon = {
                    if (!wideShell) {
                        IconButton(onClick = nav::openDrawer, modifier = Modifier.padding(start = 4.dp)) {
                            viewer?.let { Avatar(it, 36.dp, clickable = false) }
                                ?: Icon(Icons.Filled.AccountCircle, "Account")
                        }
                    }
                },
                scrollBehavior = scroll,
            )
            com.grabsterstudios.materialx.designsystem.ContentTabs(
                options = HomeFeed.entries,
                selected = HomeFeed.entries[pager.targetPage],
                onSelect = { f ->
                    val i = f.ordinal
                    if (pager.currentPage == i) scope.launch { lists[i].fastScrollToTop() }
                    else scope.launch { pager.animateScrollToPage(i) }
                },
                label = { it.label() },
                pager = pager,
            )
        } },
        contentWindowInsets = WindowInsets(0),
    ) { padding ->
        androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
            HorizontalPager(pager, Modifier.fillMaxSize(), beyondViewportPageCount = 1) { page ->
                TimelineList(
                    vms[page], lists[page],
                    contentPadding = PaddingValues(top = 4.dp, bottom = LocalBottomInset.current),
                    emptyText = if (page == 1) "Posts from accounts you follow show up here." else "Nothing to see here yet.",
                    ownPosts = true,
                )
            }
            com.grabsterstudios.materialx.ui.timeline.NewPostsPill(
                vms[pager.currentPage], lists[pager.currentPage],
                Modifier.align(Alignment.TopCenter).padding(top = 12.dp),
                onShow = { scroll.state.heightOffset = 0f },
            )
        }
    }
}
