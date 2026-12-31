package com.grabsterstudios.materialx.ui.timeline

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.SideEffect
import com.grabsterstudios.materialx.ui.compose.ownSending
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import kotlinx.coroutines.delay
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.model.Post
import com.grabsterstudios.materialx.adblock.FilterRule
import com.grabsterstudios.materialx.model.TimelineItem
import com.grabsterstudios.materialx.ui.filters.Collapsible
import com.grabsterstudios.materialx.model.User
import com.grabsterstudios.materialx.ui.nav.LocalNavigator
import com.grabsterstudios.materialx.ui.nav.PostKey
import com.grabsterstudios.materialx.ui.nav.ProfileKey
import com.grabsterstudios.materialx.ui.nav.SearchKey
import com.grabsterstudios.materialx.ui.post.Avatar
import com.grabsterstudios.materialx.ui.post.PostCard
import com.grabsterstudios.materialx.ui.post.VerifiedBadge
import com.grabsterstudios.materialx.ui.post.CardPosition
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.Surface
import androidx.compose.material3.toShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.remember
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import com.grabsterstudios.materialx.data.send.SendState
import com.grabsterstudios.materialx.designsystem.LocalBrandInk
import com.grabsterstudios.materialx.ui.communities.CommunityRow
import com.grabsterstudios.materialx.ui.nav.LocalListViewport
import com.grabsterstudios.materialx.ui.nav.KeyCursor
import com.grabsterstudios.materialx.ui.nav.KeyList
import com.grabsterstudios.materialx.ui.nav.LocalSelectedPostId
import com.grabsterstudios.materialx.ui.post.PostCache
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Renders a [TimelineViewModel] state: pull-to-refresh with the expressive indicator, infinite
 * scroll, inline errors with retry. [header] goes above the items (profile header, tabs...).
 * [focal] marks the post a detail screen is about, so its ancestors get thread connectors.
 */
