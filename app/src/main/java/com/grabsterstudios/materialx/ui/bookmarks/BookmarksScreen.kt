package com.grabsterstudios.materialx.ui.bookmarks

import com.grabsterstudios.materialx.ui.common.pageCard
import com.grabsterstudios.materialx.designsystem.Space
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.OfflinePin
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.grabsterstudios.materialx.designsystem.scrimColor
import com.grabsterstudios.materialx.adblock.FilterScope
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.model.BookmarkFolder
import com.grabsterstudios.materialx.model.Post
import com.grabsterstudios.materialx.network.bookmarkFolder
import com.grabsterstudios.materialx.network.createBookmarkFolder
import com.grabsterstudios.materialx.network.deleteBookmarkFolder
import com.grabsterstudios.materialx.network.renameBookmarkFolder
import com.grabsterstudios.materialx.network.searchBookmarks
import com.grabsterstudios.materialx.network.setInBookmarkFolder
import com.grabsterstudios.materialx.ui.nav.LocalBottomInset
import com.grabsterstudios.materialx.ui.nav.LocalNavigator
import com.grabsterstudios.materialx.ui.timeline.TimelineList
import com.grabsterstudios.materialx.ui.timeline.rememberTimeline
import kotlinx.coroutines.launch
import com.grabsterstudios.materialx.designsystem.fadingEdges

/** The bookmark folder a list of posts shows (its posts' menus offer "Remove from folder"). */
val LocalBookmarkFolder = compositionLocalOf<BookmarkFolder?> { null }

/**
 * Bookmarks: search them, and (Premium) sort them into folders. The folders sit in a chip row
 * under the bar: All bookmarks, each folder (hold for rename / delete) and New folder.
 */
