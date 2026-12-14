package com.grabsterstudios.materialx.ui.lists

import android.content.ClipData
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.model.XList
import com.grabsterstudios.materialx.network.ListPeople
import com.grabsterstudios.materialx.network.list
import com.grabsterstudios.materialx.network.listPosts
import com.grabsterstudios.materialx.network.setListFollowed
import com.grabsterstudios.materialx.ui.common.compactCount
import com.grabsterstudios.materialx.ui.nav.ListMembersKey
import com.grabsterstudios.materialx.ui.nav.LocalBottomInset
import com.grabsterstudios.materialx.ui.nav.LocalNavigator
import com.grabsterstudios.materialx.ui.nav.ProfileKey
import com.grabsterstudios.materialx.ui.nav.WebKey
import com.grabsterstudios.materialx.ui.post.Avatar
import com.grabsterstudios.materialx.ui.profile.FloatingBack
import com.grabsterstudios.materialx.ui.profile.StatusBarScrim
import com.grabsterstudios.materialx.ui.timeline.TimelineList
import com.grabsterstudios.materialx.ui.timeline.rememberTimeline
import kotlinx.coroutines.launch

/**
 * One list: banner, name, owner, description, members and followers, Follow (or Edit for your
 * own) and Pin to Home, then its posts, newest first.
 */
@Composable
fun ListScreen(id: String) {
    val container = LocalAppContainer.current
    val nav = LocalNavigator.current
    val changes by container.lists.changes.collectAsStateWithLifecycle()
    var result by remember(id) { mutableStateOf<Result<XList?>?>(null) }
    LaunchedEffect(id, changes) { result = runCatching { container.repo.list(id) } }
    val posts = rememberTimeline("list-$id") { c -> container.repo.listPosts(id, c) }
    var editing by remember { mutableStateOf(false) }

    Box {
        TimelineList(
            posts, rememberLazyListState(),
            contentPadding = PaddingValues(bottom = LocalBottomInset.current),
            emptyText = "No posts here yet. Posts from the list's members show up here.",
            header = {
                item("header") {
                    Box {
                        when (val r = result) {
                            null -> Box(Modifier.fillMaxWidth().statusBarsPadding().padding(48.dp), Alignment.Center) { LoadingIndicator() }
                            else -> r.getOrNull()?.let { l -> ListHeader(l, onEdit = { editing = true }) }
                                ?: Column(Modifier.fillMaxWidth().statusBarsPadding().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        r.exceptionOrNull()?.message ?: "This list isn't available.",
                                        textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    OutlinedButton(onClick = { nav.open(WebKey("https://x.com/i/lists/$id", "List")) }, modifier = Modifier.padding(top = 12.dp)) {
                                        Text("Open on X")
                                    }
                                }
                        }
                        FloatingBack(nav::back)
                    }
                }
            },
        )
        StatusBarScrim()
    }

    val l = result?.getOrNull()
    if (editing && l != null) ListEditorSheet(existing = l, onDismiss = { editing = false }, onDeleted = { nav.back() })
}

@Composable
private fun ListHeader(initial: XList, onEdit: () -> Unit) {
    val container = LocalAppContainer.current
    val nav = LocalNavigator.current
    val haptics = LocalHapticFeedback.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var following by remember(initial.id) { mutableStateOf(initial.following) }
    var busy by remember { mutableStateOf(false) }
    val own = isOwn(initial)
    val followers = initial.subscriberCount + (if (following && !initial.following) 1 else if (!following && initial.following) -1 else 0)
    val l = initial.copy(subscriberCount = followers.coerceAtLeast(0))

    Column(Modifier.fillMaxWidth()) {
        ListBanner(l, Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp).aspectRatio(3f), RoundedCornerShape(32.dp))
        Column(Modifier.padding(horizontal = 20.dp).padding(top = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(l.name, style = MaterialTheme.typography.headlineMediumEmphasized, modifier = Modifier.weight(1f, fill = false))
                if (l.isPrivate) Icon(Icons.Outlined.Lock, "Private", Modifier.padding(start = 8.dp).size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            l.owner?.let { owner ->
                TextButton(
                    onClick = { nav.open(ProfileKey(owner.handle)) },
                    contentPadding = PaddingValues(horizontal = 0.dp),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Avatar(owner, 24.dp, clickable = false)
                    Spacer(Modifier.size(8.dp))
                    Text(owner.name, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                    Text(" @${owner.handle}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            l.description?.let { Text(it, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(bottom = 4.dp)) }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                CountButton(l.memberCount, "Members") { nav.open(ListMembersKey(l.id, ListPeople.Members.name)) }
                CountButton(l.subscriberCount, "Followers") { nav.open(ListMembersKey(l.id, ListPeople.Followers.name)) }
            }
            Row(Modifier.padding(top = 6.dp, bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (own) {
                    FilledTonalButton(onClick = onEdit, shapes = ButtonDefaults.shapes(), modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Outlined.Edit, null, Modifier.size(18.dp)); Spacer(Modifier.size(8.dp)); Text("Edit list")
                    }
                } else {
                    ToggleButton(
                        checked = following,
                        onCheckedChange = { follow ->
                            if (busy) return@ToggleButton
                            busy = true
                            following = follow
                            haptics.performHapticFeedback(if (follow) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
                            scope.launch {
                                runCatching { container.repo.setListFollowed(l.id, follow) }
                                    .onSuccess { container.lists.changed() }
                                    .onFailure { following = !follow; nav.showMessage(it.message ?: "Couldn't ${if (follow) "follow" else "unfollow"} the list") }
                                busy = false
                            }
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Icon(if (following) Icons.Filled.Check else Icons.Outlined.Add, null, Modifier.size(18.dp))
                        Spacer(Modifier.size(8.dp))
                        Text(if (following) "Following" else "Follow")
                    }
                }
                PinButton(l)
                IconButton(
                    onClick = {
                        scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("link", "https://x.com/i/lists/${l.id}"))) }
                        nav.showMessage("Link copied")
                    },
                ) { Icon(Icons.Outlined.ContentCopy, "Copy link") }
            }
        }
    }
}

@Composable
private fun CountButton(n: Long, label: String, onClick: () -> Unit) {
    TextButton(onClick = onClick, contentPadding = PaddingValues(horizontal = 4.dp), modifier = Modifier.heightIn(min = 48.dp)) {
        Text(compactCount(n, showZero = true), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
        Text(" $label", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
