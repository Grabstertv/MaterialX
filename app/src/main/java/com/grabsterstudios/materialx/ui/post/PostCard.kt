package com.grabsterstudios.materialx.ui.post

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.toShape
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import com.grabsterstudios.materialx.ui.common.compactCount
import com.grabsterstudios.materialx.ui.nav.sharedPost
import com.grabsterstudios.materialx.ui.nav.sharedPostContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.grabsterstudios.materialx.model.Post
import com.grabsterstudios.materialx.ui.common.RichText
import com.grabsterstudios.materialx.ui.nav.LocalNavigator
import com.grabsterstudios.materialx.ui.nav.PostKey
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.model.User
import com.grabsterstudios.materialx.ui.nav.LocalPaneRole
import com.grabsterstudios.materialx.ui.nav.LocalSelectedPostId
import com.grabsterstudios.materialx.ui.nav.PaneRole
import com.grabsterstudios.materialx.ui.nav.ProfileKey
import com.grabsterstudios.materialx.ui.slop.SlopVeiled
import com.grabsterstudios.materialx.ui.slop.rememberSlopInfo

/** Where a card sits in a connected group (an M3E segmented list): drives its corner radii. */
enum class CardPosition { Single, First, Middle, Last }

private val OUTER = 28.dp
private val INNER = 6.dp

/** Corners for a card at [position]; [outer] shrinks while pressed for a tactile shape morph. */
fun cardShape(position: CardPosition, outer: Dp): Shape = when (position) {
    CardPosition.Single -> RoundedCornerShape(outer)
    CardPosition.First -> RoundedCornerShape(outer, outer, INNER, INNER)
    CardPosition.Middle -> RoundedCornerShape(INNER)
    CardPosition.Last -> RoundedCornerShape(INNER, INNER, outer, outer)
}

/**
 * A post as an M3 Expressive card: tonal container with large rounded corners that tighten when
 * pressed, a header row (avatar, emphasized name, handle · time, menu), full-width content and a
 * row of big toggle buttons. Posts in a thread are drawn as one connected group ([position]).
 */
@Composable
fun PostCard(
    post: Post,
    modifier: Modifier = Modifier,
    socialContext: String? = null,
    position: CardPosition = CardPosition.Single,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
) {
    val nav = LocalNavigator.current
    // Live numbers while it's on screen (pushed by X as they change).
    val shown = livePost(post.repostOf ?: post)
    // Known to other screens from the moment it's drawn (a tapped profile or post opens filled in).
    SideEffect { PostCache.put(shown) }
    val role = LocalPaneRole.current
    val selected = role == PaneRole.List && LocalSelectedPostId.current == shown.id
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val motion = MaterialTheme.motionScheme
    val outer by animateDpAsState(if (pressed) 18.dp else if (selected) 36.dp else OUTER, motion.fastSpatialSpec(), label = "corner")
    // The post open on the right is lifted and tinted in the feed, so the two columns read as one.
    val color by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primaryContainer else containerColor, motion.defaultEffectsSpec(), label = "selected",
    )
    val lift by animateDpAsState(if (selected) 6.dp else 0.dp, motion.defaultSpatialSpec(), label = "lift")

    Surface(
        onClick = { nav.open(PostKey(shown.id, inList = role == PaneRole.List)) },
        shape = cardShape(position, outer),
        color = color,
        shadowElevation = lift,
        interactionSource = interaction,
        // Connected cards sit 2dp apart; groups and single cards get 8dp between them.
        modifier = modifier.fillMaxWidth().padding(
            start = 12.dp, end = 12.dp,
            top = if (position == CardPosition.Single || position == CardPosition.First) 4.dp else 1.dp,
            bottom = if (position == CardPosition.Single || position == CardPosition.Last) 4.dp else 1.dp,
        ).sharedPost(shown.id),
    ) {
        val accent = MaterialTheme.colorScheme.tertiary
        val reposted = post.repostOf != null
        Column(
            Modifier
                .sharedPostContent(shown.id)
                // Reposts carry a tertiary edge so they read differently from originals at a glance.
                .then(if (reposted) Modifier.drawBehind {
                    val w = 4.dp.toPx()
                    drawRoundRect(accent, Offset(0f, 28.dp.toPx()), Size(w, size.height - 56.dp.toPx()), CornerRadius(w, w))
                } else Modifier)
                .padding(top = 14.dp, bottom = 8.dp),
        ) {
            when {
                reposted -> RepostHeader(post.author)
                socialContext != null -> ContextChip(if (socialContext.contains("Pinned", true)) Icons.Filled.PushPin else null, socialContext)
            }
            PostHeader(shown, Modifier.padding(start = 16.dp, end = 4.dp))
            val slop = rememberSlopInfo(shown)
            SlopVeiled(shown, slop) { PostBody(shown, Modifier.padding(horizontal = 16.dp), collapsible = true) }
            StatsLine(shown, Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp))
            ActionRow(shown, Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp))
        }
    }
}

