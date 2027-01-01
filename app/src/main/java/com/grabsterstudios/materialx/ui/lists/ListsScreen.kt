package com.grabsterstudios.materialx.ui.lists

import com.grabsterstudios.materialx.ui.common.SectionHeading
import com.grabsterstudios.materialx.ui.common.PageMessage
import com.grabsterstudios.materialx.ui.common.PageLoading
import com.grabsterstudios.materialx.designsystem.Space
import androidx.compose.foundation.lazy.rememberLazyListState
import com.grabsterstudios.materialx.ui.common.scrollTarget
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.model.TimelineItem
import com.grabsterstudios.materialx.model.XList
import com.grabsterstudios.materialx.network.listsHome
import com.grabsterstudios.materialx.ui.nav.LocalBottomInset
import com.grabsterstudios.materialx.ui.nav.LocalNavigator

/**
 * Lists, native (D66): the lists pinned to Home in a strip, then your lists (made or followed),
 * then the ones X suggests. "New list" makes one; each list opens its own page.
 */
@Composable
fun ListsScreen(isRoot: Boolean) {
    val container = LocalAppContainer.current
    val nav = LocalNavigator.current
    val me by container.viewer.collectAsStateWithLifecycle()
    val pins by container.lists.pinned.collectAsStateWithLifecycle()
    val changes by container.lists.changes.collectAsStateWithLifecycle()
    var reload by remember { mutableIntStateOf(0) }
    var refreshing by remember { mutableStateOf(false) }
    var lists by remember { mutableStateOf<List<XList>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var creating by remember { mutableStateOf(false) }

    LaunchedEffect(me?.id, changes, reload) {
        if (me == null) return@LaunchedEffect
        runCatching { container.repo.listsHome().items.filterIsInstance<TimelineItem.ListItem>().map { it.list }.distinctBy { it.id } }
            .onSuccess { lists = it; error = null }
            .onFailure { error = it.message ?: "Couldn't load your lists" }
        refreshing = false
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Lists", style = MaterialTheme.typography.titleLargeEmphasized) },
                navigationIcon = { if (!isRoot) IconButton(onClick = nav::back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = { IconButton(onClick = { creating = true }) { Icon(Icons.Outlined.Add, "New list") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                contentPadding = Space.bar,
            )
        },
        contentWindowInsets = WindowInsets(0),
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = { refreshing = true; reload++; container.lists.refresh() },
            modifier = Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()),
        ) {
            val all = lists
            val mine = all.orEmpty().filter { it.owner?.id == me?.id || it.following }
            val discover = all.orEmpty().filter { it !in mine }
            val list = rememberLazyListState()
            LazyColumn(Modifier.fillMaxSize().scrollTarget(list), list, contentPadding = PaddingValues(bottom = LocalBottomInset.current + Space.xl)) {
                if (pins.isNotEmpty()) {
                    item("pinned-label") { SectionHeading("Pinned to Home") }
                    item("pinned") {
                        LazyRow(contentPadding = PaddingValues(horizontal = Space.page), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                            items(pins, key = { it.id }) { PinnedListTile(it, Modifier.animateItem()) }
                        }
                    }
                }
                when {
                    all == null && error == null -> item("loading") { PageLoading() }
                    all == null -> item("error") { PageMessage(error.orEmpty(), action = "Retry") { reload++ } }
                    else -> {
                        item("mine-label") { SectionHeading("Your lists") }
                        if (mine.isEmpty()) item("mine-empty") {
                            Text(
                                "Lists you make or follow show up here. Make one with +.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = Space.text, vertical = Space.s),
                            )
                        }
                        items(mine, key = { "m-" + it.id }) { ListRow(it, Modifier.animateItem()) }
                        if (discover.isNotEmpty()) {
                            item("discover-label") { SectionHeading("Discover new lists") }
                            items(discover, key = { "d-" + it.id }) { ListRow(it, Modifier.animateItem()) }
                        }
                    }
                }
            }
        }
    }

    if (creating) ListEditorSheet(existing = null, onDismiss = { creating = false })
}
