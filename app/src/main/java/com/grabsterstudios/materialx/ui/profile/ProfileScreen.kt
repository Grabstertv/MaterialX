package com.grabsterstudios.materialx.ui.profile

import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material3.toShape
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.model.User
import com.grabsterstudios.materialx.ui.common.RichText
import com.grabsterstudios.materialx.ui.common.compactCount
import com.grabsterstudios.materialx.ui.common.displayUrl
import com.grabsterstudios.materialx.ui.common.joinedDate
import com.grabsterstudios.materialx.ui.nav.LocalBottomInset
import com.grabsterstudios.materialx.ui.nav.LocalNavigator
import com.grabsterstudios.materialx.ui.nav.WebKey
import com.grabsterstudios.materialx.ui.post.Avatar
import com.grabsterstudios.materialx.ui.nav.sharedProfileAvatar
import com.grabsterstudios.materialx.ui.post.VerifiedBadge
import com.grabsterstudios.materialx.ui.timeline.FollowButton
import com.grabsterstudios.materialx.ui.timeline.TimelineList
import com.grabsterstudios.materialx.ui.timeline.rememberTimeline

private enum class ProfileTab(val label: String) { Posts("Posts"), Replies("Replies"), Media("Media") }

@Composable
fun ProfileScreen(handle: String, isRoot: Boolean = false) {
    val container = LocalAppContainer.current
    val nav = LocalNavigator.current
    val edits by container.profileEdits.collectAsState()
    // Reloads after a profile edit, keeping the old header on screen meanwhile.
    val result by produceState<Result<User?>?>(null, handle, edits) { value = runCatching { container.repo.userByHandle(handle) } }
    // Shown at once from what's already on screen (the post's author, the signed-in account), so
    // the page has its header from the first frame of the expand instead of a blank spinner.
    val seed = remember(handle) {
        container.viewer.value?.takeIf { it.handle.equals(handle, ignoreCase = true) }
            ?: com.grabsterstudios.materialx.ui.post.PostCache.user(handle)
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
    val vm = rememberTimeline("profile-${user.id}-${tab.name}") { cursor ->
        when (tab) {
            ProfileTab.Posts -> repo.userPosts(user.id, cursor)
            ProfileTab.Replies -> repo.userReplies(user.id, cursor)
            ProfileTab.Media -> repo.userMedia(user.id, cursor)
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
            emptyText = if (user.isProtected && !user.following) "These posts are protected." else "No posts yet.",
            ownPosts = tab == ProfileTab.Posts && com.grabsterstudios.materialx.LocalAppContainer.current.viewer.value?.id == user.id,
        ) {
            item("header") {
                // The back button rides on the banner, so it never floats over the bio.
                Box {
                    ProfileHeader(user)
                    if (!isRoot) FloatingBack(nav::back)
                }
            }
            item("tabs") { ProfileTabs(tab, selectTab) }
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
                        colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                    )
                    ProfileTabs(tab, selectTab, pinned = true)
                }
            }
        }
        if (!pinned) StatusBarScrim()
    }
}