@Composable
fun BookmarksScreen(isRoot: Boolean = false) {
    val nav = LocalNavigator.current
    val container = LocalAppContainer.current
    val repo = container.repo
    val folders by container.bookmarkFolders.folders.collectAsStateWithLifecycle()
    val foldersOn by container.bookmarkFolders.available.collectAsStateWithLifecycle()
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var submitted by rememberSaveable { mutableStateOf("") }
    var folderId by rememberSaveable { mutableStateOf<String?>(null) }
    val folder = folders.firstOrNull { it.id == folderId }
    var creating by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { container.bookmarkFolders.refresh() }

    // Posts kept on the phone (D70): their own chip, and the fallback when X can't be reached.
    val kept by container.offline.kept.collectAsStateWithLifecycle()
    var offlineOn by rememberSaveable { mutableStateOf(false) }
    val all = rememberTimeline("bookmarks", scope = FilterScope.AdsOnly) { cursor -> repo.bookmarks(cursor) }
    val allState by all.state.collectAsStateWithLifecycle()
    val autoOffline = allState.unreachable && allState.items.isEmpty() && kept.isNotEmpty() && folder == null
    val showOffline = (offlineOn || autoOffline) && kept.isNotEmpty()
    val offline = rememberTimeline("bookmarks-offline", scope = FilterScope.AdsOnly) { c -> container.offline.page(c) }
    var keptBefore by remember { mutableStateOf(kept) }
    LaunchedEffect(kept) { if (kept != keptBefore) { keptBefore = kept; offline.refresh() } }
    val vm = when {
        submitted.isNotBlank() && showOffline ->
            rememberTimeline("bookmarks-offline-search-$submitted", scope = FilterScope.AdsOnly) { c -> container.offline.search(submitted, c) }
        submitted.isNotBlank() -> rememberTimeline("bookmarks-search-$submitted", scope = FilterScope.AdsOnly) { c -> repo.searchBookmarks(submitted, c) }
        showOffline -> offline
        folder != null -> rememberTimeline("bookmarks-folder-${folder.id}", scope = FilterScope.AdsOnly) { c -> repo.bookmarkFolder(folder.id, c) }
        else -> all
    }
    val focus = remember { FocusRequester() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    AnimatedContent(searching, label = "bookmarkSearch") { on ->
                        if (on) {
                            LaunchedEffect(Unit) { focus.requestFocus() }
                            TextField(
                                value = query, onValueChange = { query = it },
                                placeholder = { Text(if (showOffline) "Search kept posts" else "Search bookmarks") }, singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { submitted = query.trim() }),
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                                    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                                ),
                                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                            )
                        } else Text(if (showOffline) "Kept offline" else folder?.name ?: "Bookmarks", style = MaterialTheme.typography.titleLargeEmphasized)
                    }
                },
                navigationIcon = {
                    if (searching || !isRoot) IconButton(onClick = {
                        if (searching) { searching = false; query = ""; submitted = "" } else nav.back()
                    }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                },
                actions = {
                    if (searching) {
                        if (query.isNotEmpty()) IconButton(onClick = { query = ""; submitted = "" }) { Icon(Icons.Outlined.Close, "Clear") }
                    } else IconButton(onClick = { searching = true }) { Icon(Icons.Outlined.Search, "Search bookmarks") }
                },
                contentPadding = Space.bar,
            )
        },
        contentWindowInsets = WindowInsets(0),
    ) { padding ->
        Column(Modifier.padding(top = padding.calculateTopPadding())) {
            AnimatedVisibility((foldersOn || kept.isNotEmpty()) && !searching) {
                val folderRow = rememberLazyListState()
                LazyRow(
                    state = folderRow,
                    modifier = Modifier.fadingEdges(folderRow),
                    contentPadding = PaddingValues(horizontal = Space.text, vertical = Space.xs),
                    horizontalArrangement = Arrangement.spacedBy(Space.s),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    item("all") { FolderChip("All bookmarks", folder == null && !showOffline, onClick = { folderId = null; offlineOn = false }) }
                    if (kept.isNotEmpty()) item("offline") {
                        FolderChip("Offline", showOffline, onClick = { folderId = null; offlineOn = true }, icon = Icons.Outlined.OfflinePin)
                    }
                    if (foldersOn) items(folders, key = { it.id }) { f ->
                        FolderChip(
                            f.name, folder?.id == f.id && !showOffline, onClick = { folderId = f.id; offlineOn = false }, folder = f,
                            onDeleted = { if (folderId == f.id) folderId = null },
                        )
                    }
                    if (foldersOn) item("new") {
                        TextButton(onClick = { creating = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Icon(Icons.Outlined.Add, null, Modifier.size(18.dp)); Spacer(Modifier.size(Space.s)); Text("New folder")
                        }
                    }
                }
            }
            AnimatedVisibility(autoOffline && !offlineOn) {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer, contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    shape = MaterialTheme.shapes.large, modifier = Modifier.pageCard(),
                ) {
                    Row(Modifier.padding(Space.m), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.CloudOff, null, Modifier.size(24.dp))
                        Text(
                            "No connection. Showing the posts kept on this phone.",
                            style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = Space.m),
                        )
                    }
                }
            }
            CompositionLocalProvider(LocalBookmarkFolder provides folder.takeUnless { showOffline }) {
                TimelineList(
                    vm, rememberLazyListState(),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = LocalBottomInset.current),
                    emptyText = when {
                        submitted.isNotBlank() && showOffline -> "No kept posts match \"$submitted\"."
                        submitted.isNotBlank() -> "No bookmarks match \"$submitted\"."
                        showOffline -> "Nothing kept yet. Pick Keep offline in a post's menu."
                        searching -> "Search your bookmarks by words, people or links."
                        folder != null -> "Nothing in ${folder.name} yet. Bookmark a post, then pick Add to folder."
                        else -> "Save posts for later. Bookmark posts to easily find them again."
                    },
                )
            }
        }
    }

    if (creating) FolderNameDialog(title = "New folder", initial = "", onDismiss = { creating = false }) { name ->
        container.appScope.launch {
            runCatching { repo.createBookmarkFolder(name) }
                .onSuccess { f -> if (f != null) { container.bookmarkFolders.set(folders + f); folderId = f.id } }
                .onFailure { nav.showMessage(it.message ?: "Couldn't make the folder") }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderChip(
    label: String, selected: Boolean, onClick: () -> Unit, folder: BookmarkFolder? = null, onDeleted: () -> Unit = {},
    icon: androidx.compose.ui.graphics.vector.ImageVector? = if (folder != null) Icons.Outlined.Folder else null,
) {
    val container = LocalAppContainer.current
    val nav = LocalNavigator.current
    var menu by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(if (selected) 12.dp else 20.dp)
    Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
        Surface(
            shape = shape,
            color = if (selected) colors.secondaryContainer else colors.surfaceContainerHigh,
            contentColor = if (selected) colors.onSecondaryContainer else colors.onSurfaceVariant,
            modifier = Modifier.height(40.dp).clip(shape).combinedClickable(
                interactionSource = null, indication = ripple(), onClick = onClick,
                onLongClick = folder?.let { { menu = true } },
            ),
        ) {
            Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                if (selected) { Icon(Icons.Filled.Check, null, Modifier.size(18.dp)); Spacer(Modifier.size(Space.s)) }
                else if (icon != null) { Icon(icon, null, Modifier.size(18.dp)); Spacer(Modifier.size(Space.s)) }
                Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (folder != null) DropdownMenu(menu, { menu = false }, shape = MaterialTheme.shapes.large) {
            DropdownMenuItem(text = { Text("Rename") }, leadingIcon = { Icon(Icons.Outlined.DriveFileRenameOutline, null) }, onClick = { menu = false; renaming = true })
            DropdownMenuItem(
                text = { Text("Delete folder", color = colors.error) }, leadingIcon = { Icon(Icons.Outlined.Delete, null, tint = colors.error) },
                onClick = { menu = false; deleting = true },
            )
        }
    }
    if (renaming && folder != null) FolderNameDialog("Rename folder", folder.name, onDismiss = { renaming = false }) { name ->
        container.appScope.launch {
            runCatching { container.repo.renameBookmarkFolder(folder.id, name) }
                .onSuccess { container.bookmarkFolders.set(container.bookmarkFolders.folders.value.map { if (it.id == folder.id) it.copy(name = name) else it }) }
                .onFailure { nav.showMessage(it.message ?: "Couldn't rename the folder") }
        }
    }
    if (deleting && folder != null) AlertDialog(
        onDismissRequest = { deleting = false },
        icon = { Icon(Icons.Outlined.Delete, null) },
        title = { Text("Delete ${folder.name}?") },
        text = { Text("The posts stay in your bookmarks.") },
        confirmButton = {
            TextButton(onClick = {
                deleting = false
                container.appScope.launch {
                    runCatching { container.repo.deleteBookmarkFolder(folder.id) }
                        .onSuccess { container.bookmarkFolders.set(container.bookmarkFolders.folders.value.filter { it.id != folder.id }); onDeleted() }
                        .onFailure { nav.showMessage(it.message ?: "Couldn't delete the folder") }
                }
            }) { Text("Delete", color = colors.error) }
        },
        dismissButton = { TextButton(onClick = { deleting = false }) { Text("Cancel") } },
    )
}

@Composable
private fun FolderNameDialog(title: String, initial: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Outlined.Folder, null) },
        title = { Text(title) },
        text = {
            OutlinedTextField(name, { name = it.take(25) }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        },
        confirmButton = { TextButton(onClick = { onDismiss(); onSave(name.trim()) }, enabled = name.isNotBlank()) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/**
 * The folder picker for a post just bookmarked ("Add to folder" in the snackbar). Shown by the
 * shell whenever [com.grabsterstudios.materialx.data.BookmarkFoldersState.pickFor] is set.
 */
@Composable
fun FolderPickerHost() {
    val container = LocalAppContainer.current
    val nav = LocalNavigator.current
    val post by container.bookmarkFolders.pickFor.collectAsStateWithLifecycle()
    val folders by container.bookmarkFolders.folders.collectAsStateWithLifecycle()
    val p: Post = post ?: return
    var creating by remember { mutableStateOf(false) }
    fun add(f: BookmarkFolder) {
        container.bookmarkFolders.pickFor.value = null
        container.appScope.launch {
            runCatching { container.repo.setInBookmarkFolder(f.id, p.id, true) }
                .onSuccess { nav.showMessage("Added to ${f.name}") }
                .onFailure { nav.showMessage(it.message ?: "Couldn't add to ${f.name}") }
        }
    }
    ModalBottomSheet(scrimColor = scrimColor(), onDismissRequest = { container.bookmarkFolders.pickFor.value = null }) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = Space.l)) {
            Text("Add to folder", style = MaterialTheme.typography.headlineSmallEmphasized, modifier = Modifier.padding(horizontal = Space.l))
            LazyColumn(Modifier.heightIn(max = 420.dp), contentPadding = PaddingValues(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                items(folders, key = { it.id }) { f ->
                    Surface(
                        onClick = { add(f) }, color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = Space.page),
                    ) {
                        Row(Modifier.padding(16.dp).heightIn(min = 32.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Folder, null)
                            Text(f.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = Space.m))
                        }
                    }
                }
            }
            TextButton(onClick = { creating = true }, modifier = Modifier.padding(horizontal = Space.flush).heightIn(min = 48.dp)) {
                Icon(Icons.Outlined.Add, null, Modifier.size(18.dp)); Spacer(Modifier.size(8.dp)); Text("New folder")
            }
        }
    }
    if (creating) FolderNameDialog("New folder", "", onDismiss = { creating = false }) { name ->
        container.appScope.launch {
            runCatching { container.repo.createBookmarkFolder(name) ?: error("X didn't make the folder") }
                .onSuccess { f -> container.bookmarkFolders.set(folders + f); add(f) }
                .onFailure { nav.showMessage(it.message ?: "Couldn't make the folder") }
        }
    }
}