@Composable
fun TimelineList(
    vm: TimelineViewModel,
    listState: LazyListState,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    refreshable: Boolean = true,
    focal: String? = null,
    focalContent: (@Composable (Post, CardPosition) -> Unit)? = null,
    emptyText: String = "Nothing to see here yet.",
    /** Your own posts on their way and just sent show on top (Home, your profile; D61). */
    ownPosts: Boolean = false,
    header: (LazyListScope.() -> Unit)? = null,
) {
    val state by vm.state.collectAsStateWithLifecycle()
    // Posts deleted from the app drop out of every list immediately.
    val deletedNow by LocalAppContainer.current.deletedPosts.collectAsStateWithLifecycle()
    // Posts taken out of the bookmark folder on screen count as gone here too.
    val folder = com.grabsterstudios.materialx.ui.bookmarks.LocalBookmarkFolder.current
    val outOfFolder by LocalAppContainer.current.dismissals.outOfFolder.collectAsStateWithLifecycle()
    val deleted = if (folder == null) deletedNow else deletedNow + outOfFolder.filter { it.startsWith(folder.id + ":") }.map { it.substringAfter(':') }
    val s = if (deleted.isEmpty()) state else state.copy(items = state.items.mapNotNull { item ->
        when (item) {
            is TimelineItem.PostItem -> item.takeUnless { it.post.id in deleted || it.post.repostOf?.id in deleted }
            is TimelineItem.Thread -> item.posts.filter { it.id !in deleted }.takeIf { it.isNotEmpty() }?.let { item.copy(posts = it) }
            else -> item
        }
    })

    LaunchedEffect(listState, vm) {
        snapshotFlow {
            val info = listState.layoutInfo
            ((info.visibleItemsInfo.lastOrNull()?.index ?: 0) >= info.totalItemsCount - 8) to info.totalItemsCount
        }.distinctUntilChanged().collect { (nearEnd, _) -> if (nearEnd) vm.loadMore() }
    }

    PreloadPictures(listState, s.items, s.collapsed.keys)

    // A refresh replaces the list: land on the newest post instead of wherever the old offset falls.
    // Only for a refresh that happened since this list last showed: coming back to the list (from
    // a post, another tab) must keep the reader's place.
    LaunchedEffect(listState, vm) {
        vm.state.map { it.generation }.distinctUntilChanged().collect { if (vm.takeRefresh()) listState.scrollToItem(0) }
    }

    // Two-pane: the post just opened on the right stays exactly where it was while this column
    // narrows (its text reflows, so without this it would drift off under the finger).
    val selected = LocalSelectedPostId.current
    val anchor = remember { arrayOfNulls<Pair<Any, Int>>(1) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(selected) {
        anchor[0] = selected?.let { id ->
            val key = s.items.firstOrNull { it is TimelineItem.PostItem && it.post.id == id || it is TimelineItem.Thread && it.posts.any { p -> p.id == id } }?.key
            listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }?.let { it.key to it.offset }
        }
    }
    // Only a finger on the list cancels the anchor (our own scrollToItem also counts as scrolling).
    LaunchedEffect(listState) {
        listState.interactionSource.interactions.collect { if (it is DragInteraction.Start) { anchor[0] = null; KeyCursor.postId = null } }
    }
    val keepAnchor = Modifier.onSizeChanged {
        val (key, offset) = anchor[0] ?: return@onSizeChanged
        val index = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }?.index
            ?: listState.layoutInfo.totalItemsCount.let { _ -> return@onSizeChanged }
        scope.launch { listState.scrollToItem(index, -offset) }
    }

    // Where this list shows on screen: a post morphing out of or back into one of its cards is
    // clipped to it, so it never passes over the header above the list (see sharedPost).
    val viewport = remember { mutableStateOf(Rect.Zero) }
    // J and K on a keyboard walk this list while it's on screen (D80).
    val keyItems = androidx.compose.runtime.rememberUpdatedState(s.items)
    val inDetail = com.grabsterstudios.materialx.ui.nav.LocalPaneRole.current == com.grabsterstudios.materialx.ui.nav.PaneRole.Detail
    androidx.compose.runtime.DisposableEffect(listState, inDetail) {
        val l = KeyList(listState, inDetail, { viewport.value }, { keyItems.value })
        KeyCursor.add(l)
        onDispose { KeyCursor.remove(l) }
    }
    val sender = LocalAppContainer.current.sender
    // Another account's post on its way shows in the pill, not among this one's (D88).
    val active = LocalAppContainer.current.accounts.state.collectAsStateWithLifecycle().value.active?.id
    val outgoing = sender.outgoing.collectAsStateWithLifecycle().value.filter { it.draft.accountId == active }
    val sentPosts by sender.sent.collectAsStateWithLifecycle()
    // A post of yours going out (or just out) while you're at the top: shown, not slipped in above.
    val newestOwn = if (!ownPosts) null else outgoing.firstOrNull { it.draft.replyToId == null && it.state !is SendState.Failed }?.draft?.id
        ?: sentPosts.firstOrNull()?.id
    LaunchedEffect(newestOwn) {
        // Once per post: coming back to the list must not scroll it up again.
        if (newestOwn != null && vm.takeOwn(newestOwn) && listState.firstVisibleItemIndex <= 2) listState.animateScrollToItem(0)
    }
    val present = remember(s.items, ownPosts) {
        if (!ownPosts) emptySet() else s.items.flatMap { item ->
            when (item) {
                is TimelineItem.PostItem -> listOfNotNull(item.post.id, item.post.repostOf?.id)
                is TimelineItem.Thread -> item.posts.map { it.id }
                else -> emptyList()
            }
        }.toSet()
    }
    val list = @Composable {
        CompositionLocalProvider(LocalListViewport provides viewport) {
        LazyColumn(state = listState, contentPadding = contentPadding, modifier = Modifier.fillMaxSize().then(keepAnchor).scrollMotionBlur(listState)
            .onGloballyPositioned { viewport.value = it.boundsInWindow() }, verticalArrangement = Arrangement.Top) {
            header?.invoke(this)
            // With the cards' own 4dp, the first one sits 12dp down: the same as its sides.
            item("top-gap", contentType = "top-gap") { Spacer(Modifier.height(8.dp)) }
            if (ownPosts) ownSending(outgoing, sentPosts.filter { it.id !in deleted }, present) { p ->
                TimelineRow(TimelineItem.PostItem("sent-${p.id}", p), isAncestor = false, firstAncestor = false, isFocal = false, hasAncestors = false, focalContent = null)
            }
            when {
                s.initialLoading -> item("loading") { CenterBox { LoadingIndicator() } }
                s.items.isEmpty() && s.error != null -> item("error") { ErrorBox(s.error) { vm.retry() } }
                s.items.isEmpty() -> item("empty") {
                    CenterBox { Text(emptyText, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center) }
                }
            }
            val focalIndex = focal?.let { id -> s.items.indexOfFirst { it is TimelineItem.PostItem && it.post.id == id } } ?: -1
            itemsIndexed(s.items, key = { _, it -> it.key }, contentType = { _, it -> it::class }) { i, item ->
                // No fade-out: during a refresh the outgoing items would linger semi-transparent
                // underneath the incoming ones ("content under content").
                Box(Modifier.animateItem(fadeInSpec = MaterialTheme.motionScheme.defaultEffectsSpec(), placementSpec = MaterialTheme.motionScheme.defaultSpatialSpec(), fadeOutSpec = null)) {
                    TimelineRow(item, isAncestor = i < focalIndex, firstAncestor = i == 0, isFocal = i == focalIndex, hasAncestors = focalIndex > 0, focalContent = focalContent, collapsed = s.collapsed)
                }
            }
            if (s.items.isNotEmpty()) {
                when {
                    s.appending -> item("append") { Box(Modifier.fillMaxWidth().padding(24.dp), Alignment.Center) { LoadingIndicator() } }
                    s.error != null -> item("append-error") {
                        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(s.error, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                            OutlinedButton(onClick = { vm.retry() }) { Text("Retry") }
                        }
                    }
                }
            }
        }
        }
    }

    if (refreshable) {
        PullToRefreshBox(isRefreshing = s.refreshing, onRefresh = { vm.refresh() }, modifier = modifier) { list() }
    } else Box(modifier) { list() }
}

