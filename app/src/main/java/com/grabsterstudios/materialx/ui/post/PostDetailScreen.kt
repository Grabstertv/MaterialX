package com.grabsterstudios.materialx.ui.post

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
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
import androidx.compose.runtime.collectAsState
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
import com.grabsterstudios.materialx.ui.timeline.rememberTimeline
import kotlinx.coroutines.flow.distinctUntilChanged

private val AVATAR = 40.dp
private val ROW_START = 16.dp
private val ROW_TOP = 12.dp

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
    val state by vm.state.collectAsState()
    val deleted by container.deletedPosts.collectAsState()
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
    val list = rememberLazyListState()
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()

    LaunchedEffect(list, vm) {
        snapshotFlow {
            val info = list.layoutInfo
            (info.visibleItemsInfo.lastOrNull()?.index ?: 0) >= info.totalItemsCount - 6
        }.distinctUntilChanged().collect { if (it) vm.loadMore() }
    }

    val items = s.items
    val focalIndex = items.indexOfFirst { it is TimelineItem.PostItem && it.post.id == id }
    // The post itself shows at once from the cache while the thread (TweetDetail) loads or retries.
    val cached = remember(id) { PostCache[id] }
    val focal = (items.getOrNull(focalIndex) as? TimelineItem.PostItem)?.post ?: cached
    val ancestors = if (focalIndex > 0) items.take(focalIndex).filterIsInstance<TimelineItem.PostItem>().map { it.post } else emptyList()
    // Replies: single posts and reply chains, each one group on the sheet.
    val replies: List<Pair<String, List<Post>>> = if (focalIndex < 0) emptyList() else items.drop(focalIndex + 1).mapNotNull {
        when (it) {
            is TimelineItem.PostItem -> it.key to listOf(it.post)
            is TimelineItem.Thread -> it.key to it.posts
            else -> null
        }
    }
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
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0),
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
                        Text(s.error!!, style = MaterialTheme.typography.bodyLarge)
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
                item("replies-header") {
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
                    }
                }
                if (replies.isEmpty() && !s.appending && !s.initialLoading && s.error == null) {
                    item("no-replies") {
                        Text(
                            "No replies yet.", color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                        )
                    }
                }
                itemsIndexed(replies, key = { _, r -> r.first }) { i, (_, posts) ->
                    Sheet(
                        Modifier.padding(top = if (i == 0) 8.dp else 0.dp).animateItem(),
                        top = i == 0, bottom = i == replies.lastIndex,
                    ) {
                        if (i > 0) HorizontalDivider(Modifier.padding(start = ROW_START + AVATAR + 12.dp, end = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        posts.forEachIndexed { j, p -> ReplyRow(p, lineTop = j > 0, lineBottom = j < posts.lastIndex) }
                    }
                }
                if (s.appending || s.initialLoading) item("append") { Box(Modifier.fillMaxWidth().padding(24.dp), Alignment.Center) { LoadingIndicator() } }
                else if (s.error != null) item("append-error") {
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(if (focalIndex < 0) "Replies couldn't load. undefined" else s.error!!, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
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
    color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.surfaceContainer,
    top: Boolean, bottom: Boolean,
    content: @Composable () -> Unit,
) {
    val r = 28.dp
    Surface(
        color = color,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(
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
private fun ReplyRow(post: Post, lineTop: Boolean, lineBottom: Boolean) {
    val nav = LocalNavigator.current
    val line = MaterialTheme.colorScheme.outlineVariant
    Row(
        Modifier.fillMaxWidth()
            .sharedPost(post.id)
            .clickable { nav.open(PostKey(post.id)) }
            .drawBehind {
                val x = (ROW_START + AVATAR / 2).toPx()
                val w = 2.dp.toPx()
                if (lineTop) drawLine(line, Offset(x, 0f), Offset(x, (ROW_TOP - 4.dp).toPx()), w)
                if (lineBottom) drawLine(line, Offset(x, (ROW_TOP + AVATAR + 4.dp).toPx()), Offset(x, size.height), w)
            }
            .padding(start = ROW_START, end = 4.dp, top = ROW_TOP, bottom = 8.dp),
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
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = if (connected) 2.dp else 4.dp).sharedPost(post.id),
    ) {
        Column(Modifier.padding(vertical = 18.dp)) {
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
