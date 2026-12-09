package com.grabsterstudios.materialx.ui.communities

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.designsystem.ConnectedChoiceGroup
import com.grabsterstudios.materialx.model.Community
import com.grabsterstudios.materialx.model.TimelineItem
import com.grabsterstudios.materialx.network.XRepository.CommunityTab
import com.grabsterstudios.materialx.ui.nav.LocalBottomInset
import com.grabsterstudios.materialx.ui.nav.LocalNavigator
import com.grabsterstudios.materialx.ui.nav.WebKey
import com.grabsterstudios.materialx.ui.profile.FloatingBack
import com.grabsterstudios.materialx.ui.profile.StatusBarScrim
import com.grabsterstudios.materialx.ui.timeline.TimelineList
import com.grabsterstudios.materialx.ui.timeline.rememberTimeline
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.fillMaxSize
import java.text.DateFormat
import java.util.Date

private enum class CommunitiesTab(val label: String) { Home("Home"), Explore("Explore") }

/**
 * Communities hub. Home: a strip of the viewer's communities above the merged feed of their posts.
 * Explore: communities X suggests. Each opens a native [CommunityScreen].
 */
@Composable
fun CommunitiesScreen(isRoot: Boolean) {
    val nav = LocalNavigator.current
    val container = LocalAppContainer.current
    val repo = container.repo
    val me by container.viewer.collectAsState()
    val tabs = CommunitiesTab.entries
    val pager = androidx.compose.foundation.pager.rememberPagerState { tabs.size }
    val scope = rememberCoroutineScope()
    val home = rememberTimeline("communities-home", root = isRoot) { c -> repo.communitiesHome(c) }
    val explore = rememberTimeline("communities-explore", root = isRoot) { c -> repo.communitiesExplore(c) }
    val mine by produceState<List<Community>?>(null, me?.id) {
        val id = me?.id ?: return@produceState
        value = runCatching { repo.communityMemberships(id).items.filterIsInstance<TimelineItem.CommunityItem>().map { it.community } }
            .getOrDefault(emptyList())
    }
    val homeList = rememberLazyListState()
    val exploreList = rememberLazyListState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Communities", style = MaterialTheme.typography.titleLargeEmphasized) },
                navigationIcon = { if (!isRoot) IconButton(onClick = nav::back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
        contentWindowInsets = WindowInsets(0),
    ) { padding ->
        Column(Modifier.padding(top = padding.calculateTopPadding())) {
            com.grabsterstudios.materialx.designsystem.ContentTabs(
                tabs, tabs[pager.targetPage], { t -> scope.launch { pager.animateScrollToPage(t.ordinal) } }, { it.label },
                pager = pager,
            )
            androidx.compose.foundation.pager.HorizontalPager(pager, Modifier.fillMaxSize()) { page ->
            when (tabs[page]) {
                CommunitiesTab.Home -> TimelineList(
                    home, homeList,
                    contentPadding = PaddingValues(bottom = LocalBottomInset.current),
                    emptyText = "Join communities to see their posts here. Find some in Explore.",
                    header = {
                        val list = mine
                        if (!list.isNullOrEmpty()) item("mine") {
                            Column {
                                Text(
                                    "Your communities", style = MaterialTheme.typography.titleMediumEmphasized,
                                    modifier = Modifier.padding(start = 20.dp, top = 8.dp, bottom = 8.dp),
                                )
                                LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(list, key = { it.id }) { CommunityTile(it) }
                                }
                                Text(
                                    "Latest posts", style = MaterialTheme.typography.titleMediumEmphasized,
                                    modifier = Modifier.padding(start = 20.dp, top = 20.dp, bottom = 4.dp),
                                )
                            }
                        }
                    },
                )
                CommunitiesTab.Explore -> TimelineList(
                    explore, exploreList,
                    contentPadding = PaddingValues(bottom = LocalBottomInset.current),
                    emptyText = "No suggestions right now.",
                )
            }
            }
        }
    }
}

/**
 * One community: banner, name, members, join toggle, about & rules sheet, then its posts in
 * Top / Latest / Media. Restricted communities (join by request) hand off to X's page.
 */
