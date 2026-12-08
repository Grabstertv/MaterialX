package com.grabsterstudios.materialx.ui.profile

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.designsystem.ConnectedChoiceGroup
import com.grabsterstudios.materialx.network.XRepository.FollowKind
import com.grabsterstudios.materialx.ui.nav.LocalBottomInset
import com.grabsterstudios.materialx.ui.nav.LocalNavigator
import com.grabsterstudios.materialx.ui.timeline.TimelineList
import com.grabsterstudios.materialx.ui.timeline.rememberTimeline

private val FollowKind.label get() = when (this) {
    FollowKind.Following -> "Following"
    FollowKind.Followers -> "Followers"
    FollowKind.Verified -> "Verified"
}

/** Who [handle] follows and who follows them, switched with a connected button group. */
@Composable
fun FollowListScreen(userId: String, handle: String, initial: FollowKind) {
    val nav = LocalNavigator.current
    val repo = LocalAppContainer.current.repo
    var kind by rememberSaveable { mutableStateOf(initial) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("@$handle", style = MaterialTheme.typography.titleLargeEmphasized) },
                navigationIcon = {
                    IconButton(onClick = nav::back, shapes = IconButtonDefaults.shapes()) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                },
            )
        },
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0),
    ) { padding ->
        Column(Modifier.padding(top = padding.calculateTopPadding()).fillMaxSize()) {
            ConnectedChoiceGroup(
                listOf(FollowKind.Following, FollowKind.Followers, FollowKind.Verified), kind, { kind = it }, { it.label },
                Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            val motion = MaterialTheme.motionScheme
            AnimatedContent(
                kind,
                transitionSpec = { fadeIn(motion.defaultEffectsSpec()) togetherWith fadeOut(motion.fastEffectsSpec()) },
                label = "followKind",
            ) { k ->
                // Each list keeps its own pages and scroll position.
                val vm = rememberTimeline("follow:$userId:${k.name}") { cursor -> repo.followList(k, userId, cursor) }
                TimelineList(
                    vm, rememberLazyListState(),
                    contentPadding = PaddingValues(bottom = LocalBottomInset.current),
                    emptyText = when (k) {
                        FollowKind.Following -> "@$handle isn't following anyone yet."
                        FollowKind.Followers -> "@$handle doesn't have any followers yet."
                        FollowKind.Verified -> "No verified followers yet."
                    },
                )
            }
        }
    }
}
