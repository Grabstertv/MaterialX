package com.grabsterstudios.materialx.ui.post

import com.grabsterstudios.materialx.ui.nav.sharedPart
import com.grabsterstudios.materialx.ui.nav.PartFit

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material.icons.automirrored.outlined.Reply
import com.grabsterstudios.materialx.ui.compose.rowLabel
import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material.icons.outlined.SentimentDissatisfied
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.outlined.FolderOff
import androidx.compose.material.icons.outlined.OfflinePin
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.model.LinkCard
import com.grabsterstudios.materialx.model.Poll
import com.grabsterstudios.materialx.model.Post
import com.grabsterstudios.materialx.model.User
import com.grabsterstudios.materialx.model.Verification
import com.grabsterstudios.materialx.ui.common.compactCount
import com.grabsterstudios.materialx.ui.common.relativeTime
import com.grabsterstudios.materialx.ui.nav.LocalNavigator
import com.grabsterstudios.materialx.ui.nav.PostKey
import com.grabsterstudios.materialx.ui.nav.ProfileKey
import com.grabsterstudios.materialx.ui.nav.ProfileOrigin
import com.grabsterstudios.materialx.ui.nav.sharedProfileAvatar
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInWindow
import kotlinx.coroutines.launch
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ButtonShapes
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.TextButton
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.unit.Density
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.grabsterstudios.materialx.designsystem.Motion
import com.grabsterstudios.materialx.model.TextLink
import com.grabsterstudios.materialx.network.EmbedLinks
import com.grabsterstudios.materialx.ui.common.RichText
import com.grabsterstudios.materialx.ui.compose.ComposeRequest
import com.grabsterstudios.materialx.ui.compose.ComposeSource
import com.grabsterstudios.materialx.ui.compose.LocalCompose
import com.grabsterstudios.materialx.ui.compose.ReplyControlSheet
import com.grabsterstudios.materialx.ui.nav.LocalPaneRole
import com.grabsterstudios.materialx.ui.nav.PaneRole
import com.grabsterstudios.materialx.ui.nav.WebKey
import com.grabsterstudios.materialx.ui.report.LocalReport
import com.grabsterstudios.materialx.ui.slop.LocalSlopSheet
import com.grabsterstudios.materialx.ui.slop.SlopPill
import com.grabsterstudios.materialx.ui.slop.SlopTarget
import com.grabsterstudios.materialx.ui.slop.rememberSlopInfo

/** Verification badge colors are semantic (they mean the same on X), so they stay fixed. */
object BadgeColors {
    val Blue = Color(0xFF1D9BF0)
    val Gold = Color(0xFFE2B719)
    val Grey = Color(0xFF829AAB)
}

fun Post.url() = "https://x.com/${author.handle}/status/$id"

@Composable
fun Avatar(user: User, size: Dp, modifier: Modifier = Modifier, clickable: Boolean = true, shape: Shape? = null) {
    val nav = LocalNavigator.current
    // Organizations get a rounded square, people a circle (unless the caller picks a shape).
    val shape = shape ?: if (user.verification == Verification.Business) RoundedCornerShape(size / 4) else CircleShape
    // Tapping an avatar records where it sits so the profile expands out of it (and the avatar
    // itself flies into the profile header).
    val id = remember { Any() }
    var center by remember { mutableStateOf(Offset.Zero) }
    val window = LocalWindowInfo.current.containerSize
    // Lists show avatars at 32–48 dp: X's 200×200 image is plenty there (400×400 is 4× the
    // pixels). Big ones (profile header) load 400×400 over the smaller copy already in memory.
    val context = LocalContext.current
    val small = user.avatarUrl?.replace("_400x400.", "_200x200.")
    val model = remember(user.avatarUrl, size <= 72.dp) {
        if (size <= 72.dp) small
        else coil3.request.ImageRequest.Builder(context).data(user.avatarUrl)
            .apply { small?.let { placeholderMemoryCacheKey(coil3.memory.MemoryCache.Key(it)) } }
            .build()
    }
    AsyncImage(
        model = model,
        contentDescription = "${user.name} avatar",
        contentScale = ContentScale.Crop,
        modifier = modifier
            .then(if (clickable) Modifier.sharedProfileAvatar(user.handle, active = ProfileOrigin.avatarId === id) else Modifier)
            .size(size).clip(shape).background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .then(
                if (clickable) Modifier
                    .onGloballyPositioned { c -> center = c.boundsInWindow().center }
                    .clickable {
                        if (window.width > 0 && window.height > 0) ProfileOrigin.fromAvatar(id, center.x / window.width, center.y / window.height)
                        nav.open(ProfileKey(user.handle))
                    }
                else Modifier,
            ),
    )
}

@Composable
fun VerifiedBadge(v: Verification, size: Dp = 18.dp) {
    if (v == Verification.None) return
    val tint = when (v) {
        Verification.Business -> BadgeColors.Gold
        Verification.Government -> BadgeColors.Grey
        else -> BadgeColors.Blue
    }
    Icon(Icons.Filled.Verified, "Verified", tint = tint, modifier = Modifier.padding(start = 4.dp).size(size))
}

