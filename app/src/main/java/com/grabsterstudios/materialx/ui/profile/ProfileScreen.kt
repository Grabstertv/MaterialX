package com.grabsterstudios.materialx.ui.profile

import com.grabsterstudios.materialx.designsystem.Space
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.grabsterstudios.materialx.adblock.FilterScope
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.model.TimelineItem
import com.grabsterstudios.materialx.model.User
import com.grabsterstudios.materialx.network.knownFollowers
import com.grabsterstudios.materialx.network.likedPosts
import com.grabsterstudios.materialx.network.userHighlights
import com.grabsterstudios.materialx.network.userReposts
import com.grabsterstudios.materialx.ui.common.RichText
import com.grabsterstudios.materialx.ui.common.compactCount
import com.grabsterstudios.materialx.ui.common.displayUrl
import com.grabsterstudios.materialx.ui.common.joinedDate
import com.grabsterstudios.materialx.ui.nav.LocalBottomInset
import com.grabsterstudios.materialx.ui.nav.LocalNavigator
import com.grabsterstudios.materialx.ui.post.Avatar
import com.grabsterstudios.materialx.ui.nav.sharedProfileAvatar
import com.grabsterstudios.materialx.ui.post.VerifiedBadge
import com.grabsterstudios.materialx.ui.timeline.FollowButton
import com.grabsterstudios.materialx.ui.timeline.TimelineList
import com.grabsterstudios.materialx.ui.timeline.rememberTimeline
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.LaunchedEffect
import com.grabsterstudios.materialx.designsystem.ContentTabs
import com.grabsterstudios.materialx.slop.AccountLabel
import com.grabsterstudios.materialx.slop.SlopRules
import com.grabsterstudios.materialx.ui.nav.EditProfileKey
import com.grabsterstudios.materialx.ui.nav.FollowListKey
import com.grabsterstudios.materialx.ui.nav.ProfileOrigin
import com.grabsterstudios.materialx.ui.post.PostCache
import androidx.compose.material.icons.filled.Search
import com.grabsterstudios.materialx.ui.nav.SearchKey
import com.grabsterstudios.materialx.ui.slop.LocalSlopSheet
import com.grabsterstudios.materialx.ui.slop.ProfileSlopAlert
import com.grabsterstudios.materialx.ui.slop.SlopPill
import com.grabsterstudios.materialx.ui.slop.SlopTarget

private enum class ProfileTab(val label: String) { Posts("Posts"), Replies("Replies"), Media("Media"),
    Reposts("Reposts"), Highlights("Highlights"), Likes("Likes") }

/** Highlights only shows when there are some, Likes only on your own profile (X keeps other people's private). */
private fun tabsFor(user: User, mine: Boolean) = ProfileTab.entries.filter {
    when (it) { ProfileTab.Highlights -> user.highlightsCount > 0; ProfileTab.Likes -> mine; else -> true }
}

@Composable
fun ProfileScreen(handle: String, isRoot: Boolean = false) {
    val container = LocalAppContainer.current
    val nav = LocalNavigator.current
    val edits by container.profileEdits.collectAsStateWithLifecycle()
    // Reloads after a profile edit, keeping the old header on screen meanwhile.
    val result by produceState<Result<User?>?>(null, handle, edits) { value = runCatching { container.repo.userByHandle(handle) } }
    // Shown at once from what's already on screen (the post's author, the signed-in account), so
    // the page has its header from the first frame of the expand instead of a blank spinner.
    val seed = remember(handle) {
        container.viewer.value?.takeIf { it.handle.equals(handle, ignoreCase = true) }
            ?: PostCache.user(handle)
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        val user = result?.getOrNull() ?: seed.takeIf { result == null }
        when {
            result == null && user == null -> LoadingIndicator(Modifier.align(Alignment.Center))
            user == null -> Text(
                result?.exceptionOrNull()?.message ?: "This account doesn't exist",
                Modifier.align(Alignment.Center).padding(32.dp),
            )
            else -> ProfileContent(user, isRoot)
        }
        if (user == null && !isRoot) {
            IconButton(onClick = nav::back, modifier = Modifier.statusBarsPadding()) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
        }
    }
}

