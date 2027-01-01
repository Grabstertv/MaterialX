package com.grabsterstudios.materialx.ui.post

import com.grabsterstudios.materialx.ui.common.pageCard
import com.grabsterstudios.materialx.ui.common.PageMessage
import com.grabsterstudios.materialx.ui.common.PageLoading
import com.grabsterstudios.materialx.designsystem.Space
import com.grabsterstudios.materialx.ui.common.scrollTarget
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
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
import com.grabsterstudios.materialx.adblock.FilterScope
import com.grabsterstudios.materialx.ui.filters.Collapsible
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.designsystem.ChoiceChipsRow
import com.grabsterstudios.materialx.designsystem.LocalActionColors
import com.grabsterstudios.materialx.designsystem.actionColors
import com.grabsterstudios.materialx.model.Post
import com.grabsterstudios.materialx.model.TimelineItem
import com.grabsterstudios.materialx.network.XRepository.ReplySort
import com.grabsterstudios.materialx.ui.common.compactCount
import com.grabsterstudios.materialx.ui.common.fullTime
import com.grabsterstudios.materialx.ui.common.relativeTime
import com.grabsterstudios.materialx.ui.nav.LocalBottomInset
import com.grabsterstudios.materialx.ui.nav.LocalNavigator
import com.grabsterstudios.materialx.ui.nav.PostKey
import com.grabsterstudios.materialx.ui.nav.morphPageFade
import com.grabsterstudios.materialx.ui.nav.sharedPost
import com.grabsterstudios.materialx.ui.nav.sharedPostContent
import com.grabsterstudios.materialx.ui.timeline.rememberTimeline
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.filled.VerticalAlignTop
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.gestures.scrollBy
import com.grabsterstudios.materialx.ui.nav.HeroEdge
import com.grabsterstudios.materialx.ui.nav.LocalListViewport
import com.grabsterstudios.materialx.ui.nav.LocalMorph
import com.grabsterstudios.materialx.ui.nav.Morph
import com.grabsterstudios.materialx.ui.nav.PartFit
import com.grabsterstudios.materialx.ui.nav.TextSide
import com.grabsterstudios.materialx.ui.nav.followHero
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.layout.layout
import com.grabsterstudios.materialx.ui.nav.sharedPart
import com.grabsterstudios.materialx.ui.nav.sharedRow