/** Avatar · name (emphasized) + badge over handle · time · overflow menu. */
@Composable
fun PostHeader(post: Post, modifier: Modifier = Modifier, avatar: Dp = 44.dp, showMenu: Boolean = true) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Avatar(post.author, avatar, Modifier.sharedPart(post.id, "avatar"))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).sharedPart(post.id, "name", PartFit.Move)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    post.author.name, style = MaterialTheme.typography.titleMediumEmphasized,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
                )
                VerifiedBadge(post.author.verification)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "@${post.author.handle}",
                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
                )
                // Its own text, so a long handle is what gets cut, never the time.
                Text(
                    " · ${relativeTime(post.createdAt)}",
                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, softWrap = false,
                )
                SlopLabel(post, Modifier.padding(start = 6.dp))
            }
        }
        // Translated (D67): a small badge, tap to flip to the original. Takes no extra height.
        TranslationBadge(post, compact = !showMenu, modifier = Modifier.padding(start = 4.dp))
        OfflineBadge(post, Modifier.padding(start = 4.dp))
        if (showMenu) PostMenu(post)
    }
}

/**
 * A kept post's mark (D70): a small pin, ringed while its pictures and videos are still being
 * stored. Not a button, so it takes no touch target.
 */
@Composable
fun OfflineBadge(post: Post, modifier: Modifier = Modifier) {
    val offline = LocalAppContainer.current.offline
    val id = (post.repostOf ?: post).id
    val kept = offline.kept.collectAsStateWithLifecycle().value.contains(id)
    val progress = offline.saving.collectAsStateWithLifecycle().value[id]
    if (!kept) return
    Box(modifier.size(24.dp), contentAlignment = Alignment.Center) {
        if (progress != null) androidx.compose.material3.CircularProgressIndicator(
            progress = { progress }, modifier = Modifier.size(22.dp), strokeWidth = 2.dp,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        )
        Icon(
            Icons.Outlined.OfflinePin, "Kept offline", tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(if (progress != null) 14.dp else 18.dp),
        )
    }
}

/** The post's Zero Slop label (when that's on), opening the Zero Slop sheet. */
@Composable
fun SlopLabel(post: Post, modifier: Modifier = Modifier) {
    val info = rememberSlopInfo(post) ?: return
    val top = info.top ?: return
    val sheet = LocalSlopSheet.current
    SlopPill(top.label, top.tone, { sheet.target = SlopTarget.OfPost(post) }, modifier)
}

