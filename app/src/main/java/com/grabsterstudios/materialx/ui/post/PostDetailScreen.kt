package com.grabsterstudios.materialx.ui.post

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.designsystem.ChoiceChipsRow
import com.grabsterstudios.materialx.model.Post
import com.grabsterstudios.materialx.model.TimelineItem
import com.grabsterstudios.materialx.network.XRepository.ReplySort
import com.grabsterstudios.materialx.ui.common.compactCount
import com.grabsterstudios.materialx.ui.common.fullTime
import com.grabsterstudios.materialx.ui.common.relativeTime
import com.grabsterstudios.materialx.ui.nav.LocalBottomInset
import com.grabsterstudios.materialx.ui.nav.LocalNavigator
import com.grabsterstudios.materialx.ui.nav.PostKey
import com.grabsterstudios.materialx.ui.nav.sharedPost
import com.grabsterstudios.materialx.ui.nav.sharedPostContent
import com.grabsterstudios.materialx.ui.timeline.rememberTimeline
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap

private val AVATAR = 40.dp
private val ROW_START = 16.dp
private val ROW_TOP = 12.dp
/** Extra start padding per branch level of a reply thread. */
private val DEPTH_INDENT = 20.dp

/** How often an open post refreshes its numbers. */
/** How often an open post asks for its numbers when X's live stream is down. */
private const val LIVE_COUNTS_MS = 30_000L
/** With the stream up (likes, reposts, views pushed), only replies and quotes need asking for. */
private const val LIVE_SLOW_MS = 120_000L

/**
 * A post and its conversation (D21). Earlier posts in the thread fold into a chip above a large
 * hero card; replies follow on one continuous rounded sheet with dividers, a reply chain joined
 * by a line from avatar to avatar, so nothing reads as a separate post from the feed.
 *
 * [heroVisible] is false in the right column of the two-pane layout when the post was opened from
 * the feed on the left: it stays visible (highlighted) there, so it isn't repeated here.
 */
