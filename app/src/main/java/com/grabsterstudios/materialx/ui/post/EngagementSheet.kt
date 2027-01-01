package com.grabsterstudios.materialx.ui.post

import com.grabsterstudios.materialx.designsystem.Space
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.grabsterstudios.materialx.designsystem.scrimColor
import com.grabsterstudios.materialx.adblock.FilterScope
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.designsystem.ContentTabs
import com.grabsterstudios.materialx.model.Post
import com.grabsterstudios.materialx.network.Engagement
import com.grabsterstudios.materialx.network.engagement
import com.grabsterstudios.materialx.network.hiddenReplies
import com.grabsterstudios.materialx.network.quotes
import com.grabsterstudios.materialx.ui.nav.LocalBottomInset
import com.grabsterstudios.materialx.ui.nav.LocalNavigator
import com.grabsterstudios.materialx.ui.timeline.TimelineList
import com.grabsterstudios.materialx.ui.timeline.rememberTimeline
import kotlinx.coroutines.launch

/** The tabs of the engagement sheet. Likes: X shows who liked a post only to its author. */
enum class EngagementTab(val label: String) { Quotes("Quotes"), Reposts("Reposts"), Likes("Likes") }

/**
 * Who quoted and reposted a post (and, on your own, who liked it), opened from the open post's
 * stats line. Swipe or tap between them; quotes are posts, the rest are people.
 */
@Composable
fun EngagementSheet(post: Post, initial: EngagementTab, own: Boolean, onDismiss: () -> Unit) {
    val repo = LocalAppContainer.current.repo
    val tabs = if (own) EngagementTab.entries else listOf(EngagementTab.Quotes, EngagementTab.Reposts)
    val pager = rememberPagerState(initialPage = tabs.indexOf(initial).coerceAtLeast(0)) { tabs.size }
    val scope = rememberCoroutineScope()
    ModalBottomSheet(scrimColor = scrimColor(), onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        // A sheet is its own window: nothing in it can take part in the page's shared transitions.
        androidx.compose.runtime.CompositionLocalProvider(com.grabsterstudios.materialx.ui.nav.LocalMorph provides com.grabsterstudios.materialx.ui.nav.Morph.None) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(0.9f)) {
            // The tab row takes the sheet's own colour, so it doesn't stand out as a band.
            ContentTabs(
                tabs, tabs[pager.targetPage], { t -> scope.launch { pager.animateScrollToPage(tabs.indexOf(t)) } }, { it.label },
                pager = pager, containerColor = androidx.compose.material3.BottomSheetDefaults.ContainerColor,
            )
            HorizontalPager(pager, Modifier.fillMaxSize(), key = { tabs[it].name }) { page ->
                val tab = tabs[page]
                val vm = rememberTimeline("engagement-${post.id}-${tab.name}", scope = FilterScope.AdsOnly) { c ->
                    when (tab) {
                        EngagementTab.Quotes -> repo.quotes(post.id, c)
                        EngagementTab.Reposts -> repo.engagement(Engagement.Reposts, post.id, c)
                        EngagementTab.Likes -> repo.engagement(Engagement.Likes, post.id, c)
                    }
                }
                TimelineList(
                    vm, rememberLazyListState(),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    emptyText = when (tab) {
                        EngagementTab.Quotes -> "No quotes yet."
                        EngagementTab.Reposts -> "No reposts yet."
                        EngagementTab.Likes -> "No likes yet."
                    },
                )
            }
        }
        }
    }
}

/** Replies the author hid, as x.com's "Hidden replies" page lists them. */
@Composable
fun HiddenRepliesScreen(postId: String) {
    val nav = LocalNavigator.current
    val repo = LocalAppContainer.current.repo
    val vm = rememberTimeline("hidden-replies-$postId", scope = FilterScope.AdsOnly) { c -> repo.hiddenReplies(postId, c) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Hidden replies", style = MaterialTheme.typography.titleLargeEmphasized) },
                navigationIcon = { IconButton(onClick = nav::back, shapes = IconButtonDefaults.shapes()) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                contentPadding = Space.bar,
            )
        },
        contentWindowInsets = WindowInsets(0),
    ) { padding ->
        TimelineList(
            vm, rememberLazyListState(),
            modifier = Modifier.padding(top = padding.calculateTopPadding()),
            contentPadding = PaddingValues(bottom = LocalBottomInset.current),
            emptyText = "No hidden replies.",
        )
    }
}