@Composable
private fun ProfileContent(user: User, isRoot: Boolean) {
    val repo = LocalAppContainer.current.repo
    val nav = LocalNavigator.current
    val scope = rememberCoroutineScope()
    var tab by rememberSaveable { mutableStateOf(ProfileTab.Posts) }
    val container = LocalAppContainer.current
    val mine = container.viewer.collectAsStateWithLifecycle().value?.id == user.id
    val tabs = tabsFor(user, mine)
    LaunchedEffect(tabs) { if (tab !in tabs) tab = ProfileTab.Posts }
    // A pin or highlight changed: your own profile loads its posts again.
    val changes = if (mine) container.ownPosts.changes.collectAsStateWithLifecycle().value else 0
    val vm = rememberTimeline("profile-${user.id}-${tab.name}-$changes", scope = FilterScope.AdsOnly) { cursor ->
        when (tab) {
            ProfileTab.Posts -> repo.userPosts(user.id, cursor)
            ProfileTab.Replies -> repo.userReplies(user.id, cursor)
            ProfileTab.Media -> repo.userMedia(user.id, cursor)
            ProfileTab.Reposts -> repo.userReposts(user.id, cursor)
            ProfileTab.Highlights -> repo.userHighlights(user.id, cursor).also { page ->
                if (mine) container.ownPosts.sawHighlights(page.items.filterIsInstance<TimelineItem.PostItem>().map { it.post.id })
            }
            ProfileTab.Likes -> repo.likedPosts(user.id, cursor)
        }
    }
    val list = rememberLazyListState()
    val density = LocalDensity.current
    val barPx = with(density) { (WindowInsets.statusBars.getTop(density).toDp() + 64.dp).toPx() }
    // The in-list tabs never change size (that made the page jump). Once they reach the top bar,
    // a pinned copy is drawn above the list instead.
    val pinned by remember {
        derivedStateOf {
            val tabs = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == "tabs" }
            if (tabs != null) tabs.offset < barPx else list.firstVisibleItemIndex > 0
        }
    }
    val searchIn = { nav.open(SearchKey("from:${user.handle} ", edit = true)) }
    val selectTab: (ProfileTab) -> Unit = { t ->
        if (t != tab) {
            tab = t
            if (pinned) scope.launch { list.scrollToItem(1) }
        }
    }

    Box(Modifier.fillMaxSize()) {
        TimelineList(
            vm, list,
            contentPadding = PaddingValues(bottom = LocalBottomInset.current),
            refreshable = false,
            emptyText = if (user.isProtected && !user.following) "These posts are protected." else when (tab) {
                ProfileTab.Reposts -> "No reposts yet."
                ProfileTab.Media -> "No photos or videos yet."
                ProfileTab.Likes -> "Posts you like show up here. Only you can see them."
                else -> "No posts yet."
            },
            ownPosts = tab == ProfileTab.Posts && mine,
        ) {
            item("header") {
                // The back button rides on the banner, so it never floats over the bio.
                Box {
                    ProfileHeader(user)
                    if (!isRoot) FloatingBack(nav::back)
                    FloatingBannerButton(Icons.Filled.Search, "Search @${user.handle}'s posts", Modifier.align(Alignment.TopEnd).padding(end = Space.page + Space.s), searchIn)
                }
            }
            item("tabs") { ProfileTabs(tabs, tab, selectTab) }
        }
        AnimatedVisibility(pinned, enter = fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()), exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec())) {
            Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                Column {
                    TopAppBar(
                        title = {
                            Column {
                                Text(user.name, style = MaterialTheme.typography.titleMediumEmphasized, maxLines = 1)
                                Text("${compactCount(user.postsCount, true)} posts", style = MaterialTheme.typography.bodySmall)
                            }
                        },
                        navigationIcon = {
                            if (!isRoot) IconButton(onClick = nav::back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                        },
                        actions = { IconButton(onClick = searchIn) { Icon(Icons.Filled.Search, "Search @${user.handle}'s posts") } },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                        contentPadding = Space.bar,
                    )
                    ProfileTabs(tabs, tab, selectTab, pinned = true)
                }
            }
        }
        if (!pinned) StatusBarScrim()
    }
}

