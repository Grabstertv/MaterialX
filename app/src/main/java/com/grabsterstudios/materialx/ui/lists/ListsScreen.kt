package com.grabsterstudios.materialx.ui.lists

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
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
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 8.dp, bottom = LocalBottomInset.current + 16.dp)) {
                if (pins.isNotEmpty()) {
                    item("pinned-label") { SectionLabel("Pinned to Home") }
                    item("pinned") {
                        LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(pins, key = { it.id }) { PinnedListTile(it, Modifier.animateItem()) }
                        }
                    }
                }
                when {
                    all == null && error == null -> item("loading") { Box(Modifier.fillMaxWidth().padding(48.dp), Alignment.Center) { LoadingIndicator() } }
                    all == null -> item("error") {
                        Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(error.orEmpty(), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                            OutlinedButton(onClick = { reload++ }, modifier = Modifier.padding(top = 12.dp)) { Text("Retry") }
                        }
                    }
                    else -> {
                        item("mine-label") { SectionLabel("Your lists") }
                        if (mine.isEmpty()) item("mine-empty") {
                            Text(
                                "Lists you make or follow show up here. Make one with +.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                            )
                        }
                        items(mine, key = { "m-" + it.id }) { ListRow(it, Modifier.animateItem()) }
                        if (discover.isNotEmpty()) {
                            item("discover-label") { SectionLabel("Discover new lists") }
                            items(discover, key = { "d-" + it.id }) { ListRow(it, Modifier.animateItem()) }
                        }
                    }
                }
            }
        }
    }

    if (creating) ListEditorSheet(existing = null, onDismiss = { creating = false })
}

@Composable
internal fun SectionLabel(text: String) {
    Text(
        text, style = MaterialTheme.typography.titleMediumEmphasized,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 8.dp),
    )
}