/** Everything between the header and the actions. Shared with the focal post in detail. */
@Composable
fun PostBody(
    post: Post, modifier: Modifier = Modifier, large: Boolean = false, showReplyingTo: Boolean = true,
    /** In lists: a long text shows its first lines with "Show more" (when that setting is on). */
    collapsible: Boolean = false,
) {
    val nav = LocalNavigator.current
    val container = LocalAppContainer.current
    val shorten = collapsible && container.shortenLongPosts.collectAsStateWithLifecycle().value
    val expanded = post.id in expandedPosts
    var cut by remember(post.id) { mutableStateOf(false) }
    val motion = MaterialTheme.motionScheme
    // A steady gap under the header whatever comes first (text, media, a quote), so photos never
    // butt up against the avatar.
    Column(modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (post.inReplyToHandle != null && !large && showReplyingTo) {
            Text(
                "Replying to @${post.inReplyToHandle}",
                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        if (post.text.isNotBlank()) {
            // Grows and shrinks in place on the spatial spring, so the card below follows smoothly.
            Column(Modifier.animateContentSize(motion.defaultSpatialSpec())) {
                RichText(
                    post.text, nav,
                    style = if (large) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyLarge,
                    styles = post.styles,
                    bait = true,
                    maxLines = if (shorten && !expanded) COLLAPSED_LINES else Int.MAX_VALUE,
                    onOverflow = { if (!expanded) cut = it },
                )
                if (shorten && (cut || expanded)) {
                    TextButton(
                        onClick = { if (expanded) expandedPosts.remove(post.id) else expandedPosts.add(post.id) },
                        contentPadding = PaddingValues(horizontal = 0.dp),
                        modifier = Modifier.heightIn(min = 40.dp),
                    ) { Text(if (expanded) "Show less" else "Show more", style = MaterialTheme.typography.labelLarge) }
                }
            }
        }
        if (post.media.isNotEmpty()) MediaGrid(post.media, post.sensitive)
        post.poll?.let { PollView(it) }
        if (post.media.isEmpty() && post.quoted == null) post.card?.let { LinkCardView(it) }
        post.quoted?.let { QuoteCard(it) }
        post.communityNote?.let { CommunityNoteView(it, url = post.communityNoteUrl, links = post.communityNoteLinks) }
    }
}

/** "Name reposted": a tertiary clover badge with the repost icon, the reposter's face and name. */
@Composable
private fun RepostHeader(reposter: User) {
    val nav = LocalNavigator.current
    Row(
        Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp)
            .clip(RoundedCornerShape(50)).clickable { nav.open(ProfileKey(reposter.handle)) }
            .padding(end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            color = MaterialTheme.colorScheme.tertiary, contentColor = MaterialTheme.colorScheme.onTertiary,
            shape = MaterialShapes.Clover4Leaf.toShape(), modifier = Modifier.size(28.dp),
        ) { Box(contentAlignment = Alignment.Center) { Icon(Icons.Filled.Repeat, null, Modifier.size(16.dp)) } }
        Avatar(reposter, 22.dp, Modifier.padding(start = 8.dp), clickable = false)
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(reposter.name) }
                append(" reposted")
            },
            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.tertiary,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 8.dp),
        )
    }
}

/** Views · quotes · bookmarks in one quiet line; zero counts are left out. */
@Composable
fun StatsLine(post: Post, modifier: Modifier = Modifier, large: Boolean = false) {
    val stats = listOfNotNull(
        post.viewCount?.takeIf { it > 0 }?.let { Triple(Icons.Outlined.BarChart, it, "views") },
        post.quoteCount.takeIf { it > 0 }?.let { Triple(Icons.Outlined.FormatQuote, it, "quotes") },
        post.bookmarkCount.takeIf { it > 0 }?.let { Triple(Icons.Outlined.BookmarkBorder, it, "bookmarks") },
    )
    if (stats.isEmpty()) return
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    val style = if (large) MaterialTheme.typography.labelLarge else MaterialTheme.typography.labelMedium
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        stats.forEach { (icon, n, label) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, Modifier.size(if (large) 16.dp else 14.dp), tint = color)
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(compactCount(n)) }
                        append(" $label")
                    },
                    style = style, color = color, maxLines = 1, modifier = Modifier.padding(start = 4.dp),
                )
            }
        }
    }
}

/** A small tonal pill above the header: "Pinned", "X liked". */
@Composable
private fun ContextChip(icon: ImageVector?, text: String) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shape = RoundedCornerShape(50),
        modifier = Modifier.padding(start = 16.dp, bottom = 10.dp),
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, null, Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
            }
            Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** How many lines of a long post a list shows before "Show more". */
private const val COLLAPSED_LINES = 8

/** Posts opened with "Show more" this session, so scrolling away and back keeps them open. */
private val expandedPosts = mutableStateSetOf<String>()
