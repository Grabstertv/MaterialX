package com.grabsterstudios.materialx.ui.lists

import com.grabsterstudios.materialx.ui.common.PageLoading
import com.grabsterstudios.materialx.designsystem.Space
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.grabsterstudios.materialx.designsystem.scrimColor
import com.grabsterstudios.materialx.adblock.FilterScope
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.designsystem.ContentTabs
import com.grabsterstudios.materialx.model.TimelineItem
import com.grabsterstudios.materialx.model.User
import com.grabsterstudios.materialx.model.XList
import com.grabsterstudios.materialx.network.ListPeople
import com.grabsterstudios.materialx.network.list
import com.grabsterstudios.materialx.network.listOwnerships
import com.grabsterstudios.materialx.network.listPeople
import com.grabsterstudios.materialx.network.setListMember
import com.grabsterstudios.materialx.ui.nav.LocalBottomInset
import com.grabsterstudios.materialx.ui.nav.LocalNavigator
import com.grabsterstudios.materialx.ui.post.Avatar
import com.grabsterstudios.materialx.ui.timeline.TimelineList
import com.grabsterstudios.materialx.ui.timeline.rememberTimeline
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** What a user row shows on its right instead of Follow (a list's own members get Remove). */
val LocalUserTrailing = compositionLocalOf<(@Composable (User) -> Unit)?> { null }

/** A list's members and followers. On your own list, members can be removed and people added. */
@Composable
fun ListMembersScreen(id: String, initial: ListPeople) {
    val container = LocalAppContainer.current
    val nav = LocalNavigator.current
    val changes by container.lists.changes.collectAsStateWithLifecycle()
    var list by remember(id) { mutableStateOf<XList?>(null) }
    LaunchedEffect(id, changes) { runCatching { container.repo.list(id) }.onSuccess { list = it } }
    val own = list?.let { isOwn(it) } == true
    val kinds = ListPeople.entries
    val pager = rememberPagerState(initialPage = initial.ordinal) { kinds.size }
    val scope = rememberCoroutineScope()
    // Members removed (or added back) here: shown at once, sent at once.
    val membership = remember { mutableStateMapOf<String, Boolean>() }
    var adding by remember { mutableStateOf(false) }
    // Bumped when someone is added from "Add people", so the members page shows them.
    var added by remember { mutableIntStateOf(0) }

    fun setMember(u: User, member: Boolean) {
        membership[u.id] = member
        container.appScope.launch {
            runCatching { container.repo.setListMember(id, u.id, member) }
                .onSuccess { container.lists.changed(); if (member) added++ }
                .onFailure { membership[u.id] = !member; nav.showMessage(it.message ?: "Couldn't update the list") }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(list?.name ?: "List", style = MaterialTheme.typography.titleLargeEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = nav::back, shapes = IconButtonDefaults.shapes()) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = { if (own) IconButton(onClick = { adding = true }) { Icon(Icons.Outlined.PersonAdd, "Add people") } },
                contentPadding = Space.bar,
            )
        },
        contentWindowInsets = WindowInsets(0),
    ) { padding ->
        Column(Modifier.padding(top = padding.calculateTopPadding()).fillMaxSize()) {
            ContentTabs(kinds, kinds[pager.targetPage], { k -> scope.launch { pager.animateScrollToPage(k.ordinal) } }, { it.name }, pager = pager)
            HorizontalPager(pager, Modifier.fillMaxSize(), key = { kinds[it].name }) { page ->
                val k = kinds[page]
                val vm = rememberTimeline("list-people:$id:${k.name}", scope = FilterScope.AdsOnly) { c -> container.repo.listPeople(k, id, c) }
                if (k == ListPeople.Members) LaunchedEffect(added) { if (added > 0) vm.refresh() }
                val trailing: (@Composable (User) -> Unit)? = if (own && k == ListPeople.Members) { u ->
                    val member = membership[u.id] ?: true
                    ToggleButton(checked = !member, onCheckedChange = { setMember(u, !it) }, modifier = Modifier.heightIn(min = 40.dp)) {
                        Text(if (member) "Remove" else "Add back")
                    }
                } else null
                CompositionLocalProvider(LocalUserTrailing provides trailing) {
                    TimelineList(
                        vm, rememberLazyListState(),
                        contentPadding = PaddingValues(bottom = LocalBottomInset.current),
                        emptyText = if (k == ListPeople.Members) "No one is on this list yet." else "No one follows this list yet.",
                    )
                }
            }
        }
    }

    if (adding) AddPeopleSheet(isMember = { membership[it.id] }, onSet = ::setMember, onDismiss = { adding = false })
}