@Composable
fun PostMenu(post: Post) {
    var open by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf<Confirm?>(null) }
    var replySheet by remember { mutableStateOf(false) }
    var filterSheet by remember { mutableStateOf(false) }
    val author = (post.repostOf ?: post).author
    val mine = LocalAppContainer.current.viewer.collectAsStateWithLifecycle().value?.id == author.id
    val clipboard = LocalClipboard.current
    val clipScope = rememberCoroutineScope()
    fun copy(text: String) { clipScope.launch { clipboard.setClipEntry(ClipEntry(android.content.ClipData.newPlainText("link", text))) } }
    val container = LocalAppContainer.current
    val uri = LocalUriHandler.current
    val nav = LocalNavigator.current
    // Mute / block act at once, with Undo in the snackbar.
    fun moderate(done: String, what: String, call: suspend (Boolean) -> Unit) {
        container.appScope.launch {
            runCatching { call(true) }
                .onSuccess {
                    nav.showMessage("$done @${author.handle}", action = "Undo" to {
                        container.appScope.launch {
                            runCatching { call(false) }
                                .onSuccess { nav.showMessage("Un${done.replaceFirstChar { it.lowercase() }} @${author.handle}") }
                                .onFailure { nav.showMessage("Couldn't undo") }
                        }
                    })
                }
                .onFailure { nav.showMessage("Couldn't $what @${author.handle}") }
        }
    }
    Box {
        IconButton(onClick = { open = true }, shapes = IconButtonDefaults.shapes()) {
            Icon(Icons.Filled.MoreVert, "More", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        DropdownMenu(open, { open = false }, shape = MaterialTheme.shapes.large) {
            TranslationMenuItems(post) { open = false }
            DropdownMenuItem(
                text = { Text("Copy link") }, leadingIcon = { Icon(Icons.Outlined.ContentCopy, null) },
                onClick = { copy(container.cleanLink(post.url())); nav.showMessage("Link copied"); open = false },
            )
            // A link that unfurls with the post's media in Discord, Telegram… (host chosen in App Settings).
            DropdownMenuItem(
                text = { Text("Copy embed link") }, leadingIcon = { Icon(Icons.Outlined.Link, null) },
                onClick = {
                    val link = EmbedLinks.link(post.author.handle, post.id, container.embedHost.value)
                    copy(link); nav.showMessage("Embed link copied"); open = false
                },
            )
            DropdownMenuItem(
                text = { Text("Open on x.com") }, leadingIcon = { Icon(Icons.AutoMirrored.Outlined.OpenInNew, null) },
                onClick = { uri.openUri(container.cleanLink(post.url())); open = false },
            )
            // For you: tell X to show fewer posts like this one (the card folds away, with Undo).
            post.notInterested?.let { action ->
                DropdownMenuItem(
                    text = { Text(action.prompt.ifBlank { "Not interested in this post" }) },
                    leadingIcon = { Icon(Icons.Outlined.SentimentDissatisfied, null) },
                    onClick = { open = false; container.dismissals.notInterested(post.id, action) { nav.showMessage(it) } },
                )
            }
            com.grabsterstudios.materialx.ui.bookmarks.LocalBookmarkFolder.current?.let { folder ->
                DropdownMenuItem(
                    text = { Text("Remove from ${folder.name}") },
                    leadingIcon = { Icon(Icons.Outlined.FolderOff, null) },
                    onClick = {
                        open = false
                        container.dismissals.removeFromFolder(folder.id, (post.repostOf ?: post).id) { ok ->
                            nav.showMessage(if (ok) "Removed from ${folder.name}" else "Couldn't remove it from ${folder.name}")
                        }
                    },
                )
            }
            // Keep offline (D70): a bookmark stored on the phone with its pictures and videos.
            val target = post.repostOf ?: post
            val kept = container.offline.kept.collectAsStateWithLifecycle().value.contains(target.id)
            DropdownMenuItem(
                text = { Text(if (kept) "Remove offline copy" else "Keep offline") },
                leadingIcon = { Icon(if (kept) Icons.Outlined.CloudOff else Icons.Outlined.OfflinePin, null) },
                onClick = {
                    open = false
                    if (kept) {
                        container.offline.remove(target.id)
                        nav.showMessage("Offline copy removed", action = "Undo" to { container.offline.keep(target) })
                    } else {
                        if (!container.interactions.stateOf(target).bookmarked) container.interactions.toggleBookmark(target)
                        container.offline.keep(target)
                        nav.showMessage("Bookmarked and kept on this phone")
                    }
                },
            )
            HorizontalDivider()
            if (mine) {
                OwnPostItems(post.repostOf ?: post) { open = false }
                // Who can reply: only on a post that starts its conversation (replies follow it).
                if ((post.repostOf ?: post).inReplyToId == null) DropdownMenuItem(
                    text = { Text("Change who can reply") },
                    leadingIcon = { Icon(Icons.AutoMirrored.Outlined.Reply, null) },
                    onClick = { open = false; replySheet = true },
                )
                DropdownMenuItem(
                    text = { Text("Delete post", color = MaterialTheme.colorScheme.error) },
                    leadingIcon = { Icon(Icons.Outlined.Delete, null, tint = MaterialTheme.colorScheme.error) },
                    onClick = { open = false; confirm = Confirm.Delete },
                )
            } else {
                DropdownMenuItem(
                    text = { Text("Filter…") }, leadingIcon = { Icon(Icons.Outlined.FilterAlt, null) },
                    onClick = { open = false; filterSheet = true },
                )
                DropdownMenuItem(
                    text = { Text("Mute @${author.handle}") }, leadingIcon = { Icon(Icons.AutoMirrored.Outlined.VolumeOff, null) },
                    onClick = { open = false; moderate("Muted", "mute") { container.repo.setMuted(author, it) } },
                )
                DropdownMenuItem(
                    text = { Text("Block @${author.handle}") }, leadingIcon = { Icon(Icons.Outlined.Block, null) },
                    onClick = { open = false; confirm = Confirm.Block },
                )
                if (container.zeroSlopSettings.collectAsStateWithLifecycle().value.enabled) {
                    val sheet = LocalSlopSheet.current
                    DropdownMenuItem(
                        text = { Text("Zero Slop…") }, leadingIcon = { Icon(Icons.Outlined.SmartToy, null) },
                        onClick = { open = false; sheet.target = SlopTarget.OfPost(post.repostOf ?: post) },
                    )
                }
                val reporter = LocalReport.current
                DropdownMenuItem(
                    text = { Text("Report a display problem") }, leadingIcon = { Icon(Icons.Outlined.BugReport, null) },
                    onClick = { open = false; reporter.start(post.repostOf ?: post) },
                )
                DropdownMenuItem(
                    text = { Text("Report post") }, leadingIcon = { Icon(Icons.Outlined.Flag, null) },
                    // X's report flow is a guided web form: open the post on x.com, where its menu has Report.
                    onClick = { open = false; nav.open(WebKey(post.url(), "Report post")) },
                )
            }
        }
    }
    if (filterSheet) {
        val suggestions = remember(post.id) { com.grabsterstudios.materialx.ui.filters.filterSuggestions(post) }
        com.grabsterstudios.materialx.ui.filters.RuleEditorSheet(null, suggestions = suggestions) { filterSheet = false }
    }
    if (replySheet) {
        val target = post.repostOf ?: post
        container.interactions.replyControls.collectAsStateWithLifecycle().value // follows changes made elsewhere
        ReplyControlSheet(
            current = container.interactions.replyControlOf(target),
            onPick = { c ->
                replySheet = false
                container.interactions.setReplyControl(target, c) {
                    nav.showMessage("${c.rowLabel} now")
                }
            },
            onDismiss = { replySheet = false },
        )
    }
    when (confirm) {
        Confirm.Delete -> AlertDialog(
            onDismissRequest = { confirm = null },
            icon = { Icon(Icons.Outlined.Delete, null) },
            title = { Text("Delete this post?") },
            text = { Text("It will be removed from your profile, the timelines of your followers and search. This can't be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    confirm = null
                    container.appScope.launch {
                        runCatching { container.repo.deletePost(post.id) }
                            .onSuccess { container.deletedPosts.value = container.deletedPosts.value + post.id; nav.showMessage("Post deleted") }
                            .onFailure { nav.showMessage("Couldn't delete the post") }
                    }
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel") } },
        )
        Confirm.Block -> AlertDialog(
            onDismissRequest = { confirm = null },
            icon = { Icon(Icons.Outlined.Block, null) },
            title = { Text("Block @${author.handle}?") },
            text = { Text("They won't be able to follow you or see your posts, and you won't see theirs. Any follows between you are removed, and unblocking doesn't bring them back.") },
            confirmButton = {
                TextButton(onClick = {
                    confirm = null
                    moderate("Blocked", "block") { container.repo.setBlocked(author, it) }
                }) { Text("Block", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel") } },
        )
        null -> Unit
    }
}

/** ⋯ on your own post: edit it while X allows, pin or highlight it, and see how it did (D82). */
@Composable
private fun OwnPostItems(post: Post, close: () -> Unit) {
    val container = LocalAppContainer.current
    val nav = LocalNavigator.current
    val compose = LocalCompose.current
    val viewer = container.viewer.collectAsStateWithLifecycle().value ?: return
    val own = container.ownPosts
    val pinned = post.id in viewer.pinnedIds
    val highlighted = post.id in own.highlighted.collectAsStateWithLifecycle().value
    if (viewer.verification != com.grabsterstudios.materialx.model.Verification.None && post.canEdit(System.currentTimeMillis())) DropdownMenuItem(
        text = { Text("Edit post") }, leadingIcon = { Icon(Icons.Outlined.Edit, null) },
        onClick = { close(); compose.open(ComposeRequest(edit = post, quote = post.quoted)) },
    )
    DropdownMenuItem(
        text = { Text(if (pinned) "Unpin from your profile" else "Pin to your profile") }, leadingIcon = { Icon(Icons.Outlined.PushPin, null) },
        onClick = {
            close()
            own.setPinned(post, !pinned) { ok ->
                nav.showMessage(if (!ok) "Couldn't ${if (pinned) "unpin" else "pin"} the post" else if (pinned) "Unpinned" else "Pinned to your profile")
            }
        },
    )
    if (viewer.canHighlight) DropdownMenuItem(
        text = { Text(if (highlighted) "Remove from Highlights" else "Highlight on your profile") }, leadingIcon = { Icon(Icons.Outlined.AutoAwesome, null) },
        onClick = {
            close()
            own.setHighlighted(post, !highlighted) { ok ->
                nav.showMessage(if (!ok) "Couldn't change your Highlights" else if (highlighted) "Removed from Highlights" else "Added to Highlights")
            }
        },
    )
    DropdownMenuItem(
        text = { Text("View post activity") }, leadingIcon = { Icon(Icons.Outlined.BarChart, null) },
        // X has no plain call for these numbers: its own page, in the app.
        onClick = { close(); nav.open(WebKey(post.url() + "/analytics", "Post activity")) },
    )
}

private enum class Confirm { Delete, Block }

/**
 * Reply · Repost · Like · Bookmark as M3E toggle buttons (tonal pill at rest; colored, squarer
 * container when on), then Share. Repost splits in place into Repost | Quote instead of a menu.
 */
@Composable
fun ActionRow(post: Post, modifier: Modifier = Modifier, large: Boolean = false) {
    val container = LocalAppContainer.current
    val compose = LocalCompose.current
    val interactions = container.interactions
    val overrides by interactions.posts.collectAsStateWithLifecycle()
    val s = overrides[post.id] ?: interactions.stateOf(post)
    val nav = LocalNavigator.current
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    // The repost choice floats above the button in a popup: the row itself never reflows.
    val repostMenu = remember { MutableTransitionState(false) }
    // Where Reply / Repost sit, so the composer can grow out of the button that opened it.
    val replyAt = remember { arrayOfNulls<Rect>(1) }
    val repostAt = remember { arrayOfNulls<Rect>(1) }
    val pill = LocalActionPillColor.current ?: scheme.surfaceContainerHighest
    // The composer starts as an exact copy of the button: what you see of it (the pill, not its
    // taller touch area), and the button as drawn (recorded live), count and all.
    val replyShot = rememberGraphicsLayer()
    val repostShot = rememberGraphicsLayer()
    val pillHeight = with(LocalDensity.current) { (if (large) 48.dp else 40.dp).toPx() }
    fun pillOf(b: Rect): Rect {
        val h = minOf(pillHeight, b.height)
        return Rect(b.left, b.center.y - h / 2, b.right, b.center.y + h / 2)
    }
    fun source(
        at: Array<Rect?>, color: Color, content: Color, icon: ImageVector,
        shot: GraphicsLayer,
    ) = at[0]?.let { b ->
        val seen = pillOf(b)
        ComposeSource(
            seen, color, content, icon, cornerPx = seen.height / 2, snapshot = shot, snapshotBounds = b,
            // Where it is now: the composer closes onto it even if the post moved meanwhile.
            live = { at[0]?.let(::pillOf) },
        )
    }
    LaunchedEffect(repostMenu.targetState) { if (repostMenu.targetState) { kotlinx.coroutines.delay(4000); repostMenu.targetState = false } }
    val collapse: () -> Unit = { repostMenu.targetState = false }

    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        ActionToggle(
            Icons.Outlined.ChatBubbleOutline, Icons.Outlined.ChatBubbleOutline, post.replyCount, false,
            scheme.primaryContainer, scheme.onPrimaryContainer, large, "Reply",
            Modifier.weight(1f).onGloballyPositioned { replyAt[0] = it.boundsInWindow() }.recordInto(replyShot),
            part = Modifier.sharedPart(post.id, "act-reply", PartFit.Remeasure),
        ) {
            collapse()
            compose.open(
                ComposeRequest(replyTo = post),
                source(replyAt, pill, scheme.onSurfaceVariant, Icons.Outlined.ChatBubbleOutline, replyShot),
            )
        }
        Box(Modifier.weight(1f).onGloballyPositioned { repostAt[0] = it.boundsInWindow() }.recordInto(repostShot)) {
            ActionToggle(
                Icons.Filled.Repeat, Icons.Filled.Repeat, s.repostCount, s.reposted || repostMenu.targetState,
                scheme.secondaryContainer, scheme.onSecondaryContainer, large, "Repost", Modifier.fillMaxWidth(),
                part = Modifier.sharedPart(post.id, "act-repost", PartFit.Remeasure), state = if (s.reposted) "Reposted" else "Not reposted",
            ) { repostMenu.targetState = !repostMenu.targetState }
            RepostPopup(
                state = repostMenu, reposted = s.reposted,
                onRepost = {
                    haptics.performHapticFeedback(if (s.reposted) HapticFeedbackType.ToggleOff else HapticFeedbackType.Confirm)
                    interactions.toggleRepost(post); collapse()
                },
                onQuote = { collapse(); compose.open(
                        ComposeRequest(quote = post),
                        source(repostAt, scheme.secondaryContainer, scheme.onSecondaryContainer, Icons.Outlined.FormatQuote, repostShot),
                    ) },
                onDismiss = collapse,
            )
        }
        ActionToggle(
            Icons.Outlined.FavoriteBorder, Icons.Filled.Favorite, s.likeCount, s.liked,
            scheme.tertiaryContainer, scheme.onTertiaryContainer, large, "Like", Modifier.weight(1f),
            part = Modifier.sharedPart(post.id, "act-like", PartFit.Remeasure), pulse = true, state = if (s.liked) "Liked" else "Not liked",
        ) { collapse(); interactions.toggleLike(post) }
        ActionToggle(
            Icons.Outlined.BookmarkBorder, Icons.Filled.Bookmark, if (large) s.bookmarkCount else -1, s.bookmarked,
            scheme.primary, scheme.onPrimary, large, "Bookmark", if (large) Modifier.weight(1f) else Modifier,
            part = Modifier.sharedPart(post.id, "act-bookmark", PartFit.Remeasure), fill = large, state = if (s.bookmarked) "Bookmarked" else "Not bookmarked",
        ) {
            collapse()
            val adding = !s.bookmarked
            interactions.toggleBookmark(post)
            val target = post.repostOf ?: post
            // A kept post stops being kept when it stops being a bookmark (D70), with Undo.
            if (!adding && container.offline.isKept(target.id)) {
                container.offline.remove(target.id)
                nav.showMessage("Removed from bookmarks and this phone", action = "Undo" to {
                    interactions.toggleBookmark(post); container.offline.keep(target)
                })
            }
            // Premium: offer a folder right away, as x.com does.
            else if (adding && container.bookmarkFolders.available.value) {
                nav.showMessage("Bookmarked", action = "Add to folder" to { container.bookmarkFolders.pickFor.value = post })
            }
        }
        // Same as the toggles: the 48dp touch area stays outside, the visible button is what morphs.
        Box(Modifier.minimumInteractiveComponentSize(), contentAlignment = Alignment.Center) {
        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
        FilledTonalIconButton(
            onClick = {
                collapse()
                context.startActivity(
                    Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, container.cleanLink(post.url())), null),
                )
            },
            shapes = IconButtonDefaults.shapes(),
            colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = LocalActionPillColor.current ?: scheme.surfaceContainerHighest),
            modifier = Modifier.sharedPart(post.id, "act-share", PartFit.Remeasure).size(if (large) 48.dp else 40.dp),
        ) { Icon(Icons.Outlined.Share, "Share", Modifier.size(20.dp)) }
        }
        }
    }
}

/**
 * Repost | Quote as a connected button pair on a raised pill that springs up out of the repost
 * button (scale + rise from its bottom centre). Outside taps, back, or 4 s of nothing close it,
 * and it shrinks back into the button.
 */
@Composable
private fun RepostPopup(
    state: MutableTransitionState<Boolean>, reposted: Boolean,
    onRepost: () -> Unit, onQuote: () -> Unit, onDismiss: () -> Unit,
) {
    if (!state.currentState && !state.targetState) return
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(Unit) { haptics.performHapticFeedback(HapticFeedbackType.ContextClick) }
    val gap = with(LocalDensity.current) { 8.dp.roundToPx() }
    val position = remember(gap) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect, windowSize: IntSize,
                layoutDirection: LayoutDirection, popupContentSize: IntSize,
            ): IntOffset {
                val x = (anchorBounds.center.x - popupContentSize.width / 2).coerceIn(gap, (windowSize.width - popupContentSize.width - gap).coerceAtLeast(gap))
                val above = anchorBounds.top - popupContentSize.height - gap
                val y = if (above >= gap) above else anchorBounds.bottom + gap
                return IntOffset(x, y)
            }
        }
    }
    val motion = MaterialTheme.motionScheme
    val scheme = MaterialTheme.colorScheme
    Popup(
        popupPositionProvider = position,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        AnimatedVisibility(
            visibleState = state,
            enter = scaleIn(motion.fastSpatialSpec(), initialScale = 0.5f, transformOrigin = TransformOrigin(0.5f, 1f)) +
                fadeIn(motion.fastEffectsSpec()) + slideInVertically(motion.fastSpatialSpec()) { it / 3 },
            exit = scaleOut(motion.fastSpatialSpec(), targetScale = 0.6f, transformOrigin = TransformOrigin(0.5f, 1f)) +
                fadeOut(motion.fastEffectsSpec()),
        ) {
            Surface(
                shape = RoundedCornerShape(32.dp),
                color = scheme.surfaceContainerHigh,
                tonalElevation = 3.dp,
                shadowElevation = 6.dp,
            ) {
                Row(Modifier.padding(6.dp), horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
                    Button(
                        onClick = onRepost,
                        shapes = ButtonGroupDefaults.connectedLeadingButtonShapes().let {
                            ButtonShapes(it.shape, it.pressedShape)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = scheme.secondaryContainer, contentColor = scheme.onSecondaryContainer),
                        contentPadding = PaddingValues(horizontal = 18.dp),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Filled.Repeat, null, Modifier.size(20.dp))
                        Text(if (reposted) "Undo repost" else "Repost", Modifier.padding(start = 8.dp), maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelLarge)
                    }
                    Button(
                        onClick = onQuote,
                        shapes = ButtonGroupDefaults.connectedTrailingButtonShapes().let {
                            ButtonShapes(it.shape, it.pressedShape)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = scheme.tertiaryContainer, contentColor = scheme.onTertiaryContainer),
                        contentPadding = PaddingValues(horizontal = 18.dp),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Outlined.FormatQuote, null, Modifier.size(20.dp))
                        Text("Quote", Modifier.padding(start = 8.dp), maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

/**
 * [count] < 0 hides the number (icon-only button). With [pulse], turning on pops the icon on a
 * bouncy spring and sends one soft ring out from behind it: expressive, but a single gesture.
 */
@Composable
private fun ActionToggle(
    icon: ImageVector, checkedIcon: ImageVector, count: Long, checked: Boolean,
    checkedContainer: Color, checkedContent: Color, large: Boolean, label: String,
    modifier: Modifier = Modifier, pulse: Boolean = false, showCount: Boolean = true,
    /** On the visible button only (the post morph's shared part), inside the touch area. */
    part: Modifier = Modifier,
    /** Fill the width [modifier] gives (weighted buttons); otherwise wrap the content. */
    fill: Boolean = true,
    /** What a screen reader says for its state ("Liked"); empty for a plain button. */
    state: String = "",
    onClick: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val pop = remember { Animatable(1f) }
    val ring = remember { Animatable(0f) }
    val ringColor = MaterialTheme.colorScheme.tertiary
    // The M3E shape morph (pill at rest, squarer when on, squarer still while pressed), worked out
    // from the button's size as it is drawn: the stock shapes animate their corners toward targets
    // taken at one size, so a button growing or shrinking in a post morph came out squarish (D69).
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val spatial = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val round by animateFloatAsState(if (pressed || checked) 0f else 1f, spatial, label = "round")
    val corner by animateFloatAsState(if (pressed) 8f else 12f, spatial, label = "corner")
    val shape = PillShape(round, corner.dp)
    // The 48dp touch area is this box, outside the morph: the shared part is the pill as drawn
    // (40dp on a card, 48dp on the page), so it lands at its real size instead of being laid out
    // into the touch area's bounds and snapping 48 → 40 when the morph ends.
    Box(modifier.minimumInteractiveComponentSize(), contentAlignment = Alignment.Center) {
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
    ToggleButton(
        checked = checked,
        shapes = ToggleButtonShapes(shape, shape, shape),
        interactionSource = interaction,
        onCheckedChange = {
            haptics.performHapticFeedback(if (checked) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn)
            if (!checked && pulse) {
                // A quick dip (never an instant jump) then a bouncy spring back past full size.
                scope.launch {
                    pop.animateTo(0.6f, tween(70, easing = Motion.EmphasizedAccelerate))
                    pop.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = 500f))
                }
                scope.launch { ring.snapTo(0f); ring.animateTo(1f, tween(420, easing = Motion.EmphasizedDecelerate)); ring.snapTo(0f) }
            }
            onClick()
        },
        colors = ToggleButtonDefaults.colors(
            containerColor = LocalActionPillColor.current ?: MaterialTheme.colorScheme.surfaceContainerHighest,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            checkedContainerColor = checkedContainer,
            checkedContentColor = checkedContent,
        ),
        // Narrow only matters when the count needs the room: the content is centred.
        contentPadding = PaddingValues(horizontal = if (fill) 4.dp else 8.dp),
        modifier = part.semantics { stateDescription = state }.then(if (fill) Modifier.fillMaxWidth() else Modifier).heightIn(min = if (large) 48.dp else 40.dp),
    ) {
        Icon(
            if (checked) checkedIcon else icon, label,
            Modifier.size(20.dp)
                .drawBehind {
                    val p = ring.value
                    if (p > 0f) drawCircle(ringColor.copy(alpha = 0.45f * (1f - p)), radius = size.minDimension * (0.5f + p * 0.9f), style = Stroke(width = 2.dp.toPx() * (1f - p) + 1f))
                }
                .graphicsLayer { scaleX = pop.value; scaleY = pop.value },
        )
        if (count >= 0) {
            // A zero shows no number, and no gap for one either, so the icon stays centred.
            AnimatedVisibility(
                showCount && count > 0,
                enter = fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()) + expandHorizontally(MaterialTheme.motionScheme.fastSpatialSpec()),
                exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) + shrinkHorizontally(MaterialTheme.motionScheme.fastSpatialSpec()),
            ) { Row { Count(count) } }
        }
    }
    }
    }
}

