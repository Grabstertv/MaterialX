package com.grabsterstudios.materialx.ui.notifications

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.network.XRepository.NotificationTab
import com.grabsterstudios.materialx.ui.nav.LocalBottomInset
import com.grabsterstudios.materialx.ui.nav.LocalTabReselect
import com.grabsterstudios.materialx.ui.nav.Tab as NavTab
import com.grabsterstudios.materialx.ui.timeline.TimelineList
import com.grabsterstudios.materialx.ui.timeline.rememberTimeline
import kotlinx.coroutines.launch

/** Notifications: All · Verified · Mentions, like X. */
@Composable
fun NotificationsScreen() {
    val repo = LocalAppContainer.current.repo
    val tabs = NotificationTab.entries
    val pager = rememberPagerState { tabs.size }
    val scope = rememberCoroutineScope()
    val vms = tabs.map { t -> rememberTimeline("notifications-${t.name}", root = true) { cursor -> repo.notifications(t, cursor) } }
    val lists = tabs.map { rememberLazyListState() }

    // What's on screen here has been seen: it never pops up later as a system notification, and
    // any that are showing go away.
    val container = LocalAppContainer.current
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(Unit) { androidx.core.app.NotificationManagerCompat.from(context).cancelAll() }
    LaunchedEffect(vms) {
        kotlinx.coroutines.flow.merge(*vms.map { vm -> vm.state }.toTypedArray()).collect { s ->
            com.grabsterstudios.materialx.data.NotificationTimes.newest(s.items)?.let { container.settings.advanceNotificationsWatermark(it) }
        }
    }

    val reselect = LocalTabReselect.current
    LaunchedEffect(reselect) {
        reselect.collect { if (it == NavTab.Notifications) { lists[pager.currentPage].animateScrollToItem(0); vms[pager.currentPage].refresh() } }
    }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(title = { Text("Notifications", style = androidx.compose.material3.MaterialTheme.typography.headlineMediumEmphasized) })
        com.grabsterstudios.materialx.designsystem.ContentTabs(
            options = tabs, selected = tabs[pager.targetPage],
            onSelect = { t -> scope.launch { pager.animateScrollToPage(t.ordinal) } },
            label = { if (it == NotificationTab.Priority) "Verified" else it.name },
            pager = pager,
        )
        HorizontalPager(pager, Modifier.fillMaxSize()) { page ->
            TimelineList(vms[page], lists[page], contentPadding = PaddingValues(top = 4.dp, bottom = LocalBottomInset.current), emptyText = "Nothing here yet.")
        }
    }
}