/** A translucent back button drawn over a banner. */
@Composable
fun FloatingBack(onBack: () -> Unit) = FloatingBannerButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", Modifier.padding(start = Space.page + Space.s), onBack)

@Composable
private fun FloatingBannerButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    FilledIconButton(
        onClick = onClick,
        shapes = IconButtonDefaults.shapes(),
        colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color.Black.copy(alpha = 0.5f), contentColor = Color.White),
        modifier = modifier.statusBarsPadding().padding(top = 16.dp).size(48.dp),
    ) { Icon(icon, label) }
}

/** Content scrolls under the transparent status bar; this keeps it readable. */
@Composable
fun StatusBarScrim(modifier: Modifier = Modifier) {
    Box(
        modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars)
            .background(MaterialTheme.colorScheme.surface),
    )
}


@Composable
private fun ProfileTabs(tabs: List<ProfileTab>, tab: ProfileTab, onSelect: (ProfileTab) -> Unit, pinned: Boolean = false) {
    ContentTabs(
        tabs, tab, onSelect, { it.label }, scrollable = tabs.size > 4,
        containerColor = if (pinned) Color.Transparent else MaterialTheme.colorScheme.surface,
    )
}

@Composable
private fun ProfileHeader(user: User) {
    val nav = LocalNavigator.current
    val uri = LocalUriHandler.current
    val container = LocalAppContainer.current
    val viewer by container.viewer.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxWidth()) {
        Box {
            // The banner is an inset rounded card; the round avatar overlaps its bottom edge.
            Box(
                Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = Space.page, vertical = Space.s).aspectRatio(2.6f)
                    .clip(RoundedCornerShape(32.dp)).background(MaterialTheme.colorScheme.primaryContainer),
            ) {
                user.bannerUrl?.let { AsyncImage(it, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
            }
            // The picture itself starts on the text edge, its 4dp ring outside it.
            Box(
                Modifier.align(Alignment.BottomStart).offset(x = Space.text - Space.xs, y = AVATAR_OVERHANG).size(104.dp)
                    .clip(CircleShape).background(MaterialTheme.colorScheme.surface),
                contentAlignment = Alignment.Center,
            ) { Avatar(user, 96.dp, Modifier.sharedProfileAvatar(user.handle, active = ProfileOrigin.avatarId != null), clickable = false, shape = CircleShape) }
        }
        // The button sits beside the avatar's overhang (ending level with it), so the name follows
        // the avatar directly instead of after a row of its own.
        Row(
            Modifier.fillMaxWidth().heightIn(min = AVATAR_OVERHANG).padding(horizontal = Space.text),
            horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.Bottom,
        ) {
            if (viewer?.id == user.id) {
                FilledTonalButton(
                    onClick = { nav.open(EditProfileKey) },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("Edit profile") }
            } else {
                // Add to (or take off) your lists, beside Follow.
                var addToList by remember { mutableStateOf(false) }
                FilledTonalIconButton(
                    onClick = { addToList = true },
                    shapes = IconButtonDefaults.shapes(),
                    modifier = Modifier.padding(end = Space.s).size(48.dp),
                ) { Icon(Icons.AutoMirrored.Outlined.PlaylistAdd, "Add to list") }
                FollowButton(user, Modifier.heightIn(min = 48.dp))
                if (addToList) com.grabsterstudios.materialx.ui.lists.AddToListSheet(user) { addToList = false }
            }
        }
        // One even gap you can see between every line: avatar, name, handle, bio, details and the
        // counts. Text carries empty space above its capitals and below its baseline (more the
        // bigger it is), so each gap is the same visible distance minus the space the two sides
        // already bring (measured on the Fold at the default text size).
        val trim = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both)
        var below = AVATAR_RING // the empty space the line above leaves under itself
        fun gap(above: Dp): Dp = (PROFILE_GAP - below - above).coerceAtLeast(0.dp)
        Column(Modifier.padding(horizontal = Space.text).padding(bottom = Space.s)) {
            Spacer(Modifier.height(gap(NAME_TOP)))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(user.name, style = MaterialTheme.typography.headlineMediumEmphasized.copy(lineHeightStyle = trim), modifier = Modifier.weight(1f, fill = false))
                VerifiedBadge(user.verification, 24.dp)
                if (user.isProtected) Icon(Icons.Outlined.Lock, "Protected", Modifier.padding(start = 4.dp).size(20.dp))
            }
            below = NAME_BOTTOM
            // The handle and its chips share one line (wrapping when narrow), all 32dp tall.
            Spacer(Modifier.height(gap(0.dp)))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text("@${user.handle}", style = MaterialTheme.typography.titleMedium.copy(lineHeightStyle = trim), color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (user.followedBy) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer, contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        shape = RoundedCornerShape(50), modifier = Modifier.heightIn(min = 32.dp),
                    ) {
                        Box(Modifier.padding(horizontal = Space.m).heightIn(min = 32.dp), contentAlignment = Alignment.Center) {
                            Text("Follows you", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
                ProfileSlopChip(user)
            }
            below = 0.dp
            ProfileSlopAlert(user, Modifier.padding(top = PROFILE_GAP))
            user.bio?.takeIf { it.isNotBlank() }?.let {
                Spacer(Modifier.height(gap(BIO_TOP)))
                RichText(it, nav, style = MaterialTheme.typography.bodyLarge)
                below = BIO_BOTTOM
            }
            val location = user.location?.takeIf { it.isNotBlank() }
            val joined = joinedDate(user.createdAt)
            // Left out entirely when empty, so it doesn't add a second gap.
            if (location != null || user.url != null || joined != null) {
                Spacer(Modifier.height(gap(META_TOP)))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.m), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                    location?.let { Meta(Icons.Outlined.Place, it) }
                    user.url?.let { u -> Meta(Icons.Outlined.Link, displayUrl(u), MaterialTheme.colorScheme.primary) { uri.openUri(container.cleanLink(u)) } }
                    joined?.let { Meta(Icons.Outlined.CalendarMonth, it) }
                }
                below = META_BOTTOM
            }
            Spacer(Modifier.height(gap(0.dp)))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile(user.postsCount, "Posts", MaterialTheme.colorScheme.secondaryContainer, Modifier.weight(1f))
                StatTile(user.followingCount, "Following", MaterialTheme.colorScheme.primaryContainer, Modifier.weight(1f)) {
                    nav.open(FollowListKey(user.id, user.handle, "Following"))
                }
                StatTile(user.followersCount, "Followers", MaterialTheme.colorScheme.tertiaryContainer, Modifier.weight(1f)) {
                    nav.open(FollowListKey(user.id, user.handle, "Followers"))
                }
            }
            if (viewer != null && viewer?.id != user.id) KnownFollowersRow(user)
        }
    }
}

