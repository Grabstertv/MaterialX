package com.grabsterstudios.materialx.ui.post

import androidx.compose.foundation.layout.FlowRow
import com.grabsterstudios.materialx.designsystem.Space
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import com.grabsterstudios.materialx.designsystem.LocalScreenReader
import com.grabsterstudios.materialx.ui.slop.coveredBy
import com.grabsterstudios.materialx.ui.slop.reveal
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.FavoriteBorder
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
import com.grabsterstudios.materialx.ui.nav.sharedPart
import com.grabsterstudios.materialx.ui.nav.morphingText
import com.grabsterstudios.materialx.ui.nav.TextMorphs
import com.grabsterstudios.materialx.ui.nav.TextSide
import androidx.compose.ui.text.TextLayoutResult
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
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.lerp
import com.grabsterstudios.materialx.designsystem.LocalActionColors
import com.grabsterstudios.materialx.designsystem.actionColors
import com.grabsterstudios.materialx.designsystem.actionColorsOnSelected
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.model.User
import com.grabsterstudios.materialx.ui.nav.KeyCursor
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

fun positionOf(i: Int, size: Int) = when {
    size == 1 -> CardPosition.Single
    i == 0 -> CardPosition.First
    i == size - 1 -> CardPosition.Last
    else -> CardPosition.Middle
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
    // Not primaryContainer: greyscale wallpaper colours make that light in dark mode, under light text.
    val scheme = MaterialTheme.colorScheme
    val picked by animateFloatAsState(if (selected) 1f else 0f, motion.defaultEffectsSpec(), label = "selected")
    val color = lerp(containerColor, scheme.secondaryContainer, picked.coerceIn(0f, 1f))
    // Its buttons and badges change along with it, so they stay apart from the tint (D89).
    val actions = if (picked <= 0f) LocalActionColors.current
        else scheme.actionColors().towards(scheme.actionColorsOnSelected(), picked.coerceIn(0f, 1f))
    val lift by animateDpAsState(if (selected) 6.dp else 0.dp, motion.defaultSpatialSpec(), label = "lift")

    val container = LocalAppContainer.current
    val slop = rememberSlopInfo(shown)
    // With TalkBack the card is one stop that reads the whole post, its buttons as actions (D79).
    val speech = if (LocalScreenReader.current) rememberPostSpeech(post, shown, socialContext, slop) else null
    Surface(
        onClick = {
            // The thread is asked for now, so it's usually there by the time the post has opened (D69).
            if (role != PaneRole.List) DetailPrefetch.start(container.appScope, container.repo, shown.id)
            nav.open(PostKey(shown.id, inList = role == PaneRole.List))
        },
        shape = cardShape(position, outer),
        color = color,
        shadowElevation = lift,
        border = if (KeyCursor.postId == shown.id) androidx.compose.foundation.BorderStroke(3.dp, MaterialTheme.colorScheme.primary) else null,
        interactionSource = interaction,
        // Connected cards sit 2dp apart; groups and single cards get 8dp between them.
        modifier = modifier.fillMaxWidth().padding(
            start = Space.page, end = Space.page,
            top = if (position == CardPosition.Single || position == CardPosition.First) 4.dp else 1.dp,
            bottom = if (position == CardPosition.Single || position == CardPosition.Last) 4.dp else 1.dp,
        ).then(speech ?: Modifier).sharedPost(shown.id, cardShape(position, outer)),
    ) {
        val accent = MaterialTheme.colorScheme.tertiary
        val reposted = post.repostOf != null
        CompositionLocalProvider(LocalActionColors provides actions) {
        Column(
            Modifier
                .sharedPostContent(shown.id)
                // Reposts carry a tertiary edge so they read differently from originals at a glance.
                .then(if (reposted) Modifier.drawBehind {
                    val w = 4.dp.toPx()
                    drawRoundRect(accent, Offset(0f, 28.dp.toPx()), Size(w, size.height - 56.dp.toPx()), CornerRadius(w, w))
                } else Modifier)
                .padding(top = if (reposted) Space.xs else Space.m, bottom = Space.xs)
                .then(if (speech != null) Modifier.clearAndSetSemantics {} else Modifier),
        ) {
            when {
                reposted -> RepostHeader(post.author)
                socialContext != null -> ContextChip(if (socialContext.contains("Pinned", true)) Icons.Filled.PushPin else null, socialContext)
            }
            PostHeader(shown, Modifier.padding(start = Space.m, end = Space.xs))
            SlopVeiled(shown, slop) { PostBody(shown, Modifier.padding(horizontal = Space.m), collapsible = true) }
            StatsLine(shown, Modifier.padding(start = Space.m, end = Space.m, top = Space.s))
            // The buttons sit 8dp in from the sides and the bottom (they're 4dp shorter than their touch
            // area at each end), so their round ends follow the card's corners.
            ActionRow(shown, Modifier.padding(start = Space.s, end = Space.s, top = Space.s))
        }
        }
    }
}