@Composable
private fun TimelineRow(
    item: TimelineItem, isAncestor: Boolean, firstAncestor: Boolean, isFocal: Boolean, hasAncestors: Boolean,
    focalContent: (@Composable (Post, CardPosition) -> Unit)?,
    collapsed: Map<String, FilterRule> = emptyMap(),
) {
    // One of your filters collapsed it (D76): a slim row until you ask to see it.
    val hidden = if (collapsed.isEmpty()) null else when (item) {
        is TimelineItem.PostItem -> item.post
        is TimelineItem.Thread -> item.posts.firstOrNull { it.id in collapsed }
        else -> null
    }?.takeIf { it.id in collapsed }
    if (hidden != null) {
        Collapsible(hidden, collapsed[hidden.id]) { TimelineRow(item, isAncestor, firstAncestor, isFocal, hasAncestors, focalContent) }
        return
    }
    val dismissals = LocalAppContainer.current.dismissals
    val dismissed = dismissals.notInterested.collectAsStateWithLifecycle().value
    when (item) {
        is TimelineItem.PostItem -> when {
            item.post.id in dismissed -> NotInterestedRow(dismissed.getValue(item.post.id).confirmation) { dismissals.undo(item.post.id) }
            isFocal && focalContent != null -> focalContent(item.post, if (hasAncestors) CardPosition.Last else CardPosition.Single)
            isAncestor -> PostCard(item.post, position = if (firstAncestor) CardPosition.First else CardPosition.Middle)
            else -> PostCard(item.post, socialContext = item.socialContext)
        }
        // A reply chain is one connected group of cards.
        is TimelineItem.Thread -> Column {
            item.posts.forEachIndexed { i, p ->
                val pos = when {
                    item.posts.size == 1 -> CardPosition.Single
                    i == 0 -> CardPosition.First
                    i == item.posts.lastIndex -> CardPosition.Last
                    else -> CardPosition.Middle
                }
                PostCard(p, position = pos)
            }
        }
        is TimelineItem.UserItem -> UserRow(item.user)
        is TimelineItem.Trend -> TrendRow(item)
        is TimelineItem.Notification -> NotificationRow(item)
        is TimelineItem.CommunityItem -> CommunityRow(item.community)
        is TimelineItem.ListItem -> com.grabsterstudios.materialx.ui.lists.ListRow(item.list)
        is TimelineItem.Unsupported -> Unit
    }
}

/** What's left of a post you weren't interested in: X's thanks, and Undo. */
@Composable
private fun NotInterestedRow(confirmation: String?, onUndo: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.extraLarge,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
    ) {
        Row(Modifier.padding(start = 20.dp, end = 8.dp, top = 4.dp, bottom = 4.dp).heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                confirmation?.takeIf { it.isNotBlank() } ?: "Thanks. You'll see fewer posts like this.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f),
            )
            androidx.compose.material3.TextButton(onClick = onUndo, modifier = Modifier.heightIn(min = 48.dp)) { Text("Undo") }
        }
    }
}

