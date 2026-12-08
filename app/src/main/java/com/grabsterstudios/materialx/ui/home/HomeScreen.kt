package com.grabsterstudios.materialx.ui.home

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
import androidx.compose.material3.TopAppBar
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
import com.grabsterstudios.materialx.ui.timeline.rememberTimeline
import kotlinx.coroutines.launch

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

    val vms = HomeFeed.entries.map { feed ->
        rememberTimeline("home-${feed.name}", root = true) { cursor -> container.repo.home(feed, cursor) }
    }
    val lists = HomeFeed.entries.map { rememberLazyListState() }

    // Tapping Home again: scroll to top, and refresh if already there.
    val reselect = LocalTabReselect.current
    LaunchedEffect(reselect) {
        reselect.collect { tab ->
            if (tab != NavTab.Home) return@collect
            val list = lists[pager.currentPage]
            if (list.firstVisibleItemIndex == 0 && list.firstVisibleItemScrollOffset == 0) vms[pager.currentPage].refresh()
            else list.animateScrollToItem(0)
            scroll.state.heightOffset = 0f
        }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            Column {
                TopAppBar(
                    title = { Text("Home", style = MaterialTheme.typography.headlineMediumEmphasized) },
                    navigationIcon = {
                        IconButton(onClick = nav::openDrawer, modifier = Modifier.padding(start = 4.dp)) {
                            viewer?.let { Avatar(it, 36.dp, clickable = false) }
                                ?: Icon(Icons.Filled.AccountCircle, "Account")
                        }
                    },
                    scrollBehavior = scroll,
                )
                ConnectedChoiceGroup(
                    options = HomeFeed.entries,
                    selected = HomeFeed.entries[pager.targetPage],
                    onSelect = { f ->
                        val i = f.ordinal
                        if (pager.currentPage == i) scope.launch { lists[i].animateScrollToItem(0) }
                        else scope.launch { pager.animateScrollToPage(i) }
                    },
                    label = { it.label() },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        },
        contentWindowInsets = WindowInsets(0),
    ) { padding ->
        HorizontalPager(pager, Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()), beyondViewportPageCount = 1) { page ->
            TimelineList(
                vms[page], lists[page],
                contentPadding = PaddingValues(top = 4.dp, bottom = LocalBottomInset.current),
                emptyText = if (page == 1) "Posts from accounts you follow show up here." else "Nothing to see here yet.",
            )
        }
    }
}

private enum class SideColumn(val label: String) { Following("Following"), Mentions("Mentions"), Activity("Activity") }

/**
 * The second deck column next to Home on wide screens, shown until a post or profile takes its
 * place: the Following feed, your mentions, or all notifications, picked with a button group.
 */
@Composable
fun HomeSideDeck() {
    val container = LocalAppContainer.current
    var column by rememberSaveable { mutableStateOf(SideColumn.Following) }
    val following = rememberTimeline("home-${HomeFeed.Following.name}", root = true) { c -> container.repo.home(HomeFeed.Following, c) }
    val mentions = rememberTimeline("notifications-${NotificationTab.Mentions.name}", root = true) { c -> container.repo.notifications(NotificationTab.Mentions, c) }
    val activity = rememberTimeline("notifications-${NotificationTab.All.name}", root = true) { c -> container.repo.notifications(NotificationTab.All, c) }
    val lists = SideColumn.entries.map { rememberLazyListState() }

    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.extraLarge, modifier = Modifier.fillMaxSize().padding(end = 8.dp, top = 8.dp)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(Modifier.padding(start = 20.dp, end = 16.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Deck", style = MaterialTheme.typography.titleLargeEmphasized)
                Spacer(Modifier.width(16.dp))
                ConnectedChoiceGroup(
                    options = SideColumn.entries, selected = column, onSelect = { column = it }, label = { it.label },
                    modifier = Modifier.weight(1f),
                )
            }
            val vm = when (column) {
                SideColumn.Following -> following
                SideColumn.Mentions -> mentions
                SideColumn.Activity -> activity
            }
            TimelineList(
                vm, lists[column.ordinal],
                contentPadding = PaddingValues(top = 8.dp, bottom = LocalBottomInset.current),
                emptyText = "Nothing here yet.",
            )
        }
    }
}