/** The card's spoken text and its actions, for a screen reader. */
@Composable
private fun rememberPostSpeech(post: Post, shown: Post, context: String?, slop: com.grabsterstudios.materialx.ui.slop.SlopInfo?): Modifier {
    val container = LocalAppContainer.current
    val nav = LocalNavigator.current
    val compose = com.grabsterstudios.materialx.ui.compose.LocalCompose.current
    val viewer = com.grabsterstudios.materialx.ui.nav.LocalMediaViewer.current
    val share = rememberPostShare()
    val inList = LocalPaneRole.current == PaneRole.List
    val interactions = container.interactions
    val state = interactions.posts.collectAsStateWithLifecycle().value[shown.id] ?: interactions.stateOf(shown)
    val translation = rememberTranslation(shown)
    val covered = coveredBy(shown, slop)
    val text = translation?.takeIf { it.showing }?.result?.text ?: shown.text
    val said = postSpeech(shown, state, text, post.author.takeIf { post.repostOf != null }, context, covered)
    fun action(label: String, run: () -> Unit) = CustomAccessibilityAction(label) { run(); true }
    val actions = buildList {
        if (covered != null) add(action("Show post") { reveal(shown) })
        add(action(if (state.liked) "Unlike" else "Like") { interactions.toggleLike(shown) })
        add(action("Reply") { compose.open(com.grabsterstudios.materialx.ui.compose.ComposeRequest(replyTo = shown)) })
        add(action(if (state.reposted) "Undo repost" else "Repost") { interactions.toggleRepost(shown) })
        add(action("Quote") { compose.open(com.grabsterstudios.materialx.ui.compose.ComposeRequest(quote = shown)) })
        add(action(if (state.bookmarked) "Remove bookmark" else "Bookmark") { interactions.toggleBookmark(shown) })
        add(action("Copy link") { share.copyLink(shown) })
        add(action("Copy embed link") { share.copyEmbed(shown) })
        add(action("Share link") { share.shareLink(shown) })
        add(action("Share embed link") { share.shareEmbed(shown) })
        add(action("Open profile") { nav.open(ProfileKey(shown.author.handle)) })
        // Covered or sensitive media stays behind its own warning, on the post's page.
        if (shown.media.isNotEmpty() && !shown.sensitive && covered == null) add(action("View media") { viewer.open(shown.media, 0) })
        shown.quoted?.let { q -> add(action("Open quoted post") { nav.open(PostKey(q.id, inList = inList)) }) }
    }
    return Modifier.semantics { contentDescription = said; customActions = actions }
}