/** "Followed by A, B and 12 others" you follow, opening the whole list. Nothing when there are none. */
@Composable
private fun KnownFollowersRow(user: User) {
    val repo = LocalAppContainer.current.repo
    val nav = LocalNavigator.current
    val known by produceState<com.grabsterstudios.materialx.network.KnownFollowers?>(null, user.id) {
        value = runCatching { repo.knownFollowers(user.id) }.getOrNull()
    }
    val shown = known?.takeIf { it.users.isNotEmpty() }
    AnimatedVisibility(shown != null) {
        val k = shown ?: return@AnimatedVisibility
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp).clip(MaterialTheme.shapes.large)
                .clickable(onClickLabel = "See who you know") { nav.open(FollowListKey(user.id, user.handle, "Known")) }
                .heightIn(min = 48.dp).padding(vertical = Space.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy((-8).dp)) { k.users.take(3).forEach { Avatar(it, 28.dp, clickable = false) } }
            Text(
                followedByLine(k.users.map { it.name }, k.total), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = Space.s),
            )
        }
    }
}

/** The first two names, then how many more. */
internal fun followedByLine(names: List<String>, total: Int): String {
    val n = names.take(2)
    val more = total - n.size
    return "Followed by " + when {
        more > 0 -> n.joinToString(", ") + " and $more " + if (more == 1) "other" else "others"
        else -> n.joinToString(" and ")
    }
}

