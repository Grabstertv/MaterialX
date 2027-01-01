package com.grabsterstudios.materialx.ui.profile

import com.grabsterstudios.materialx.designsystem.Space
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.grabsterstudios.materialx.adblock.FilterScope
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.network.XRepository.FollowKind
import com.grabsterstudios.materialx.ui.nav.LocalBottomInset
import com.grabsterstudios.materialx.ui.nav.LocalNavigator
import com.grabsterstudios.materialx.ui.timeline.TimelineList
import com.grabsterstudios.materialx.ui.timeline.rememberTimeline
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalUriHandler
import com.grabsterstudios.materialx.designsystem.ContentTabs
import com.grabsterstudios.materialx.model.TimelineItem
import com.grabsterstudios.materialx.ui.slop.REGISTRY_URL

private val FollowKind.label get() = when (this) {
    FollowKind.Following -> "Following"
    FollowKind.Followers -> "Followers"
    FollowKind.Verified -> "Verified"
    FollowKind.Known -> "You know"
}

/** Who [handle] follows and who follows them, switched with a connected button group. */
@Composable
fun FollowListScreen(userId: String, handle: String, initial: FollowKind) {
    val nav = LocalNavigator.current
    val zeroSlopOn = LocalAppContainer.current.zeroSlopSettings.collectAsStateWithLifecycle().value.enabled
    val repo = LocalAppContainer.current.repo
    // Who you know among them, on other people's profiles.
    val own = LocalAppContainer.current.viewer.collectAsStateWithLifecycle().value?.id == userId
    val kinds = listOfNotNull(FollowKind.Following, FollowKind.Followers, FollowKind.Known.takeIf { !own }, FollowKind.Verified)
    val pager = rememberPagerState(initialPage = kinds.indexOf(initial).coerceAtLeast(0)) { kinds.size }
    val scope = rememberCoroutineScope()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("@$handle", style = MaterialTheme.typography.titleLargeEmphasized) },
                navigationIcon = {
                    IconButton(onClick = nav::back, shapes = IconButtonDefaults.shapes()) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                },
                contentPadding = Space.bar,
            )
        },
        contentWindowInsets = WindowInsets(0),
    ) { padding ->
        Column(Modifier.padding(top = padding.calculateTopPadding()).fillMaxSize()) {
            ContentTabs(
                kinds, kinds[pager.targetPage], { k -> scope.launch { pager.animateScrollToPage(kinds.indexOf(k)) } }, { it.label },
                pager = pager,
            )
            // Swipe between the lists, or tap a tab.
            HorizontalPager(pager, Modifier.fillMaxSize(), key = { kinds[it].name }) { page ->
                val k = kinds[page]
                // Each list keeps its own pages and scroll position.
                val vm = rememberTimeline("follow:$userId:${k.name}", scope = FilterScope.AdsOnly) { cursor -> repo.followList(k, userId, cursor) }
                TimelineList(
                    vm, rememberLazyListState(),
                    contentPadding = PaddingValues(bottom = LocalBottomInset.current),
                    emptyText = when (k) {
                        FollowKind.Following -> "@$handle isn't following anyone yet."
                        FollowKind.Followers -> "@$handle doesn't have any followers yet."
                        FollowKind.Verified -> "No verified followers yet."
                        FollowKind.Known -> "Nobody you follow follows @$handle."
                    },
                    header = {
                        // Zero Slop: check this whole list against the registry, on its site.
                        if (zeroSlopOn) item("zeroslop-audit") {
                            val st by vm.state.collectAsStateWithLifecycle()
                            val handles = st.items.filterIsInstance<TimelineItem.UserItem>().map { it.user.handle }
                            val uri = LocalUriHandler.current
                            OutlinedButton(
                                onClick = { uri.openUri(REGISTRY_URL + "?audit=" + handles.take(200).joinToString(",")) },
                                enabled = handles.isNotEmpty(),
                                modifier = Modifier.fillMaxWidth().padding(horizontal = Space.page, vertical = Space.s).heightIn(min = 48.dp),
                            ) { Text("Audit this list in Zero Slop") }
                        }
                    },
                )
            }
        }
    }
}