/** A translucent back button drawn over a banner. */
@Composable
fun FloatingBack(onBack: () -> Unit) {
    FilledIconButton(
        onClick = onBack,
        shapes = IconButtonDefaults.shapes(),
        colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color.Black.copy(alpha = 0.5f), contentColor = Color.White),
        modifier = Modifier.statusBarsPadding().padding(start = 20.dp, top = 16.dp).size(48.dp),
    ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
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
private fun ProfileTabs(tab: ProfileTab, onSelect: (ProfileTab) -> Unit, pinned: Boolean = false) {
    com.grabsterstudios.materialx.designsystem.ContentTabs(
        ProfileTab.entries, tab, onSelect, { it.label },
        containerColor = if (pinned) Color.Transparent else MaterialTheme.colorScheme.surface,
    )
}

@Composable
private fun ProfileHeader(user: User) {
    val nav = LocalNavigator.current
    val uri = LocalUriHandler.current
    val container = LocalAppContainer.current
    val viewer = container.viewer.value
    Column(Modifier.fillMaxWidth()) {
        Box {
            // The banner is an inset rounded card; the round avatar overlaps its bottom edge.
            Box(
                Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp).aspectRatio(2.6f)
                    .clip(RoundedCornerShape(32.dp)).background(MaterialTheme.colorScheme.primaryContainer),
            ) {
                user.bannerUrl?.let { AsyncImage(it, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
            }
            Box(
                Modifier.align(Alignment.BottomStart).offset(x = 24.dp, y = 48.dp).size(104.dp)
                    .clip(CircleShape).background(MaterialTheme.colorScheme.surface),
                contentAlignment = Alignment.Center,
            ) { Avatar(user, 96.dp, Modifier.sharedProfileAvatar(user.handle, active = com.grabsterstudios.materialx.ui.nav.ProfileOrigin.avatarId != null), clickable = false, shape = CircleShape) }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.End) {
            if (viewer?.id == user.id) {
                androidx.compose.material3.FilledTonalButton(
                    onClick = { nav.open(com.grabsterstudios.materialx.ui.nav.EditProfileKey) },
                    shapes = androidx.compose.material3.ButtonDefaults.shapes(),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("Edit profile") }
            } else FollowButton(user, Modifier.heightIn(min = 48.dp))
        }
        Column(Modifier.padding(horizontal = 20.dp).padding(top = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(user.name, style = MaterialTheme.typography.headlineMediumEmphasized, modifier = Modifier.weight(1f, fill = false))
                VerifiedBadge(user.verification, 24.dp)
                if (user.isProtected) Icon(Icons.Outlined.Lock, "Protected", Modifier.padding(start = 4.dp).size(20.dp))
            }
            // The handle and its chips share one line (wrapping when narrow), all 32dp tall.
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text("@${user.handle}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (user.followedBy) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer, contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        shape = RoundedCornerShape(50), modifier = Modifier.heightIn(min = 32.dp),
                    ) {
                        Box(Modifier.padding(horizontal = 12.dp).heightIn(min = 32.dp), contentAlignment = Alignment.Center) {
                            Text("Follows you", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
                ProfileSlopChip(user)
            }
            com.grabsterstudios.materialx.ui.slop.ProfileSlopAlert(user, Modifier.padding(top = 12.dp))
            user.bio?.takeIf { it.isNotBlank() }?.let { RichText(it, nav, Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodyLarge) }
            FlowRow(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                user.location?.takeIf { it.isNotBlank() }?.let { Meta(Icons.Outlined.Place, it) }
                user.url?.let { u -> Meta(Icons.Outlined.Link, displayUrl(u), MaterialTheme.colorScheme.primary) { uri.openUri(container.cleanLink(u)) } }
                joinedDate(user.createdAt)?.let { Meta(Icons.Outlined.CalendarMonth, it) }
            }
            Row(Modifier.padding(vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile(user.postsCount, "Posts", MaterialTheme.colorScheme.secondaryContainer, Modifier.weight(1f))
                StatTile(user.followingCount, "Following", MaterialTheme.colorScheme.primaryContainer, Modifier.weight(1f)) {
                    nav.open(com.grabsterstudios.materialx.ui.nav.FollowListKey(user.id, user.handle, "Following"))
                }
                StatTile(user.followersCount, "Followers", MaterialTheme.colorScheme.tertiaryContainer, Modifier.weight(1f)) {
                    nav.open(com.grabsterstudios.materialx.ui.nav.FollowListKey(user.id, user.handle, "Followers"))
                }
            }
        }
    }
}

/**
 * The account's Zero Slop label (when that's on). An account the community hasn't labelled gets
 * a plain "Zero Slop" chip instead, for marking it; either one opens the Zero Slop sheet.
 */
@Composable
private fun ProfileSlopChip(user: com.grabsterstudios.materialx.model.User) {
    val c = com.grabsterstudios.materialx.LocalAppContainer.current
    if (!c.zeroSlopSettings.collectAsState().value.enabled) return
    val sheet = com.grabsterstudios.materialx.ui.slop.LocalSlopSheet.current
    val handle = com.grabsterstudios.materialx.slop.SlopRules.accountId(user.handle)
    androidx.compose.runtime.LaunchedEffect(handle) { c.zeroSlop.lookupAccount(user.handle) }
    val label = c.zeroSlop.accounts.collectAsState().value[handle]?.label
        ?: c.zeroSlop.suspects.collectAsState().value[handle]?.let { com.grabsterstudios.materialx.slop.AccountLabel.Suspicious }
    val open = { sheet.target = com.grabsterstudios.materialx.ui.slop.SlopTarget.OfAccount(user) }
    if (label != null) {
        com.grabsterstudios.materialx.ui.slop.SlopPill(label.label, label.tone, open, large = true)
        return
    }
    Surface(
        onClick = open, shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceContainerHighest, contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        Row(Modifier.heightIn(min = 32.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.SmartToy, null, Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Zero Slop", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun StatTile(n: Long, label: String, color: Color, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val content: @Composable () -> Unit = {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            // Narrow columns (two-pane) shrink the text rather than breaking words.
            Text(
                compactCount(n, true), style = MaterialTheme.typography.titleLargeEmphasized, maxLines = 1,
                autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 14.sp, maxFontSize = MaterialTheme.typography.titleLargeEmphasized.fontSize),
            )
            Text(
                label, style = MaterialTheme.typography.labelLarge, maxLines = 1,
                autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = MaterialTheme.typography.labelLarge.fontSize),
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