/** Everything between the header and the actions. Shared with the focal post in detail. */
@Composable
fun PostBody(
    post: Post, modifier: Modifier = Modifier, large: Boolean = false, showReplyingTo: Boolean = true,
    /** In lists: a long text shows its first lines with "Show more" (when that setting is on). */
    collapsible: Boolean = false,
    /** Which copy of the post this is, for the text morph (D68, D69). */
    side: TextSide = if (large) TextSide.Page else TextSide.Card,
) {
    val nav = LocalNavigator.current
    val container = LocalAppContainer.current
    val shorten = collapsible && container.shortenLongPosts.collectAsStateWithLifecycle().value
    val expanded = post.id in expandedPosts
    var cut by remember(post.id) { mutableStateOf(false) }
    val motion = MaterialTheme.motionScheme
    // A steady gap under the header whatever comes first (text, media, a quote), so photos never
    // butt up against the avatar.
    Column(modifier.padding(top = Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
        if (post.inReplyToHandle != null && !large && showReplyingTo) {
            Text(
                "Replying to @${post.inReplyToHandle}",
                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        if (post.text.isNotBlank()) {
            // In another language: shown translated, in place (D67); the header badge flips to the original.
            val translation = rememberTranslation(post)
            // Card ⇄ page: the words move and grow between the two copies (D68).
            val textLayout = remember { arrayOfNulls<TextLayoutResult>(1) }
            // Grows and shrinks in place on the spatial spring, so the card below follows smoothly.
            Column(Modifier.animateContentSize(motion.defaultSpatialSpec())) {
                RichText(
                    if (translation?.showing == true) translation.result!!.text else post.text, nav,
                    modifier = Modifier.morphingText(post.id, side) { textLayout[0] },
                    onLayout = { textLayout[0] = it; TextMorphs.put(post.id, side, it) },
                    style = if (large) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyLarge,
                    styles = if (translation?.showing == true) emptyList() else post.styles,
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
        if (post.media.isNotEmpty()) MediaGrid(post.media, post.sensitive, Modifier.sharedPart(post.id, "media"))
        post.poll?.let { PollView(it, Modifier.sharedPart(post.id, "poll")) }
        post.spaceId?.let { com.grabsterstudios.materialx.ui.spaces.SpaceCard(it, Modifier.sharedPart(post.id, "space")) }
        if (post.media.isEmpty() && post.quoted == null) post.card?.let { LinkCardView(it, Modifier.sharedPart(post.id, "card")) }
        post.quoted?.let { QuoteCard(it, Modifier.sharedPart(post.id, "quote")) }
        post.communityNote?.let { CommunityNoteView(it, url = post.communityNoteUrl, links = post.communityNoteLinks) }
    }
}

/** "Name reposted": a tertiary clover badge with the repost icon, the reposter's face and name. */
@Composable
private fun RepostHeader(reposter: User) {
    val nav = LocalNavigator.current
    Row(
        // 48dp to touch; the card gives up its own padding for it, so it looks the same as 28dp.
        Modifier.padding(start = Space.m, end = Space.m)
            .clip(RoundedCornerShape(50)).clickable(onClickLabel = "Open profile") { nav.open(ProfileKey(reposter.handle)) }
            .heightIn(min = 48.dp).padding(end = Space.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            color = MaterialTheme.colorScheme.tertiary, contentColor = MaterialTheme.colorScheme.onTertiary,
            shape = MaterialShapes.Clover4Leaf.toShape(), modifier = Modifier.size(28.dp),
        ) { Box(contentAlignment = Alignment.Center) { Icon(Icons.Filled.Repeat, null, Modifier.size(16.dp)) } }
        Avatar(reposter, 24.dp, Modifier.padding(start = Space.s), clickable = false)
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(reposter.name) }
                append(" reposted")
            },
            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.tertiary,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = Space.s),
        )
    }
}

/**
 * Views · quotes · bookmarks in one quiet line; zero counts are left out. With [onOpen] (the open
 * post) reposts join in, likes too on your own posts ([own]), and those open the engagement sheet.
 */
@Composable
fun StatsLine(
    post: Post, modifier: Modifier = Modifier, large: Boolean = false,
    own: Boolean = false, onOpen: ((EngagementTab) -> Unit)? = null,
) {
    data class Stat(val icon: ImageVector, val n: Long, val label: String, val tab: EngagementTab? = null)
    val open = onOpen != null
    val stats = listOfNotNull(
        post.viewCount?.takeIf { it > 0 }?.let { Stat(Icons.Outlined.BarChart, it, if (it == 1L) "view" else "views") },
        post.repostCount.takeIf { open && it > 0 }?.let { Stat(Icons.Outlined.Repeat, it, "reposts", EngagementTab.Reposts) },
        post.quoteCount.takeIf { it > 0 }?.let { Stat(Icons.Outlined.FormatQuote, it, if (it == 1L) "quote" else "quotes", EngagementTab.Quotes) },
        post.likeCount.takeIf { open && own && it > 0 }?.let { Stat(Icons.Outlined.FavoriteBorder, it, "likes", EngagementTab.Likes) },
        post.bookmarkCount.takeIf { it > 0 }?.let { Stat(Icons.Outlined.BookmarkBorder, it, if (it == 1L) "bookmark" else "bookmarks") },
    )
    if (stats.isEmpty()) return
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    val style = if (large) MaterialTheme.typography.labelLarge else MaterialTheme.typography.labelMedium
    val items = @Composable {
        stats.forEach { (icon, n, label, tab) ->
            val tappable = tab != null && onOpen != null
            Row(
                if (!open) Modifier else Modifier
                    .clip(CircleShape)
                    .then(if (tappable) Modifier.clickable(role = Role.Button) { onOpen!!(tab!!) } else Modifier)
                    .heightIn(min = if (tappable) 48.dp else 40.dp)
                    .padding(horizontal = Space.s),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(icon, null, Modifier.size(if (large) 16.dp else 14.dp), tint = color)
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(compactCount(n)) }
                        append(" $label")
                    },
                    style = style, color = color, maxLines = 1, modifier = Modifier.padding(start = Space.xs),
                )
            }
        }
    }
    // On the open post there can be five: they wrap instead of running out of the card.
    if (open) FlowRow(modifier, itemVerticalAlignment = Alignment.CenterVertically) { items() }
    else Row(modifier, horizontalArrangement = Arrangement.spacedBy(Space.m), verticalAlignment = Alignment.CenterVertically) { items() }
}

/** A small tonal pill above the header: "Pinned", "X liked". */
@Composable
private fun ContextChip(icon: ImageVector?, text: String) {
    val card = LocalActionColors.current?.takeIf { it.selected }
    Surface(
        color = card?.repostOn ?: MaterialTheme.colorScheme.secondaryContainer,
        contentColor = card?.onRepostOn ?: MaterialTheme.colorScheme.onSecondaryContainer,
        shape = RoundedCornerShape(50),
        modifier = Modifier.padding(start = Space.m, bottom = Space.s),
    ) {
        Row(Modifier.padding(horizontal = Space.s, vertical = Space.xs), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, null, Modifier.size(16.dp))
                Spacer(Modifier.width(Space.xs))
            }
            Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** How many lines of a long post a list shows before "Show more". */
private const val COLLAPSED_LINES = 8

/** Posts opened with "Show more" this session, so scrolling away and back keeps them open. */
private val expandedPosts = mutableStateSetOf<String>()