@Composable
fun PostDetailScreen(id: String, heroVisible: Boolean = true) {
    val nav = LocalNavigator.current
    val repo = LocalAppContainer.current.repo
    var sort by rememberSaveable { mutableStateOf(ReplySort.Relevant) }
    val vm = rememberTimeline("detail-$id-${sort.name}") { cursor -> repo.tweetDetail(id, sort, cursor) }
    val container = LocalAppContainer.current
    val state by vm.state.collectAsStateWithLifecycle()
    val deleted by container.deletedPosts.collectAsStateWithLifecycle()
    // This post deleted: close it. A reply posted to it (or within its thread): refresh to show it.
    LaunchedEffect(deleted) { if (id in deleted) nav.back() }
    LaunchedEffect(id) {
        container.createdPosts.collect { (_, replyTo) ->
            if (replyTo != null && (replyTo == id || vm.state.value.items.any { it is TimelineItem.PostItem && it.post.id == replyTo || it is TimelineItem.Thread && it.posts.any { p -> p.id == replyTo } })) {
                kotlinx.coroutines.delay(800) // X needs a moment before the reply shows in the thread
                vm.refresh()
            }
        }
    }
    val s = if (deleted.isEmpty()) state else state.copy(items = state.items.mapNotNull { item ->
        when (item) {
            is TimelineItem.PostItem -> item.takeUnless { it.post.id in deleted && it.post.id != id }
            is TimelineItem.Thread -> item.posts.filter { it.id !in deleted }.takeIf { it.isNotEmpty() }?.let { item.copy(posts = it) }
            else -> item
        }
    })
    var showEarlier by rememberSaveable(id) { mutableStateOf(false) }
    // The page's first frames only build the top bar and the post itself, so the morph out of
    // the card starts on time; the replies section joins two frames later, while the page is
    // still fading in (D54).
    // Saved, so coming back to the page restores its scroll position with every item there.
    var settled by rememberSaveable(id) { mutableStateOf(false) }
    LaunchedEffect(id) { if (!settled) { repeat(2) { withFrameNanos { } }; settled = true } }
    val list = rememberLazyListState()
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()

    LaunchedEffect(list, vm) {
        snapshotFlow {
            val info = list.layoutInfo
            // With the count: a first page that fits on screen still asks for the next one once it lands
            // (near-the-end alone was already true while loading, so it never fired again).
            ((info.visibleItemsInfo.lastOrNull()?.index ?: 0) >= info.totalItemsCount - 6) to info.totalItemsCount
        }.distinctUntilChanged().collect { (nearEnd, _) -> if (nearEnd) vm.loadMore() }
    }

    // X sometimes sends the post itself inside a conversation module (parsed as a Thread): split
    // that thread so the post is found and its replies show (otherwise none appeared at all).
    val items = s.items.flatMap { item ->
        if (item is TimelineItem.Thread && item.posts.any { it.id == id }) item.posts.map { TimelineItem.PostItem("${item.key}-${it.id}", it) }
        else listOf(item)
    }
    val focalIndex = items.indexOfFirst { it is TimelineItem.PostItem && it.post.id == id }
    // The post itself shows at once from the cache while the thread (TweetDetail) loads or retries.
    // Its newest copy is kept across sort changes (each sort loads anew; falling back to the older
    // cached card made the numbers jump back and forth).
    val loaded = (items.getOrNull(focalIndex) as? TimelineItem.PostItem)?.post
    var kept by remember(id) { mutableStateOf(PostCache[id]) }
    // Each sort keeps its own copy from when it loaded; counts only grow, so the highest wins and
    // going back to an earlier sort never shows older numbers.
    LaunchedEffect(loaded) { if (loaded != null) kept = newestCounts(kept, loaded) }

    // Live numbers: X pushes likes, reposts and views while the post is on screen (livePost). As a
    // fallback, and for replies and quotes, one small request every 30 s if the stream is down,
    // every 2 min if it's up
    // (stops in the background and when the page closes). Likes, reposts and bookmarks go through
    // the shared interaction state, so every screen shows them; replies, quotes and views here.
    var live by remember(id) { mutableStateOf<Post?>(null) }
    val foreground by container.foreground.collectAsStateWithLifecycle()
    LaunchedEffect(id, foreground) {
        if (!foreground) return@LaunchedEffect
        while (true) {
            kotlinx.coroutines.delay(if (container.liveCounts.connected.value) LIVE_SLOW_MS else LIVE_COUNTS_MS)
            runCatching { repo.post(id) }.getOrNull()?.let { fresh ->
                live = fresh
                container.interactions.refresh(fresh)
            }
        }
    }
    val focal = (if (loaded != null) newestCounts(kept, loaded) else kept)?.let { base ->
        live?.let { l -> base.copy(replyCount = l.replyCount, quoteCount = l.quoteCount, viewCount = l.viewCount ?: base.viewCount) } ?: base
    }
    val ancestors = if (focalIndex > 0) items.take(focalIndex).filterIsInstance<TimelineItem.PostItem>().map { it.post } else emptyList()
    // Replies: single posts and reply chains, each one group on the sheet.
    val replies: List<Pair<String, List<Post>>> = if (focalIndex < 0) emptyList() else items.drop(focalIndex + 1).mapNotNull {
        when (it) {
            is TimelineItem.PostItem -> it.key to listOf(it.post)
            is TimelineItem.Thread -> it.key to it.posts
            else -> null
        }
    }.let(::joinAnswers)
    // The direct parent always shows; anything older folds into a chip until asked for.
    val shownAncestors = if (showEarlier) ancestors else ancestors.takeLast(1)
    val hiddenCount = ancestors.size - shownAncestors.size

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = {
                    if (heroVisible || focal == null) Text("Post", style = MaterialTheme.typography.titleLargeEmphasized)
                    else Column {
                        Text("Thread", style = MaterialTheme.typography.titleLargeEmphasized)
                        Text("${focal.author.name} · @${focal.author.handle}", style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                },
                navigationIcon = { IconButton(onClick = nav::back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                scrollBehavior = scroll,
            )
        },
        contentWindowInsets = WindowInsets(0),
    ) { padding ->
        LazyColumn(
            state = list,
            modifier = Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()),
            contentPadding = PaddingValues(bottom = LocalBottomInset.current + 8.dp),
        ) {
            when {
                s.initialLoading && focal == null -> item("loading") { Box(Modifier.fillMaxWidth().padding(48.dp), Alignment.Center) { LoadingIndicator() } }
                focal == null && s.error != null -> item("error") {
                    Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(s.error, style = MaterialTheme.typography.bodyLarge)
                        Spacer(Modifier.height(12.dp))
                        OutlinedButton(onClick = { vm.retry() }) { Text("Retry") }
                    }
                }
            }
            if (focal != null) {
                if (hiddenCount > 0) {
                    item("earlier") {
                        FilledTonalButton(
                            onClick = { showEarlier = true },
                            modifier = Modifier.padding(start = 12.dp, top = 4.dp, bottom = 4.dp),
                        ) {
                            Icon(Icons.Filled.UnfoldMore, null)
                            Spacer(Modifier.width(8.dp))
                            Text(if (hiddenCount == 1) "Show 1 earlier post" else "Show $hiddenCount earlier posts")
                        }
                    }
                }
                if (shownAncestors.isNotEmpty()) {
                    item("ancestors") {
                        Sheet(Modifier.padding(top = 4.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, top = true, bottom = true) {
                            shownAncestors.forEachIndexed { i, p ->
                                // Every ancestor connects down toward the post below it.
                                ReplyRow(p, lineTop = i > 0, lineBottom = true)
                            }
                        }
                    }
                }
                if (heroVisible) item("hero") { HeroPost(focal, connected = shownAncestors.isNotEmpty()) }
                if (settled) item("replies-header") {
                    Column(Modifier.padding(top = if (heroVisible) 8.dp else 4.dp)) {
                        Row(Modifier.padding(horizontal = 24.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("Replies", style = MaterialTheme.typography.titleLargeEmphasized)
                            if (focal.replyCount > 0) {
                                Text(
                                    " · ${compactCount(focal.replyCount)}", style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        ChoiceChipsRow(
                            ReplySort.entries, sort, { sort = it },
                            { when (it) { ReplySort.Relevant -> "Top"; ReplySort.Recent -> "Recent"; ReplySort.Likes -> "Most liked" } },
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                        )
                        // The author limited replies: say so, like x.com ("Who can reply?"). A change made
                        // from the menu here shows at once, in X's words.
                        val changed = LocalAppContainer.current.interactions.replyControls.collectAsStateWithLifecycle().value[focal.id]
                        val limit = if (changed == null) focal.replyLimit else when (changed) {
                            com.grabsterstudios.materialx.model.ReplyControl.Everyone -> null
                            com.grabsterstudios.materialx.model.ReplyControl.Following -> "Only accounts @${focal.author.handle} follows or mentioned can reply."
                            com.grabsterstudios.materialx.model.ReplyControl.Verified -> "Only verified accounts can reply."
                            com.grabsterstudios.materialx.model.ReplyControl.Mentioned -> "Only accounts @${focal.author.handle} mentioned can reply."
                        }
                        limit?.let { limit ->
                            Surface(
                                shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                            ) {
                                Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Outlined.Lock, null, Modifier.size(20.dp))
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text("Who can reply?", style = MaterialTheme.typography.titleSmallEmphasized)
                                        Text(limit, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                    }
                }
                if (settled && replies.isEmpty() && !s.appending && !s.initialLoading && s.error == null) {
                    item("no-replies") {
                        Text(
                            if (focal.replyLimit != null) "No replies here yet." else "No replies yet.", color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                        )
                    }
                }
                if (settled) itemsIndexed(replies, key = { _, r -> r.first }) { i, (_, posts) ->
                    Sheet(
                        Modifier.padding(top = if (i == 0) 8.dp else 0.dp).animateItem(),
                        top = i == 0, bottom = i == replies.lastIndex,
                    ) {
                        if (i > 0) HorizontalDivider(Modifier.padding(start = ROW_START + AVATAR + 12.dp, end = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        // Who answers whom: connectors for straight chains, indents + "Replying to" where it branches.
                        val placed = remember(posts, focal.id) { placeReplies(posts, focal) }
                        posts.forEachIndexed { j, p ->
                            ReplyRow(p, lineTop = placed[j].connectedAbove, lineBottom = placed.getOrNull(j + 1)?.connectedAbove == true, placement = placed[j])
                        }
                    }
                }
                if (!settled) Unit
                else if (s.appending || s.initialLoading) item("append") { Box(Modifier.fillMaxWidth().padding(24.dp), Alignment.Center) { LoadingIndicator() } }
                else if (s.error != null) item("append-error") {
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(if (focalIndex < 0) "Replies couldn't load. ${s.error}" else s.error, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        OutlinedButton(onClick = { vm.retry() }) { Text("Retry") }
                    }
                }
            }
        }
    }
}

/** A slice of the continuous replies sheet: rounded only where the sheet starts or ends. */
@Composable
private fun Sheet(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.surfaceContainer,
    top: Boolean, bottom: Boolean,
    content: @Composable () -> Unit,
) {
    val r = 28.dp
    Surface(
        color = color,
        shape = RoundedCornerShape(
            topStart = if (top) r else 0.dp, topEnd = if (top) r else 0.dp,
            bottomStart = if (bottom) r else 0.dp, bottomEnd = if (bottom) r else 0.dp,
        ),
        modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp),
    ) { Column { content() } }
}

/**
 * One post inside the sheet: avatar column on the left with optional connector lines above and
 * below it, then name, text, media and compact actions. Tapping opens it (morphing on compact).
 */
@Composable
private fun ReplyRow(post: Post, lineTop: Boolean, lineBottom: Boolean, placement: ReplyPlacement? = null) {
    @Suppress("NAME_SHADOWING") val post = livePost(post)
    val nav = LocalNavigator.current
    val scheme = MaterialTheme.colorScheme
    val line = scheme.outlineVariant
    val depth = placement?.depth ?: 0
    val indent = DEPTH_INDENT * depth
    // One colour per level, so a branch can be followed down the page.
    val rails = listOf(scheme.primary, scheme.tertiary, scheme.secondary)
    Row(
        Modifier.fillMaxWidth()
            .sharedPost(post.id)
            .sharedPostContent(post.id)
            .clickable { nav.open(PostKey(post.id)) }
            .drawBehind {
                val x = (ROW_START + indent + AVATAR / 2).toPx()
                val w = 2.dp.toPx()
                if (lineTop) drawLine(line, Offset(x, 0f), Offset(x, (ROW_TOP - 4.dp).toPx()), w)
                if (lineBottom) drawLine(line, Offset(x, (ROW_TOP + AVATAR + 4.dp).toPx()), Offset(x, size.height), w)
                for (level in 1..depth) {
                    val rx = (ROW_START + DEPTH_INDENT * (level - 1) + 4.dp).toPx()
                    drawLine(
                        rails[(level - 1) % rails.size].copy(alpha = 0.7f), Offset(rx, 4.dp.toPx()), Offset(rx, size.height - 4.dp.toPx()),
                        3.dp.toPx(), StrokeCap.Round,
                    )
                }
            }
            .padding(start = ROW_START + indent, end = 4.dp, top = ROW_TOP, bottom = 8.dp),
    ) {
        Avatar(post.author, AVATAR)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            post.author.name, style = MaterialTheme.typography.titleSmallEmphasized,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
                        )
                        VerifiedBadge(post.author.verification)
                        if (placement?.byAuthor == true) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = scheme.primaryContainer, contentColor = scheme.onPrimaryContainer,
                                modifier = Modifier.padding(start = 6.dp),
                            ) { Text("Author", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)) }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "@${post.author.handle} · ${relativeTime(post.createdAt)}",
                            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
                        )
                        SlopLabel(post, Modifier.padding(start = 6.dp))
                    }
                }
                PostMenu(post)
            }
            placement?.replyingTo?.let { handle ->
                Text(
                    "Replying to @$handle", style = MaterialTheme.typography.labelLarge, color = scheme.primary,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp),
                )
            }
            PostBody(post, Modifier.padding(end = 12.dp), showReplyingTo = false, collapsible = true)
            StatsLine(post, Modifier.padding(top = 8.dp, end = 12.dp))
            ActionRow(post, Modifier.padding(top = 6.dp, end = 8.dp))
        }
    }
}

/** The post a detail screen is about: big avatar and text, time + stats on one line, large actions. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeroPost(post: Post, connected: Boolean) {
    @Suppress("NAME_SHADOWING") val post = livePost(post)
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = if (connected) 2.dp else 4.dp).sharedPost(post.id),
    ) {
        CompositionLocalProvider(LocalActionPillColor provides MaterialTheme.colorScheme.surfaceBright) {
        Column(Modifier.sharedPostContent(post.id).padding(top = 18.dp, bottom = 12.dp)) {
            PostHeader(post, Modifier.padding(start = 18.dp, end = 4.dp), avatar = 52.dp)
            PostBody(post, Modifier.padding(horizontal = 18.dp), large = true)
            FlowRow(
                Modifier.padding(start = 18.dp, end = 18.dp, top = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.Medium)) { append(fullTime(post.createdAt)) }
                        if (post.isEdited) append(" · Edited")
                    },
                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                StatsLine(post, large = true)
            }
            ActionRow(post, Modifier.padding(start = 12.dp, end = 12.dp, top = 14.dp), large = true)
        }
        }
    }
}