@Composable
private fun RowScope.Count(count: Long) {
    val motion = MaterialTheme.motionScheme
    AnimatedContent(
        targetState = count,
        transitionSpec = {
            val up = targetState > initialState
            val spatial = motion.fastSpatialSpec<IntOffset>()
            (slideInVertically(spatial) { if (up) it else -it } + fadeIn(motion.fastEffectsSpec())) togetherWith
                (slideOutVertically(spatial) { if (up) -it else it } + fadeOut(motion.fastEffectsSpec()))
        },
        // Numbers roll inside their own line instead of sliding over the icon and the row.
        modifier = Modifier.clipToBounds(),
        label = "count",
    ) { c ->
        // Shrinks to fit a narrow button or large system text: half a number reads as another number.
        val size = MaterialTheme.typography.labelLarge.fontSize
        Text(
            compactCount(c), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium,
            maxLines = 1, softWrap = false, modifier = Modifier.padding(start = 4.dp),
            autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(
                minFontSize = 9.sp / LocalDensity.current.fontScale.coerceAtLeast(1f), maxFontSize = size, stepSize = 0.5.sp,
            ),
        )
    }
}

@Composable
fun QuoteCard(post: Post, modifier: Modifier = Modifier, maxLines: Int = 6) {
    val nav = LocalNavigator.current
    val inList = LocalPaneRole.current == PaneRole.List
    Surface(
        onClick = { nav.open(PostKey(post.id, inList = inList)) },
        shape = RoundedCornerShape(20.dp),
        // A lighter card with an outline: it stands apart inside any card (a darker tone sat too close to them).
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth(),
    ) {
        // A quote is part of its quoting post: its own parts never join a card ⇄ page morph.
        androidx.compose.runtime.CompositionLocalProvider(com.grabsterstudios.materialx.ui.nav.LocalMorph provides com.grabsterstudios.materialx.ui.nav.Morph.None) {
        Column(Modifier.padding(vertical = 12.dp)) {
            PostHeader(post, Modifier.padding(horizontal = 12.dp), avatar = 28.dp, showMenu = false)
            if (post.text.isNotBlank()) {
                // A quoted post in another language reads translated too (its badge is in its header).
                val translation = rememberTranslation(post)
                val showing = translation?.showing == true
                RichText(
                    if (showing) translation!!.result!!.text else post.text, nav, style = MaterialTheme.typography.bodyMedium, maxLines = maxLines,
                    modifier = Modifier.padding(horizontal = 12.dp).padding(top = 8.dp), styles = if (showing) emptyList() else post.styles, bait = true,
                )
            }
            if (post.media.isNotEmpty()) {
                MediaGrid(post.media, post.sensitive, Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp), corner = 14.dp)
            }
        }
    }
    }
}