/**
 * The account's Zero Slop label (when that's on). An account the community hasn't labelled gets
 * a plain "Zero Slop" chip instead, for marking it; either one opens the Zero Slop sheet.
 */
@Composable
private fun ProfileSlopChip(user: User) {
    val c = LocalAppContainer.current
    if (!c.zeroSlopSettings.collectAsStateWithLifecycle().value.enabled) return
    val sheet = LocalSlopSheet.current
    val handle = SlopRules.accountId(user.handle)
    LaunchedEffect(handle) { c.zeroSlop.lookupAccount(user.handle) }
    val label = c.zeroSlop.accounts.collectAsStateWithLifecycle().value[handle]?.label
        ?: c.zeroSlop.suspects.collectAsStateWithLifecycle().value[handle]?.let { AccountLabel.Suspicious }
    val open = { sheet.target = SlopTarget.OfAccount(user) }
    if (label != null) {
        SlopPill(label.label, label.tone, open, large = true)
        return
    }
    Surface(
        onClick = open, shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceContainerHighest, contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        Row(Modifier.heightIn(min = 32.dp).padding(start = Space.s, end = Space.m), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.SmartToy, null, Modifier.size(16.dp))
            Spacer(Modifier.width(Space.s))
            Text("Zero Slop", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun StatTile(n: Long, label: String, color: Color, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val content: @Composable () -> Unit = {
        Column(Modifier.padding(Space.m)) {
            // Narrow columns (two-pane) shrink the text rather than breaking words.
            Text(
                compactCount(n, true), style = MaterialTheme.typography.titleLargeEmphasized, maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 14.sp, maxFontSize = MaterialTheme.typography.titleLargeEmphasized.fontSize),
            )
            Text(
                label, style = MaterialTheme.typography.labelLarge, maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = MaterialTheme.typography.labelLarge.fontSize),
            )
        }
    }
    if (onClick != null) Surface(onClick = onClick, color = color, shape = RoundedCornerShape(24.dp), modifier = modifier, content = content)
    else Surface(color = color, shape = RoundedCornerShape(24.dp), modifier = modifier, content = content)
}

@Composable
private fun Meta(icon: ImageVector, text: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant, onClick: (() -> Unit)? = null) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier,
    ) {
        Icon(icon, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(4.dp))
        Text(text, color = color, style = MaterialTheme.typography.bodyMedium)
    }
}


/** How far the profile avatar hangs below the banner (the Follow button sits beside it). */
private val AVATAR_OVERHANG: Dp = 48.dp

// The profile header: the visible gap between its lines, and the empty space each line brings
// above and below what you see (the avatar's ring; text above its capitals and below its baseline).
private val PROFILE_GAP = Space.m
private val AVATAR_RING = 4.dp
private val NAME_TOP = 6.5.dp
private val NAME_BOTTOM = 14.dp
private val BIO_TOP = 12.dp
private val BIO_BOTTOM = 7.dp
private val META_TOP = 2.dp
private val META_BOTTOM = 4.dp