private val AVATAR = 40.dp
private val ROW_START = 16.dp
private val ROW_TOP = 16.dp
/** Extra start padding per branch level of a reply thread. */
private val DEPTH_INDENT = 16.dp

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
fun PostDetailScreen(
    id: String,
    heroVisible: Boolean = true,
    /** The post page this one was opened from (the page below it), if any. */
    openedFrom: String? = null,
    /** How many post pages in a row end here (1 = opened from a list); 2 or more shows the depth chip. */
    depth: Int = 1,
    /** The depth chip: back to the first post of this run of pages. */
    onDepth: () -> Unit = {},
) {
    val nav = LocalNavigator.current
    val repo = LocalAppContainer.current.repo
    var sort by rememberSaveable { mutableStateOf(ReplySort.Relevant) }
    val vm = rememberTimeline("detail-$id-${sort.name}", scope = FilterScope.Replies, focalId = id) { cursor ->
        // Asked for when the post was tapped (D69): usually here by the time the morph lands.
        (if (cursor == null && sort == ReplySort.Relevant) DetailPrefetch.take(id) else null) ?: repo.tweetDetail(id, sort, cursor)
    }
    // Opened from a reply row on the page below: the thread carries on from what that page showed.
    val seed = remember(id, openedFrom) { ThreadSeeds.get(id)?.takeIf { openedFrom != null && it.from == openedFrom } }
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
    // Not in memory: a post kept offline (D70) still opens without a connection.
    LaunchedEffect(id) { if (kept == null) container.offline.get(id)?.let { if (kept == null) kept = it } }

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
    val focalHidden = (items.getOrNull(focalIndex) as? TimelineItem.PostItem)?.post?.hasHiddenReplies == true
    // Until the thread loads, a page opened from a reply row already knows what was above it.
    val ancestors = if (focalIndex > 0) items.take(focalIndex).filterIsInstance<TimelineItem.PostItem>().map { it.post }
        else if (focalIndex < 0 && seed != null) seed.path else emptyList()
    // Replies: single posts and reply chains, each one group on the sheet, keyed by their first post
    // (so the seeded chain is the same item once the real thread arrives).
    val replies: List<Pair<String, List<Post>>> = if (focalIndex < 0) {
        if (seed != null && seed.below.isNotEmpty()) listOf(seed.below.first().id to seed.below) else emptyList()
    } else items.drop(focalIndex + 1).mapNotNull {
        when (it) {
            is TimelineItem.PostItem -> it.post.id to listOf(it.post)
            is TimelineItem.Thread -> it.posts.firstOrNull()?.let { p -> p.id to it.posts }
            else -> null
        }
    }.let(::joinAnswers).distinctBy { it.first }
    // The direct parent always shows; anything older folds into a chip until asked for. Opened from a
    // reply row, every post you came through stays (your path, D69).
    val pathIds = remember(seed) { seed?.path?.mapTo(HashSet()) { it.id } ?: emptySet() }
    val shownAncestors = when {
        showEarlier -> ancestors
        pathIds.isNotEmpty() -> ancestors.filterIndexed { i, p -> p.id in pathIds || i == ancestors.lastIndex }
        else -> ancestors.takeLast(1)
    }
    val hiddenCount = ancestors.size - shownAncestors.size
    // A reply opened from here: its page carries on from what this one shows (D69).
    val openReply: (Post, List<Post>, Float) -> Unit = { p, group, rowTop ->
        val f = focal
        if (f != null) {
            val (above, below) = chainAround(group, p)
            ThreadSeeds.put(p.id, ThreadSeed(from = id, path = shownAncestors + f + above, below = below, rowTop = rowTop))
        }
        // Its page has the post from its first frame, so the row can grow into it.
        PostCache.put(p)
        DetailPrefetch.start(container.appScope, repo, p.id)
        nav.open(PostKey(p.id))
    }
    val openAncestor: (Post, List<Post>, Float) -> Unit = { p, path, rowTop ->
        // The same going up the thread: what was above it stays above it, and it keeps its place.
        ThreadSeeds.put(p.id, ThreadSeed(from = id, path = path.takeWhile { it.id != p.id }, below = emptyList(), rowTop = rowTop))
        PostCache.put(p)
        DetailPrefetch.start(container.appScope, repo, p.id)
        nav.open(PostKey(p.id))
    }
    // Is the post itself on screen? If not, back brings it in from the list's edge (phantom below).
    // True before the first layout, so the post joins the morph from the very first frame.
    val heroShown by remember {
        derivedStateOf { list.layoutInfo.visibleItemsInfo.let { v -> v.isEmpty() || v.any { it.key == "hero" } } }
    }
    val viewport = remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    // Opened from a reply row: the post lands where its row was, the path rows above it. Set before
    // the list's first layout, so the morph's target is right from the first frame (a scroll after
    // layout moved the target mid-morph: the post went up, then came back down).
    var anchored by rememberSaveable(id) { mutableStateOf(seed == null) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val listTop = WindowInsets.statusBars.getTop(density) + with(density) { TopAppBarDefaults.TopAppBarExpandedHeight.toPx() }
    // The rows above can grow once they're laid out (pictures, the real thread arriving), and the list
    // keeps its top row still, which pushed the post down: hold it at its row's y while it lands.
    val freshAnchor = remember { !anchored }
    // A short thread has nothing below the post to scroll with: an empty end, exactly as tall as the
    // post needs to stay where its row was (none once the replies fill the screen).
    val room by remember(seed) {
        derivedStateOf {
            if (seed == null) 0 else {
                val info = list.layoutInfo
                val hero = info.visibleItemsInfo.firstOrNull { it.key == "hero" }
                // Before the first layout: plenty, so the post is in place from the very first frame.
                if (hero == null) (if (info.totalItemsCount == 0) ROOM_BEFORE_LAYOUT else 0) else {
                    val below = info.visibleItemsInfo.filter { it.index >= hero.index && it.key != "room" }.sumOf { it.size }
                    (info.viewportEndOffset - info.afterContentPadding - (seed.rowTop - listTop).toInt() - below).coerceAtLeast(0)
                }
            }
        }
    }
    LaunchedEffect(id) {
        if (!freshAnchor || seed == null) return@LaunchedEffect
        val target = (seed.rowTop - listTop).toInt()
        // Every frame (the empty end below may only be laid out a frame after it's needed).
        val until = System.nanoTime() + ANCHOR_HOLD_MS * 1_000_000
        while (System.nanoTime() < until) {
            withFrameNanos { }
            val offset = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == "hero" }?.offset ?: continue
            if (!list.isScrollInProgress && offset != target) list.scrollBy((offset - target).toFloat())
        }
    }
    if (!anchored && seed != null && focal != null) {
        val heroIndex = (if (hiddenCount > 0) 1 else 0) + (if (shownAncestors.isNotEmpty()) 1 else 0)
        list.requestScrollToItem(heroIndex, -(seed.rowTop - listTop).toInt().coerceAtLeast(0))
        androidx.compose.runtime.SideEffect { anchored = true }
    }
    // While the thread loads: quiet rows shaped like replies, never a spinner. Right away on a page
    // carried on from a reply row (they also give the post room to land where its row was).
    var slowLoad by remember(id) { mutableStateOf(false) }
    LaunchedEffect(id) { kotlinx.coroutines.delay(PLACEHOLDER_AFTER_MS); slowLoad = true }
    val placeholders = s.initialLoading && focalIndex < 0 && (seed != null || slowLoad)
    // Rows next to the post ride along with it as it grows out of its card or row (D69). Not when
    // the post is off screen: then the rows keep still and only fade.
    val belowHero = if (heroShown && heroVisible) Modifier.followHero(id) else Modifier
    val aboveHero = if (heroShown && heroVisible) Modifier.followHero(id, HeroEdge.Top) else Modifier
    // Back from a page scrolled away from its post (D69 round 4, user's choice): only the post moves.
    // A copy of it comes in from the edge of the list it went out of and shrinks into its card or
    // reply row, like a normal back; the rest of the page keeps still and fades.
    val heroIndex = (if (hiddenCount > 0) 1 else 0) + (if (shownAncestors.isNotEmpty()) 1 else 0)
    val leaving = androidx.navigation3.ui.LocalNavAnimatedContentScope.current.transition.targetState ==
        androidx.compose.animation.EnterExitState.PostExit
    val phantom = leaving && !heroShown && heroVisible && focal != null && id in LocalMorph.current.closing
    val phantomAbove = list.firstVisibleItemIndex > heroIndex

    // The shell's floating button replies to the post on top (cover screen); beside the rail, which
    // keeps Post, this page has its own (D90).
    val openPosts = com.grabsterstudios.materialx.ui.compose.LocalCompose.current.openPosts
    if (focal != null) androidx.compose.runtime.SideEffect { if (openPosts[id] !== focal) openPosts[id] = focal }
    androidx.compose.runtime.DisposableEffect(id) { onDispose { openPosts.remove(id) } }
    val ownReply = com.grabsterstudios.materialx.ui.shell.LocalWideShell.current && focal?.canReply == true
    val atTop by remember(heroIndex) { derivedStateOf { list.firstVisibleItemIndex <= heroIndex } }

    Scaffold(
        modifier = Modifier.morphPageFade(id).nestedScroll(scroll.nestedScrollConnection),
        floatingActionButton = {
            if (ownReply) PostOrReplyButton(focal, expanded = atTop, onPost = {}, modifier = Modifier.padding(bottom = LocalBottomInset.current))
        },
        topBar = {
            TopAppBar(
                title = {
                    if ((heroVisible || focal == null) && depth >= 2) Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Reply", style = MaterialTheme.typography.titleLargeEmphasized)
                        Spacer(Modifier.width(Space.m))
                        DepthChip(depth, onDepth)
                    }
                    else if (heroVisible || focal == null) Text("Post", style = MaterialTheme.typography.titleLargeEmphasized)
                    else Column {
                        Text("Thread", style = MaterialTheme.typography.titleLargeEmphasized)
                        Text("${focal.author.name} · @${focal.author.handle}", style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                },
                navigationIcon = { IconButton(onClick = nav::back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                scrollBehavior = scroll,
                contentPadding = Space.bar,
            )
        },
        contentWindowInsets = WindowInsets(0),
    ) { padding ->
        // Rows morphing out of this page (a reply opened from it, and back) stay inside its list area.
        CompositionLocalProvider(LocalListViewport provides viewport) {
        Box(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()).clipToBounds()) {
        if (phantom && focal != null) {
            // Just outside the list, where the post went: hidden until its morph brings it in.
            Box(
                Modifier.align(if (phantomAbove) Alignment.TopStart else Alignment.BottomStart).fillMaxWidth()
                    .layout { m, c ->
                        val p = m.measure(c.copy(minHeight = 0, maxHeight = androidx.compose.ui.unit.Constraints.Infinity))
                        layout(p.width, 0) { p.place(0, if (phantomAbove) -p.height else 0) }
                    },
            ) { HeroPost(focal, connected = false) }
        }
        LazyColumn(
            state = list,
            modifier = Modifier.fillMaxSize().scrollTarget(list)
                .onGloballyPositioned { viewport.value = it.boundsInWindow() },
            // The last reply clears the button.
            contentPadding = PaddingValues(bottom = LocalBottomInset.current + Space.s + if (ownReply) Space.xxl + Space.xl else 0.dp),
        ) {
            when {
                s.initialLoading && focal == null -> item("loading") { PageLoading() }
                focal == null && s.error != null -> item("error") { PageMessage(s.error, action = "Retry") { vm.retry() } }
            }
            if (focal != null) {
                if (hiddenCount > 0) {
                    item("earlier") {
                        FilledTonalButton(
                            onClick = { showEarlier = true },
                            modifier = aboveHero.padding(start = Space.page, top = Space.xs, bottom = Space.xs),
                        ) {
                            Icon(Icons.Filled.UnfoldMore, null)
                            Spacer(Modifier.width(8.dp))
                            Text(if (hiddenCount == 1) "Show 1 earlier post" else "Show $hiddenCount earlier posts")
                        }
                    }
                }
                if (shownAncestors.isNotEmpty()) {
                    item("ancestors") {
                        // Joined to the post below like a feed thread group: small inner corners, 2dp apart.
                        Sheet(
                            aboveHero.padding(top = Space.xs), color = MaterialTheme.colorScheme.surfaceContainerLow,
                            top = true, bottom = !heroVisible, bottomInner = heroVisible,
                        ) {
                            shownAncestors.forEachIndexed { i, p ->
                                // Every ancestor connects down toward the post below it.
                                Collapsible(p, s.collapsed[p.id], inSheet = true) {
                                    ReplyRow(p, lineTop = i > 0, lineBottom = true, onOpen = { top -> openAncestor(p, shownAncestors, top) })
                                }
                            }
                        }
                    }
                }
                if (heroVisible) item("hero") {
                    // Composed but off screen (prefetched): never part of a morph.
                    val morph = LocalMorph.current
                    CompositionLocalProvider(LocalMorph provides if (heroShown) morph else Morph.None) {
                        HeroPost(focal, connected = shownAncestors.isNotEmpty())
                    }
                }
                if (settled) item("replies-header") {
                    Column(belowHero.padding(top = if (heroVisible) Space.m else 0.dp)) {
                        Row(Modifier.padding(horizontal = Space.text, vertical = Space.s), verticalAlignment = Alignment.CenterVertically) {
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
                            contentPadding = PaddingValues(horizontal = Space.text, vertical = Space.xs),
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
                                modifier = Modifier.pageCard(),
                            ) {
                                Row(Modifier.padding(Space.m), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Outlined.Lock, null, Modifier.size(24.dp))
                                    Spacer(Modifier.width(Space.m))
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
                            modifier = belowHero.padding(horizontal = Space.text, vertical = Space.m),
                        )
                    }
                }
                if (settled) itemsIndexed(replies, key = { _, r -> r.first }) { i, (_, posts) ->
                    Sheet(
                        belowHero.padding(top = if (i == 0) Space.xs else 0.dp).animateItem(),
                        top = i == 0, bottom = i == replies.lastIndex && !placeholders,
                    ) {
                        if (i > 0) HorizontalDivider(Modifier.padding(start = ROW_START + AVATAR + Space.s, end = Space.m), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        // Who answers whom: connectors for straight chains, indents + "Replying to" where it branches.
                        val placed = remember(posts, focal.id) { placeReplies(posts, focal) }
                        posts.forEachIndexed { j, p ->
                            Collapsible(p, s.collapsed[p.id], inSheet = true) {
                                ReplyRow(
                                    p, lineTop = placed[j].connectedAbove, lineBottom = placed.getOrNull(j + 1)?.connectedAbove == true, placement = placed[j],
                                    onOpen = { top -> openReply(p, posts, top) },
                                )
                            }
                        }
                    }
                }
                // The author hid some replies: x.com lists them on a page of their own.
                if (settled && focalHidden && !s.appending && !s.initialLoading) item("hidden-replies") {
                    Surface(
                        onClick = { nav.open(com.grabsterstudios.materialx.ui.nav.HiddenRepliesKey(focal.id)) },
                        shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = belowHero.pageCard(),
                    ) {
                        Row(Modifier.padding(Space.m), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.VisibilityOff, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Hidden replies", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = Space.m).weight(1f))
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                if (!settled) Unit
                else if (placeholders) {
                    items(PLACEHOLDER_ROWS, key = { "placeholder-$it" }) { i ->
                        Sheet(
                            belowHero.padding(top = if (i == 0 && replies.isEmpty()) Space.xs else 0.dp).animateItem(),
                            top = i == 0 && replies.isEmpty(), bottom = i == PLACEHOLDER_ROWS - 1,
                        ) { PlaceholderRow(divider = i > 0 || replies.isNotEmpty()) }
                    }
                }
                else if (s.initialLoading) Unit
                else if (s.appending) item("append") { PageLoading(belowHero) }
                else if (s.error != null) item("append-error") {
                    Row(Modifier.fillMaxWidth().padding(horizontal = Space.text, vertical = Space.m), horizontalArrangement = Arrangement.spacedBy(Space.m), verticalAlignment = Alignment.CenterVertically) {
                        Text(if (focalIndex < 0 && s.unreachable) "Replies need a connection." else if (focalIndex < 0) "Replies couldn't load. ${s.error}" else s.error, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        OutlinedButton(onClick = { vm.retry() }) { Text("Retry") }
                    }
                }
            }
            if (seed != null) item("room") { Spacer(Modifier.height(with(density) { room.toDp() })) }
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
    /** Small bottom corners: the sheet joins the post card right below it. */
    bottomInner: Boolean = false,
    content: @Composable () -> Unit,
) {
    val r = 28.dp
    val b = if (bottom) r else if (bottomInner) JOINED_CORNER else 0.dp
    Surface(
        color = color,
        shape = RoundedCornerShape(
            topStart = if (top) r else 0.dp, topEnd = if (top) r else 0.dp,
            bottomStart = b, bottomEnd = b,
        ),
        modifier = modifier.fillMaxWidth().padding(horizontal = Space.page),
    ) { Column { content() } }
}

/**
 * One post inside the sheet: avatar column on the left with optional connector lines above and
 * below it, then name, text and media, and compact actions lined up with the text (D102). Tapping opens it (morphing on compact).
 */
@Composable
private fun ReplyRow(
    post: Post, lineTop: Boolean, lineBottom: Boolean, placement: ReplyPlacement? = null,
    /** Opens the post; gets the row's top on screen (window y). */
    onOpen: (Float) -> Unit,
) {
    @Suppress("NAME_SHADOWING") val post = livePost(post)
    val rowTop = remember { floatArrayOf(0f) }
    val nav = LocalNavigator.current
    val scheme = MaterialTheme.colorScheme
    val line = scheme.outlineVariant
    val depth = placement?.depth ?: 0
    val indent = DEPTH_INDENT * depth
    // One colour per level, so a branch can be followed down the page.
    val rails = listOf(scheme.primary, scheme.tertiary, scheme.secondary)
    Column(
        Modifier.fillMaxWidth()
            .onGloballyPositioned { rowTop[0] = it.boundsInWindow().top }
            // Grows into its page (D69), or, on the path above an opened reply, just moves between the pages.
            .sharedPost(post.id, side = TextSide.Row)
            .sharedRow(post.id)
            .sharedPostContent(post.id)
            .clickable { onOpen(rowTop[0]) }
            .drawBehind {
                val x = (ROW_START + indent + AVATAR / 2).toPx()
                val w = 2.dp.toPx()
                if (lineTop) drawLine(line, Offset(x, 0f), Offset(x, (ROW_TOP - Space.xs).toPx()), w)
                if (lineBottom) drawLine(line, Offset(x, (ROW_TOP + AVATAR + Space.xs).toPx()), Offset(x, size.height), w)
                for (level in 1..depth) {
                    val rx = (ROW_START + DEPTH_INDENT * (level - 1) + 4.dp).toPx()
                    drawLine(
                        rails[(level - 1) % rails.size].copy(alpha = 0.7f), Offset(rx, 4.dp.toPx()), Offset(rx, size.height - 4.dp.toPx()),
                        3.dp.toPx(), StrokeCap.Round,
                    )
                }
            }
            .padding(top = ROW_TOP, bottom = Space.xs),
    ) {
        Row(Modifier.padding(start = ROW_START + indent)) {
        Avatar(post.author, AVATAR, Modifier.sharedPart(post.id, "avatar"))
        Spacer(Modifier.width(Space.s))
        Column(Modifier.weight(1f)) {
            Row(Modifier.padding(end = Space.xs), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).sharedPart(post.id, "name", PartFit.Move)) {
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
                                modifier = Modifier.padding(start = Space.xs),
                            ) { Text("Author", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = Space.s, vertical = Space.xxs)) }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "@${post.author.handle} · ${relativeTime(post.createdAt)}",
                            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
                        )
                        SlopLabel(post, Modifier.padding(start = Space.s))
                    }
                }
                PostMenu(post)
            }
            placement?.replyingTo?.let { handle ->
                Text(
                    "Replying to @$handle", style = MaterialTheme.typography.labelLarge, color = scheme.primary,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = Space.xs, end = Space.m),
                )
            }
            PostBody(post, Modifier.padding(end = Space.m), showReplyingTo = false, collapsible = true, side = TextSide.Row)
            StatsLine(post, Modifier.padding(top = Space.s, end = Space.m))
        }
        }
        // From the text's edge to the media's (D102); a row too narrow for its numbers goes 8dp from the sides.
        ActionRow(
            post, Modifier.padding(start = Space.s + indent, end = Space.s, top = Space.s),
            lead = ROW_START + AVATAR, trail = Space.m - Space.s,
        )
    }
}

/** The post a detail screen is about: big avatar and text, time + stats on one line, large actions. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeroPost(post: Post, connected: Boolean) {
    @Suppress("NAME_SHADOWING") val post = livePost(post)
    val own = LocalAppContainer.current.viewer.collectAsStateWithLifecycle().value?.id == post.author.id
    var sheet by remember { mutableStateOf<EngagementTab?>(null) }
    sheet?.let { EngagementSheet(post, it, own) { sheet = null } }
    // Joined to the thread above (a feed thread group's corners), its line running into the avatar.
    val shape = if (connected) RoundedCornerShape(JOINED_CORNER, JOINED_CORNER, 28.dp, 28.dp) else MaterialTheme.shapes.extraLarge
    val line = MaterialTheme.colorScheme.outlineVariant
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth().padding(start = Space.page, end = Space.page, top = if (connected) Space.xxs else Space.xs)
            .sharedPost(post.id, shape, TextSide.Page)
            .then(
                if (!connected) Modifier else Modifier.drawWithContent {
                    drawContent()
                    // The rail of the rows above (ROW_START + AVATAR / 2 in from the sheet's edge), across
                    // the 2dp gap and down to where the 52dp avatar's circle starts at that x.
                    val x = (ROW_START + AVATAR / 2).toPx()
                    drawLine(line, Offset(x, -2.dp.toPx()), Offset(x, HERO_LINE_END.toPx()), 2.dp.toPx())
                },
            ),
    ) {
        // The card is a high surface itself: the usual resting tone was too close to it.
        CompositionLocalProvider(LocalActionColors provides MaterialTheme.colorScheme.actionColors(rest = MaterialTheme.colorScheme.surfaceBright)) {
        Column(Modifier.sharedPostContent(post.id).padding(top = Space.m, bottom = Space.s)) {
            PostHeader(post, Modifier.padding(start = Space.m, end = Space.xs), avatar = 52.dp)
            PostBody(post, Modifier.padding(horizontal = Space.m), large = true)
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.Medium)) { append(fullTime(post.createdAt)) }
                    if (post.isEdited) append(" · Edited")
                },
                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = Space.m, end = Space.m, top = Space.m),
            )
            // The numbers have 8dp of touch area on each side, so what you see still starts at 16dp.
            StatsLine(post, Modifier.padding(horizontal = Space.s), large = true, own = own, onOpen = { sheet = it })
            ActionRow(post, Modifier.padding(start = Space.s, end = Space.s, top = Space.s), large = true)
        }
        }
    }
}

/** The empty end of a reply's page before its first layout (px; shrinks to what's needed right after). */
private const val ROOM_BEFORE_LAYOUT = 4000
/** How long a reply's page keeps its post where its row was, while the rows above settle. */
private const val ANCHOR_HOLD_MS = 1500L
/** Inner corners where the thread above joins the open post (a feed thread group's INNER). */
private val JOINED_CORNER = 6.dp
/** Where the connector meets the hero's avatar (52dp at 16dp/16dp; its edge at the rail's x). */
private val HERO_LINE_END = 17.dp
/** Rows shown while a thread loads. */
private const val PLACEHOLDER_ROWS = 3
/** A page opened from a list shows them only if the thread takes longer than this. */
private const val PLACEHOLDER_AFTER_MS = 350L

/** A quiet stand-in for a reply while the thread loads: avatar, name and two lines of text, gently pulsing. */
@Composable
private fun PlaceholderRow(divider: Boolean) {
    val pulse = androidx.compose.animation.core.rememberInfiniteTransition(label = "placeholder")
    val alpha by pulse.animateFloat(
        0.55f, 1f,
        androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(900), androidx.compose.animation.core.RepeatMode.Reverse),
        label = "pulse",
    )
    val tone = MaterialTheme.colorScheme.surfaceContainerHighest
    Column(Modifier.graphicsLayer { this.alpha = alpha }) {
        if (divider) HorizontalDivider(Modifier.padding(start = ROW_START + AVATAR + Space.s, end = Space.m), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
        Row(Modifier.fillMaxWidth().padding(start = ROW_START, end = Space.m, top = ROW_TOP, bottom = Space.m)) {
            Box(Modifier.size(AVATAR).background(tone, androidx.compose.foundation.shape.CircleShape))
            Spacer(Modifier.width(Space.s))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                Box(Modifier.fillMaxWidth(0.4f).height(14.dp).background(tone, RoundedCornerShape(50)))
                Box(Modifier.fillMaxWidth().height(12.dp).background(tone, RoundedCornerShape(50)))
                Box(Modifier.fillMaxWidth(0.7f).height(12.dp).background(tone, RoundedCornerShape(50)))
            }
        }
    }
}

/**
 * How deep into a thread this page is (D69), in the top bar: tapping it goes back to the first
 * post you opened, one step, with the morph.
 */
@Composable
private fun DepthChip(depth: Int, onClick: () -> Unit) {
    androidx.compose.material3.FilledTonalButton(
        onClick = onClick,
        shapes = androidx.compose.material3.ButtonDefaults.shapes(),
        contentPadding = PaddingValues(horizontal = Space.m),
        modifier = Modifier.heightIn(min = 48.dp).padding(vertical = 4.dp).animateContentSize()
            .semantics { contentDescription = "$depth deep. Back to the first post" },
    ) {
        Icon(Icons.Filled.VerticalAlignTop, null, Modifier.size(18.dp))
        Spacer(Modifier.width(Space.xs))
        Text("$depth deep", style = MaterialTheme.typography.labelLarge)
    }
}
