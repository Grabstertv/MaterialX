package com.grabsterstudios.materialx.ui.notifications

import com.grabsterstudios.materialx.designsystem.Space
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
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
import com.grabsterstudios.materialx.ui.nav.LocalNavigator
import com.grabsterstudios.materialx.ui.nav.Navigator
import com.grabsterstudios.materialx.ui.nav.PostKey
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation3.runtime.NavKey
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged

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

    val reads = container.notificationReads
    val all = vms[NotificationTab.All.ordinal]
    DisposableEffect(reads) { onDispose { reads.visit.value = emptySet() } }
    // What the page loads is what's counted: the number and the list never disagree.
    LaunchedEffect(all) {
        var last = all.state.value.takeIf { !it.initialLoading }?.let { it.generation to it.items.size }
        all.state.collect { s ->
            if (s.initialLoading || s.refreshing || s.items.isEmpty()) return@collect
            val now = s.generation to s.items.size
            if (now == last) return@collect
            val more = last?.first == now.first
            last = now
            reads.load(s.items, all.topCursor, more)
        }
    }
    // New ones came in: shown right away on opening the page, later only to someone at its top.
    LaunchedEffect(all) {
        var first = true
        reads.rows.collect {
            val s = all.state.value
            if (!s.initialLoading && !s.refreshing && (first || lists[NotificationTab.All.ordinal].firstVisibleItemIndex == 0) && reads.newerThan(s.items)) all.refresh()
            first = false
        }
    }
    // Seen is read (unless switched off): most of it on screen for a moment, with the app in front.
    val auto by container.settings.notificationsAutoRead.collectAsStateWithLifecycle(null)
    val owner = LocalLifecycleOwner.current
    val covered = with(LocalDensity.current) { LocalBottomInset.current.roundToPx() }
    if (auto == true) LaunchedEffect(pager.settledPage, owner, covered) {
        val vm = vms[pager.settledPage]
        val list = lists[pager.settledPage]
        owner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            snapshotFlow {
                val info = list.layoutInfo
                val end = info.viewportEndOffset - covered
                info.visibleItemsInfo.filter { mostlyVisible(it.offset, it.size, info.viewportStartOffset, end) }.map { it.key }
            }.distinctUntilChanged().collectLatest { keys ->
                delay(SEEN_AFTER_MS)
                reads.seen(vm.state.value.items.filter { it.key in keys })
            }
        }
    }

    val reselect = LocalTabReselect.current
    LaunchedEffect(reselect) {
        reselect.collect { if (it == NavTab.Notifications) { lists[pager.currentPage].fastScrollToTop(); vms[pager.currentPage].refresh() } }
    }

    Column(Modifier.fillMaxSize()) {
        // Mark all read: clears MaterialX's own unread marks and tells X you've seen everything
        // (its "New" markers and badge clear everywhere).
        val unread by reads.count.collectAsStateWithLifecycle()
        val button by container.settings.notificationsMarkAll.collectAsStateWithLifecycle(false)
        val nav = LocalNavigator.current
        TopAppBar(
            title = { Text("Notifications", style = MaterialTheme.typography.headlineMediumEmphasized) },
            actions = {
                if (button && unread > 0) {
                    IconButton(onClick = {
                        scope.launch {
                            if (!reads.markAll(all.topCursor)) nav.showMessage("Couldn't mark them read on X. Try again later.")
                        }
                    }) { Icon(Icons.Outlined.DoneAll, "Mark all as read") }
                }
            },
            contentPadding = Space.bar,
        )
        ContentTabs(
            options = tabs, selected = tabs[pager.targetPage],
            onSelect = { t -> scope.launch { if (pager.currentPage == t.ordinal) lists[t.ordinal].fastScrollToTop() else pager.animateScrollToPage(t.ordinal) } },
            label = { if (it == NotificationTab.Priority) "Verified" else it.name },
            pager = pager,
        )
        // A mention or reply opened from here is read, like any other notification.
        val opens = remember(nav, reads) {
            object : Navigator by nav {
                override fun open(key: NavKey) {
                    if (key is PostKey) container.appScope.launch { reads.openedPost(key.id) }
                    nav.open(key)
                }
            }
        }
        CompositionLocalProvider(LocalNavigator provides opens) {
            HorizontalPager(pager, Modifier.fillMaxSize()) { page ->
                TimelineList(vms[page], lists[page], contentPadding = PaddingValues(bottom = LocalBottomInset.current), emptyText = "Nothing here yet.")
            }
        }
    }
}

/** At least half of it is in view, or it fills half the view (one taller than the screen). */
internal fun mostlyVisible(offset: Int, size: Int, start: Int, end: Int): Boolean {
    val shown = minOf(offset + size, end) - maxOf(offset, start)
    return shown > 0 && (shown * 2 >= size || shown * 2 >= end - start)
}

/** Shorter than this is scrolling past, not reading. */
private const val SEEN_AFTER_MS = 700L