/** Search for accounts to add to your list (the composer's @ suggestions). */
@Composable
private fun AddPeopleSheet(isMember: (User) -> Boolean?, onSet: (User, Boolean) -> Unit, onDismiss: () -> Unit) {
    val container = LocalAppContainer.current
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<User>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    LaunchedEffect(query) {
        val q = query.trim().removePrefix("@")
        if (q.isEmpty()) { results = emptyList(); return@LaunchedEffect }
        delay(250)
        loading = true
        results = runCatching { container.repo.typeahead(q).users }.getOrDefault(results)
        loading = false
    }
    ModalBottomSheet(scrimColor = scrimColor(), onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(0.85f).imePadding()) {
            Text("Add people", style = MaterialTheme.typography.headlineSmallEmphasized, modifier = Modifier.padding(horizontal = Space.l))
            OutlinedTextField(
                value = query, onValueChange = { query = it },
                leadingIcon = { Icon(Icons.Outlined.Search, null) },
                placeholder = { Text("Search for people") }, singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = Space.l, vertical = Space.m),
            )
            if (loading && results.isEmpty()) PageLoading()
            LazyColumn(contentPadding = PaddingValues(bottom = Space.l)) {
                items(results, key = { it.id }) { u ->
                    val member = isMember(u) == true
                    PersonRow(u) {
                        ToggleButton(checked = member, onCheckedChange = { onSet(u, it) }, modifier = Modifier.heightIn(min = 40.dp)) {
                            Icon(if (member) Icons.Filled.Check else Icons.Outlined.Add, null, Modifier.size(18.dp))
                            Spacer(Modifier.size(Space.s))
                            Text(if (member) "Added" else "Add")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PersonRow(u: User, trailing: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = Space.l, vertical = Space.s).heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
        Avatar(u, 48.dp, clickable = false)
        Column(Modifier.weight(1f).padding(horizontal = Space.m)) {
            Text(u.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("@${u.handle}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        trailing()
    }
}

/**
 * "Add to list" from someone's profile: your lists with a tick where they're already a member.
 * Ticking adds them at once; "New list" makes one with them on it.
 */
@Composable
fun AddToListSheet(user: User, onDismiss: () -> Unit) {
    val container = LocalAppContainer.current
    val nav = LocalNavigator.current
    val me by container.viewer.collectAsStateWithLifecycle()
    val changes by container.lists.changes.collectAsStateWithLifecycle()
    var lists by remember { mutableStateOf<List<XList>?>(null) }
    val member = remember { mutableStateMapOf<String, Boolean>() }
    var creating by remember { mutableStateOf(false) }
    LaunchedEffect(me?.id, changes) {
        val myId = me?.id ?: return@LaunchedEffect
        runCatching { container.repo.listOwnerships(myId, user.id).items.filterIsInstance<TimelineItem.ListItem>().map { it.list } }
            .onSuccess { lists = it }
            .onFailure { lists = emptyList(); nav.showMessage(it.message ?: "Couldn't load your lists") }
    }

    ModalBottomSheet(scrimColor = scrimColor(), onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = Space.l)) {
            Text("Add @${user.handle} to a list", style = MaterialTheme.typography.headlineSmallEmphasized, modifier = Modifier.padding(horizontal = Space.l))
            val all = lists
            if (all == null) PageLoading()
            else {
                if (all.isEmpty()) Text(
                    "You haven't made any lists yet.", color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = Space.l, vertical = Space.s),
                )
                LazyColumn(Modifier.heightIn(max = 480.dp), contentPadding = PaddingValues(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    items(all, key = { it.id }) { l ->
                        val on = member[l.id] ?: l.isMember
                        Surface(
                            onClick = {
                                member[l.id] = !on
                                container.appScope.launch {
                                    runCatching { container.repo.setListMember(l.id, user.id, !on) }
                                        .onSuccess { nav.showMessage(if (!on) "Added to ${l.name}" else "Removed from ${l.name}") }
                                        .onFailure { member[l.id] = on; nav.showMessage(it.message ?: "Couldn't update ${l.name}") }
                                }
                            },
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = MaterialTheme.shapes.large,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = Space.page),
                        ) {
                            Row(Modifier.padding(horizontal = Space.m, vertical = Space.s).heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                                ListBanner(l, Modifier.size(48.dp), MaterialTheme.shapes.medium)
                                Column(Modifier.weight(1f).padding(horizontal = Space.m)) {
                                    Text(l.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(listCounts(l), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Checkbox(checked = on, onCheckedChange = null)
                            }
                        }
                    }
                }
            }
            TextButton(onClick = { creating = true }, modifier = Modifier.padding(horizontal = Space.flush).heightIn(min = 48.dp)) {
                Icon(Icons.Outlined.Add, null, Modifier.size(18.dp)); Spacer(Modifier.size(8.dp)); Text("New list")
            }
        }
    }
    if (creating) ListEditorSheet(existing = null, onDismiss = { creating = false }, addUserId = user.id)
}