@Composable
fun UserRow(user: User, modifier: Modifier = Modifier) {
    val nav = LocalNavigator.current
    SideEffect { PostCache.putUser(user) }
    Surface(
        onClick = { nav.open(ProfileKey(user.handle)) },
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(user, 52.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(user.name, style = MaterialTheme.typography.titleMediumEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    VerifiedBadge(user.verification)
                }
                Text("@${user.handle}", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
                user.bio?.takeIf { it.isNotBlank() }?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
                }
            }
            Spacer(Modifier.width(8.dp))
            com.grabsterstudios.materialx.ui.lists.LocalUserTrailing.current?.invoke(user) ?: FollowButton(user)
        }
    }
}

/** Follow / Following toggle with optimistic state shared app-wide; morphs shape when toggled. */
@Composable
fun FollowButton(user: User, modifier: Modifier = Modifier) {
    val interactions = LocalAppContainer.current.interactions
    val follows by interactions.follows.collectAsStateWithLifecycle()
    val following = follows[user.id] ?: user.following
    ToggleButton(
        checked = following,
        onCheckedChange = { interactions.toggleFollow(user) },
        // "Follow" is the call to action (filled primary, or X's ink on the X palette); "Following"
        // settles into a tonal, squarer chip.
        colors = ToggleButtonDefaults.colors(
            containerColor = LocalBrandInk.current?.container ?: MaterialTheme.colorScheme.primary,
            contentColor = LocalBrandInk.current?.onContainer ?: MaterialTheme.colorScheme.onPrimary,
            checkedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
            checkedContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ),
        modifier = modifier.heightIn(min = 40.dp),
    ) { Text(if (following) "Following" else if (user.followedBy) "Follow back" else "Follow") }
}

@Composable
internal fun TrendRow(t: TimelineItem.Trend) {
    val nav = LocalNavigator.current
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = { nav.open(SearchKey(t.query ?: t.name)) },
        shape = MaterialTheme.shapes.extraLarge,
        color = scheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
    ) {
        Row(Modifier.heightIn(min = 72.dp).padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            // Ranked trends lead with their place in a playful shape; the top three stand out.
            t.rank?.let { rank ->
                val top = rank.toIntOrNull()?.let { it <= 3 } == true
                Box(
                    Modifier.size(44.dp).clip(MaterialShapes.Cookie7Sided.toShape())
                        .background(if (top) scheme.tertiaryContainer else scheme.surfaceContainerHighest),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        rank, style = MaterialTheme.typography.titleMediumEmphasized,
                        color = if (top) scheme.onTertiaryContainer else scheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(16.dp))
            }
            Column(Modifier.weight(1f)) {
                // News stories: who's posting about it (a small facepile) beside the context line.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (t.faces.isNotEmpty()) {
                        Box(Modifier.padding(end = 8.dp)) {
                            t.faces.take(3).forEachIndexed { i, url ->
                                coil3.compose.AsyncImage(
                                    url, null, contentScale = ContentScale.Crop,
                                    modifier = Modifier.padding(start = (i * 14).dp).size(22.dp).clip(CircleShape)
                                        .border(1.5.dp, scheme.surfaceContainer, CircleShape).background(scheme.surfaceContainerHighest),
                                )
                            }
                        }
                    }
                    t.context?.let { Text(it, style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
                Text(t.name, style = MaterialTheme.typography.titleMediumEmphasized, maxLines = 3, overflow = TextOverflow.Ellipsis)
                t.postCount?.let { Text(it, style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant) }
            }
            t.imageUrl?.let { url ->
                Spacer(Modifier.width(12.dp))
                coil3.compose.AsyncImage(
                    url.replace("name=orig", "name=small"), null, contentScale = ContentScale.Crop,
                    modifier = Modifier.size(84.dp).clip(MaterialTheme.shapes.large).background(scheme.surfaceContainerHighest),
                )
            }
        }
    }
}