/** Poll options as pill-shaped bars filled to their share; the winner is emphasized. */
@Composable
fun PollView(poll: Poll, modifier: Modifier = Modifier) {
    val total = poll.options.sumOf { it.votes }.coerceAtLeast(1)
    val winner = poll.options.maxByOrNull { it.votes }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        poll.options.forEach { o ->
            val frac = o.votes.toFloat() / total
            val lead = o == winner
            Box(Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
                Box(
                    Modifier.fillMaxWidth(frac.coerceAtLeast(0.02f)).height(44.dp).clip(RoundedCornerShape(50))
                        .background(if (lead) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer),
                )
                Row(Modifier.fillMaxWidth().align(Alignment.Center).padding(horizontal = 18.dp)) {
                    Text(o.label, Modifier.weight(1f), fontWeight = if (lead) FontWeight.Bold else null, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${(frac * 100).toInt()}%", fontWeight = if (lead) FontWeight.Bold else null)
                }
            }
        }
        Text(
            "${compactCount(poll.totalVotes, showZero = true)} votes · ${if (poll.closed) "Final results" else "Open"}",
            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun LinkCardView(card: LinkCard, modifier: Modifier = Modifier) {
    val uri = LocalUriHandler.current
    val container = LocalAppContainer.current
    Surface(
        onClick = { uri.openUri(container.cleanLink(card.url)) }, shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest, modifier = modifier.fillMaxWidth(),
    ) {
        if (card.large && card.imageUrl != null) {
            Column {
                AsyncImage(card.imageUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().height(180.dp))
                CardText(card, Modifier.padding(14.dp))
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (card.imageUrl != null) {
                    AsyncImage(
                        card.imageUrl, null, contentScale = ContentScale.Crop,
                        modifier = Modifier.padding(8.dp).size(84.dp).clip(RoundedCornerShape(14.dp)),
                    )
                }
                CardText(card, Modifier.padding(12.dp))
            }
        }
    }
}

@Composable
private fun CardText(card: LinkCard, modifier: Modifier) {
    Column(modifier) {
        card.domain?.let { Text(it, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, maxLines = 1) }
        card.title?.let { Text(it, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis) }
    }
}

@Composable
fun CommunityNoteView(
    note: String, modifier: Modifier = Modifier, url: String? = null,
    links: List<TextLink> = emptyList(),
) {
    val nav = LocalNavigator.current
    // The whole note (with its sources and ratings) opens on x.com; links inside it open directly.
    val open = { url?.let { nav.open(WebKey(it, "Community note")) } ?: Unit }
    Surface(
        onClick = open, enabled = url != null,
        color = MaterialTheme.colorScheme.tertiaryContainer, contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        shape = RoundedCornerShape(20.dp), modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = if (url != null) 4.dp else 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Info, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Readers added context", style = MaterialTheme.typography.titleSmallEmphasized)
            }
            Spacer(Modifier.height(6.dp))
            RichText(
                note, nav, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onTertiaryContainer,
                extraLinks = links,
            )
            if (url != null) {
                TextButton(
                    onClick = open, modifier = Modifier.align(Alignment.End).heightIn(min = 48.dp),
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onTertiaryContainer),
                ) { Text("Read the note") }
            }
        }
    }
}

/**
 * Background of the action pills (reply, repost, like…) when the card they sit on is itself a
 * high container (the hero post on a thread page): there the default pill tone was too close.
 */
val LocalActionPillColor = compositionLocalOf<Color?> { null }

/** Draws as usual, and keeps a copy of what was drawn in [layer] (for the composer's morph). */
private fun Modifier.recordInto(layer: GraphicsLayer): Modifier =
    drawWithContent {
        layer.record { this@drawWithContent.drawContent() }
        drawLayer(layer)
    }

/**
 * A rounded rectangle between fully round ([round] = 1: a pill or circle at any size) and [corner]
 * corners ([round] = 0), measured from the size it's drawn at.
 */
@androidx.compose.runtime.Immutable
private data class PillShape(val round: Float, val corner: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val half = size.minDimension / 2f
        val r = androidx.compose.ui.util.lerp(with(density) { corner.toPx() }.coerceAtMost(half), half, round.coerceIn(0f, 1f))
        return Outline.Rounded(RoundRect(0f, 0f, size.width, size.height, CornerRadius(r)))
    }
}
