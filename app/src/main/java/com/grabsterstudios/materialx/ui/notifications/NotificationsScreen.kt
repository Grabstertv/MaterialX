package com.grabsterstudios.materialx.ui.notifications

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.network.XRepository.NotificationTab
import com.grabsterstudios.materialx.ui.nav.LocalBottomInset
import com.grabsterstudios.materialx.ui.nav.LocalTabReselect
import com.grabsterstudios.materialx.ui.nav.Tab as NavTab
import com.grabsterstudios.materialx.ui.timeline.TimelineList
import com.grabsterstudios.materialx.ui.timeline.fastScrollToTop
import com.grabsterstudios.materialx.ui.timeline.rememberTimeline
import kotlinx.coroutines.launch
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationManagerCompat
import com.grabsterstudios.materialx.data.NotificationTimes
import com.grabsterstudios.materialx.designsystem.ContentTabs
import com.grabsterstudios.materialx.model.TimelineItem
import com.grabsterstudios.materialx.ui.nav.LocalNavigator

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
    val context = LocalContext.current
    LaunchedEffect(Unit) { NotificationManagerCompat.from(context).cancelAll() }
    LaunchedEffect(vms) {
        kotlinx.coroutines.flow.merge(*vms.map { vm -> vm.state }.toTypedArray()).collect { s ->
            NotificationTimes.newest(s.items)?.let { container.settings.advanceNotificationsWatermark(it) }
        }
    }

    val reselect = LocalTabReselect.current
    LaunchedEffect(reselect) {
        reselect.collect { if (it == NavTab.Notifications) { lists[pager.currentPage].fastScrollToTop(); vms[pager.currentPage].refresh() } }
    }

    Column(Modifier.fillMaxSize()) {
        // Mark all read: clears MaterialX's own unread marks and tells X you've seen everything
        // (its "New" markers and badge clear everywhere), then reloads.
        val localUnread by container.localUnread.collectAsStateWithLifecycle()
        val all = vms[NotificationTab.All.ordinal]
        val allState by all.state.collectAsStateWithLifecycle()
        val anyUnread = localUnread.isNotEmpty() || allState.items.any { (it as? TimelineItem.Notification)?.xUnread == true }
        val nav = LocalNavigator.current
        TopAppBar(
            title = { Text("Notifications", style = MaterialTheme.typography.headlineMediumEmphasized) },
            actions = {
                if (anyUnread) {
                    IconButton(onClick = {
                        scope.launch {
                            container.settings.clearLocalUnread()
                            val seen = all.topCursor?.let { c -> runCatching { repo.markNotificationsSeen(c) }.isSuccess } ?: true
                            if (!seen) nav.showMessage("Couldn't mark them read on X. Try again later.")
                            all.refresh()
                            runCatching { repo.badgeCounts() }.onSuccess { container.unreadNotifications.value = it.notifications }
                        }
                    }) { Icon(Icons.Outlined.DoneAll, "Mark all as read") }
                }
            },
        )
        ContentTabs(
            options = tabs, selected = tabs[pager.targetPage],
            onSelect = { t -> scope.launch { if (pager.currentPage == t.ordinal) lists[t.ordinal].fastScrollToTop() else pager.animateScrollToPage(t.ordinal) } },
            label = { if (it == NotificationTab.Priority) "Verified" else it.name },
            pager = pager,
        )
        HorizontalPager(pager, Modifier.fillMaxSize()) { page ->
            TimelineList(vms[page], lists[page], contentPadding = PaddingValues(bottom = LocalBottomInset.current), emptyText = "Nothing here yet.")
        }
    }
}