/** Notification cards lead with a playful shaped badge (heart cookie, repost clover, follow sun...). */
@Composable
private fun NotificationRow(n: TimelineItem.Notification) {
    val nav = LocalNavigator.current
    val scheme = MaterialTheme.colorScheme
    data class Badge(val icon: ImageVector, val shape: Shape, val bg: Color, val fg: Color)
    val badge = when {
        n.icon?.contains("heart") == true -> Badge(Icons.Filled.Favorite, MaterialShapes.Cookie9Sided.toShape(), scheme.tertiaryContainer, scheme.onTertiaryContainer)
        n.icon?.contains("retweet") == true -> Badge(Icons.Filled.Repeat, MaterialShapes.Clover4Leaf.toShape(), scheme.secondaryContainer, scheme.onSecondaryContainer)
        n.icon?.contains("person") == true -> Badge(Icons.Filled.Person, MaterialShapes.Sunny.toShape(), scheme.primaryContainer, scheme.onPrimaryContainer)
        n.icon?.contains("star") == true || n.icon?.contains("milestone") == true ->
            Badge(Icons.Filled.Star, MaterialShapes.SoftBurst.toShape(), scheme.tertiary, scheme.onTertiary)
        else -> Badge(Icons.Filled.Notifications, MaterialShapes.Pentagon.toShape(), scheme.surfaceContainerHighest, scheme.onSurface)
    }
    // Marked unread in the app (long-press): a dot and a tinted card until it's opened again.
    val container = LocalAppContainer.current
    val unread = n.unreadKey in container.localUnread.collectAsStateWithLifecycle().value
    // New on X (unread there): a small "New" chip and a lighter tint, until you open it.
    var opened by rememberSaveable(n.unreadKey) { mutableStateOf(false) }
    val xNew = n.xUnread && !opened
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var menu by remember { mutableStateOf(false) }
    fun setUnread(value: Boolean) = scope.launch {
        container.settings.setLocalUnread(n.unreadKey, value)
        if (value && container.settings.takeUnreadHint()) {
            nav.showMessage("Unread is a MaterialX feature: on X this notification stays read.")
        }
    }
    val shape = MaterialTheme.shapes.extraLarge
    Surface(
        shape = shape,
        color = when { unread -> scheme.secondaryContainer; xNew -> scheme.surfaceContainerHighest; else -> scheme.surfaceContainer },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp).clip(shape)
            .combinedClickable(
                onClick = {
                    if (unread) setUnread(false)
                    opened = true
                    n.post?.let { nav.open(PostKey(it.id)) } ?: n.users.firstOrNull()?.let { nav.open(ProfileKey(it.handle)) }
                },
                onLongClick = { haptics.performHapticFeedback(HapticFeedbackType.LongPress); menu = true },
                onLongClickLabel = if (unread) "Mark as read" else "Mark as unread",
            ),
    ) {
        Box {
        DropdownMenu(menu, { menu = false }, shape = MaterialTheme.shapes.large) {
            DropdownMenuItem(
                text = { Text(if (unread) "Mark as read" else "Mark as unread") },
                leadingIcon = { Icon(if (unread) Icons.Filled.Notifications else Icons.Outlined.NotificationsActive, null) },
                onClick = { menu = false; setUnread(!unread) },
            )
        }
        if (xNew && !unread) {
            Surface(
                shape = CircleShape, color = scheme.primaryContainer, contentColor = scheme.onPrimaryContainer,
                modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
            ) { Text("New", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)) }
        }
        if (unread) {
            Box(Modifier.align(Alignment.TopEnd).padding(14.dp).size(10.dp).clip(CircleShape).background(scheme.primary).semantics { contentDescription = "Unread" })
        }
        Row(Modifier.padding(16.dp)) {
            Box(Modifier.size(44.dp).clip(badge.shape).background(badge.bg), contentAlignment = Alignment.Center) {
                Icon(badge.icon, null, tint = badge.fg, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                if (n.users.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy((-8).dp)) {
                        n.users.take(6).forEach { Avatar(it, 32.dp, Modifier.border(2.dp, scheme.surfaceContainer, CircleShape)) }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                Text(n.text, style = MaterialTheme.typography.titleSmall)
                n.post?.let {
                    Text(
                        it.text, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant,
                        maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }
        }
    }
}

@Composable
private fun CenterBox(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(vertical = 64.dp, horizontal = 32.dp), Alignment.Center) { content() }
}

@Composable
private fun ErrorBox(message: String, onRetry: () -> Unit) {
    CenterBox {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Outlined.ErrorOutline, null, Modifier.size(40.dp), tint = MaterialTheme.colorScheme.error)
            Text(message, textAlign = TextAlign.Center)
            Button(onClick = onRetry) { Text("Retry") }
        }
    }
}

/**
 * Puts the waiting new posts on top and jumps up to them. The jump waits until the list has laid
 * the new posts out: a jump measured on the old items leaves the old top post as the list's anchor,
 * so the new posts would land above it, out of view (D58).
 */
suspend fun showPendingAndJump(vm: TimelineViewModel, list: LazyListState) {
    val before = list.layoutInfo.totalItemsCount
    vm.showPending()
    withTimeoutOrNull(1_000) {
        snapshotFlow { list.layoutInfo.totalItemsCount }.first { it != before }
    }
    list.fastScrollToTop()
}