@Composable
fun CommunityScreen(id: String) {
    val nav = LocalNavigator.current
    val repo = LocalAppContainer.current.repo
    val result by produceState<Result<Community?>?>(null, id) { value = runCatching { repo.community(id) } }
    var tab by rememberSaveable { mutableStateOf(CommunityTab.Top) }
    val top = rememberTimeline("community-$id-top") { c -> repo.communityPosts(id, CommunityTab.Top, c) }
    val latest = rememberTimeline("community-$id-latest") { c -> repo.communityPosts(id, CommunityTab.Latest, c) }
    val media = rememberTimeline("community-$id-media") { c -> repo.communityPosts(id, CommunityTab.Media, c) }
    val listState = rememberLazyListState()
    var about by remember { mutableStateOf(false) }

    Box {
        TimelineList(
            when (tab) { CommunityTab.Top -> top; CommunityTab.Latest -> latest; CommunityTab.Media -> media },
            listState,
            contentPadding = PaddingValues(bottom = LocalBottomInset.current),
            emptyText = "No posts here yet.",
            header = {
                item("header") {
                    Box {
                    when (val r = result) {
                        null -> Box(Modifier.fillMaxWidth().statusBarsPadding().padding(48.dp), Alignment.Center) { LoadingIndicator() }
                        else -> r.getOrNull()?.let { c -> CommunityHeader(c, onAbout = { about = true }) }
                            ?: Column(Modifier.fillMaxWidth().statusBarsPadding().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    r.exceptionOrNull()?.message ?: "This community isn't available.",
                                    textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                OutlinedButton(
                                    onClick = { nav.open(WebKey("https://x.com/i/communities/$id", "Community")) },
                                    modifier = Modifier.padding(top = 12.dp),
                                ) { Text("Open on X") }
                            }
                    }
                    FloatingBack(nav::back)
                    }
                }
                item("tabs") {
                    com.grabsterstudios.materialx.designsystem.ContentTabs(CommunityTab.entries, tab, { tab = it }, { it.name })
                }
            },
        )
        StatusBarScrim()
    }

    val c = result?.getOrNull()
    if (about && c != null) {
        ModalBottomSheet(onDismissRequest = { about = false }) { AboutSheet(c) }
    }
}

@Composable
private fun CommunityHeader(initial: Community, onAbout: () -> Unit) {
    val nav = LocalNavigator.current
    val repo = LocalAppContainer.current.repo
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var member by remember(initial.id) { mutableStateOf(initial.isMember) }
    var busy by remember { mutableStateOf(false) }
    val count = initial.memberCount + (if (member && !initial.isMember) 1 else if (!member && initial.isMember) -1 else 0)
    val c = initial.copy(memberCount = count)

    Column(Modifier.fillMaxWidth()) {
        CommunityBanner(
            c, Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp).aspectRatio(2.6f),
            RoundedCornerShape(32.dp),
        )
        Column(Modifier.padding(horizontal = 20.dp).padding(top = 8.dp)) {
            Text(c.name, style = MaterialTheme.typography.headlineMediumEmphasized)
            Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Facepile(c.facepile, 28.dp, Modifier.padding(end = 8.dp))
                Text(memberLine(c), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (!c.isOpen) Icon(Icons.Outlined.Lock, "Joining needs approval", Modifier.padding(start = 6.dp).size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            c.description?.let {
                Text(it, style = MaterialTheme.typography.bodyLarge, maxLines = 3, modifier = Modifier.padding(top = 10.dp))
            }
            Row(Modifier.padding(top = 14.dp, bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                when {
                    // Mods and admins manage membership on X; restricted communities need a request.
                    c.isModerator -> Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = CircleShape) {
                        Text(if (c.role == "Admin") "Admin" else "Moderator", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp))
                    }
                    !c.isOpen && !member -> FilledTonalButton(
                        onClick = { nav.open(WebKey("https://x.com/i/communities/${c.id}", c.name)) },
                        shapes = ButtonDefaults.shapes(), modifier = Modifier.heightIn(min = 48.dp),
                    ) { Icon(Icons.Outlined.OpenInNew, null, Modifier.size(18.dp)); Spacer(Modifier.size(8.dp)); Text("Ask to join") }
                    else -> ToggleButton(
                        checked = member,
                        onCheckedChange = { join ->
                            if (busy) return@ToggleButton
                            busy = true
                            member = join
                            haptics.performHapticFeedback(if (join) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
                            scope.launch {
                                runCatching { repo.setCommunityMember(c.id, join) }.onFailure {
                                    member = !join
                                    Toast.makeText(context, it.message ?: "Couldn't ${if (join) "join" else "leave"}", Toast.LENGTH_SHORT).show()
                                }
                                busy = false
                            }
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Icon(if (member) Icons.Filled.Check else Icons.Outlined.Add, null, Modifier.size(18.dp))
                        Spacer(Modifier.size(8.dp))
                        Text(if (member) "Joined" else "Join")
                    }
                }
                TextButton(onClick = onAbout, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Outlined.Info, null, Modifier.size(18.dp)); Spacer(Modifier.size(8.dp)); Text("About & rules")
                }
            }
        }
    }
}

@Composable
private fun AboutSheet(c: Community) {
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 24.dp).padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(c.name, style = MaterialTheme.typography.headlineSmallEmphasized)
        c.description?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill(memberLine(c))
            Pill(if (c.isOpen) "Anyone can join" else "Joining needs approval")
            c.createdAtMs?.let { Pill("Created " + DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(it))) }
        }
        if (c.rules.isNotEmpty()) {
            Text("Rules", style = MaterialTheme.typography.titleMediumEmphasized, modifier = Modifier.padding(top = 8.dp))
            c.rules.forEachIndexed { i, rule ->
                Row(verticalAlignment = Alignment.Top) {
                    Box(
                        Modifier.size(36.dp).clip(MaterialShapes.Cookie6Sided.toShape()).background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) { Text("${i + 1}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer) }
                    Column(Modifier.padding(start = 14.dp).weight(1f)) {
                        Text(rule.name, style = MaterialTheme.typography.titleSmall)
                        rule.description?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Pill(text: String) {
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = CircleShape) {
        Text(text, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
    }
}