/**
 * "N new posts" over the top of a feed, with the faces of who posted. Springs in when
 * [TimelineViewModel.checkNewer] finds something; tapping it puts the new posts on top and
 * scrolls up to them.
 */
@Composable
fun NewPostsPill(vm: TimelineViewModel, listState: LazyListState, modifier: Modifier = Modifier, onShow: () -> Unit = {}) {
    val state by vm.state.collectAsStateWithLifecycle()
    val motion = MaterialTheme.motionScheme
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    // Kept while animating out, so the pill doesn't go blank as it leaves.
    val last = remember { arrayOf<List<TimelineItem>>(emptyList()) }
    if (state.pending.isNotEmpty()) last[0] = state.pending
    val pending = last[0]
    AnimatedVisibility(
        visible = state.pending.isNotEmpty(),
        enter = slideInVertically(motion.defaultSpatialSpec()) { -it * 2 } +
            scaleIn(motion.defaultSpatialSpec(), initialScale = 0.6f) +
            fadeIn(motion.defaultEffectsSpec()),
        exit = slideOutVertically(motion.fastSpatialSpec()) { -it * 2 } +
            fadeOut(motion.fastEffectsSpec()),
        modifier = modifier,
    ) {
        val authors = pending.mapNotNull {
            when (it) {
                is TimelineItem.PostItem -> it.post.author
                is TimelineItem.Thread -> it.posts.firstOrNull()?.author
                else -> null
            }
        }.distinctBy { it.id }.take(3)
        val count = pending.size
        // After a few seconds it tucks into a small arrow + count so it isn't in the way; more
        // posts arriving open it out again.
        var compact by remember { mutableStateOf(false) }
        LaunchedEffect(count) {
            compact = false
            delay(NEW_POSTS_COMPACT_MS)
            compact = true
        }
        val scheme = MaterialTheme.colorScheme
        val color by animateColorAsState(if (compact) scheme.primaryContainer else scheme.primary, motion.defaultEffectsSpec(), label = "pillColor")
        val content by animateColorAsState(if (compact) scheme.onPrimaryContainer else scheme.onPrimary, motion.defaultEffectsSpec(), label = "pillContent")
        val shadow by animateDpAsState(if (compact) 3.dp else 6.dp, motion.defaultEffectsSpec(), label = "pillShadow")
        // The visible pill shrinks to 40dp; the touch area around it stays 48dp.
        Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
            Surface(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                    onShow()
                    scope.launch { showPendingAndJump(vm, listState) }
                },
                shape = CircleShape,
                color = color,
                contentColor = content,
                shadowElevation = shadow,
                modifier = Modifier.animateContentSize(motion.defaultSpatialSpec()),
            ) {
                Row(
                    Modifier.heightIn(min = if (compact) 40.dp else 48.dp)
                        .padding(start = if (compact) 10.dp else 8.dp, end = if (compact) 14.dp else 18.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.ArrowUpward, null, Modifier.padding(start = 4.dp, end = 6.dp).size(20.dp))
                    AnimatedVisibility(
                        !compact,
                        enter = fadeIn(motion.defaultEffectsSpec()) + expandHorizontally(motion.defaultSpatialSpec()),
                        exit = fadeOut(motion.fastEffectsSpec()) + shrinkHorizontally(motion.defaultSpatialSpec()),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box {
                                authors.forEachIndexed { i, u ->
                                    Box(
                                        Modifier.padding(start = (i * 20).dp).size(32.dp).clip(CircleShape)
                                            .border(2.dp, scheme.primary, CircleShape),
                                    ) { Avatar(u, 32.dp, clickable = false) }
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                        }
                    }
                    // The number stays; the words fold away with the faces.
                    Text("$count", style = MaterialTheme.typography.labelLargeEmphasized, maxLines = 1, softWrap = false)
                    AnimatedVisibility(
                        !compact,
                        enter = fadeIn(motion.defaultEffectsSpec()) + expandHorizontally(motion.defaultSpatialSpec()),
                        exit = fadeOut(motion.fastEffectsSpec()) + shrinkHorizontally(motion.defaultSpatialSpec()),
                    ) {
                        Text(
                            if (count == 1) " new post" else " new posts",
                            style = MaterialTheme.typography.labelLargeEmphasized, maxLines = 1, softWrap = false,
                        )
                    }
                }
            }
        }
    }
}

/** How long the new posts pill shows in full before tucking into its small form. */
private const val NEW_POSTS_COMPACT_MS = 4_000L
