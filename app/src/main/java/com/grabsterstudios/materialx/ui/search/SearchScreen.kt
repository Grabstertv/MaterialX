package com.grabsterstudios.materialx.ui.search

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.network.XRepository.SearchTab
import com.grabsterstudios.materialx.ui.nav.LocalBottomInset
import com.grabsterstudios.materialx.ui.nav.LocalNavigator
import com.grabsterstudios.materialx.ui.timeline.TimelineList
import com.grabsterstudios.materialx.ui.timeline.rememberTimeline
import kotlinx.coroutines.launch
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Button
import androidx.compose.material3.LoadingIndicator
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.grabsterstudios.materialx.designsystem.ContentTabs
import com.grabsterstudios.materialx.network.XRepository
import com.grabsterstudios.materialx.ui.nav.PostKey
import kotlinx.coroutines.CancellationException

private val TABS = listOf(SearchTab.Top, SearchTab.Latest, SearchTab.People, SearchTab.Media, SearchTab.Lists)

/** A post link: https://x.com/<handle>/status/<id> (also twitter.com and the embed hosts). */
private val POST_LINK = Regex("""^\s*(?:https?://)?(?:www\.|mobile\.)?[a-z0-9.-]+\.com/[A-Za-z0-9_]+/status(?:es)?/(\d+)""", RegexOption.IGNORE_CASE)

/**
 * Search: a pill field on top; Explore (trends, news) until something is searched, then Top /
 * Latest / People / Media / Lists results. While the field is in use: recent searches and
 * suggestions. [edit] starts there, with [initialQuery] typed in (searching within a profile).
 */
@Composable
fun SearchScreen(initialQuery: String?, isRoot: Boolean, edit: Boolean = false) {
    val nav = LocalNavigator.current
    val focus = LocalFocusManager.current
    val recent = LocalAppContainer.current.recentSearches
    var field by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(initialQuery.orEmpty().let { TextFieldValue(it, TextRange(it.length)) }) }
    val text = field.text
    var query by rememberSaveable { mutableStateOf(if (edit) "" else initialQuery.orEmpty()) }
    var focused by remember { mutableStateOf(false) }
    var advanced by remember { mutableStateOf(false) }
    val requester = remember { FocusRequester() }
    var started by rememberSaveable { mutableStateOf(!edit) }
    LaunchedEffect(Unit) { if (!started) { started = true; requester.requestFocus() } }
    fun setText(t: String) { field = TextFieldValue(t, TextRange(t.length)) }
    fun search(q: String) {
        focus.clearFocus()
        // A pasted post link (x.com, twitter.com or an embed host) opens that post.
        val postId = POST_LINK.find(q)?.groupValues?.get(1)
        if (postId != null) { nav.open(PostKey(postId)); return }
        setText(q.trim())
        query = q.trim()
        recent.add(q)
    }
    val pager = rememberPagerState { TABS.size }
    val scope = rememberCoroutineScope()

    if (advanced) AdvancedSearchSheet(text, onDismiss = { advanced = false }) { q -> advanced = false; search(q) }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        TextField(
            value = field,
            onValueChange = { field = it },
            placeholder = { Text("Search") },
            leadingIcon = {
                if (isRoot) Icon(Icons.Filled.Search, null)
                else IconButton(onClick = nav::back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            },
            trailingIcon = {
                // Clearing the field goes back to Explore.
                Row {
                    if (text.isNotEmpty()) IconButton(onClick = { setText(""); if (isRoot) query = "" }) { Icon(Icons.Filled.Close, "Clear") }
                    IconButton(onClick = { advanced = true }) { Icon(Icons.Outlined.Tune, "Advanced search") }
                }
            },
            singleLine = true,
            shape = CircleShape,
            colors = TextFieldDefaults.colors(focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { search(text) }),
            modifier = Modifier.focusRequester(requester).onFocusChanged { focused = it.isFocused }.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        )
        // Focused with nothing typed and nothing searched before: Explore stays.
        val recents by recent.list.collectAsStateWithLifecycle()
        val panel = focused && (if (text.isBlank()) recents.isNotEmpty() else text.trim() != query)
        BackHandler(enabled = panel) { focus.clearFocus(); if (query.isNotBlank()) setText(query) }
        if (panel) {
            SearchPanel(text, ::search)
            return@Column
        }
        if (query.isBlank()) {
            Explore()
            return@Column
        }
        // Swipe between Top / Latest / People / Media, or tap a tab; each keeps its own results.
        ContentTabs(
            TABS, TABS[pager.targetPage], { t -> scope.launch { pager.animateScrollToPage(TABS.indexOf(t)) } }, { it.name },
            scrollable = true, pager = pager,
        )
        val repo = LocalAppContainer.current.repo
        val q = query
        HorizontalPager(pager, Modifier.fillMaxSize(), key = { TABS[it].name }) { page ->
            val t = TABS[page]
            val vm = rememberTimeline("search-$q-${t.name}") { cursor -> repo.search(q, t, cursor) }
            TimelineList(
                vm, rememberLazyListState(),
                contentPadding = PaddingValues(bottom = LocalBottomInset.current),
                emptyText = "No results for \"$q\"",
            )
        }
    }
}

/** Explore's tabs, loaded once per process (they rarely change). */
private object ExploreTabsCache { var tabs: List<XRepository.ExploreTab>? = null }

/**
 * Explore, before anything is searched: X's own tabs (For you, Trending, News, Sports,
 * Entertainment) as swipeable pages of trends, stories and posts. A trend opens its search.
 */
@Composable
private fun Explore() {
    val repo = LocalAppContainer.current.repo
    var tabs by remember { mutableStateOf(ExploreTabsCache.tabs) }
    var failed by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    androidx.compose.runtime.LaunchedEffect(attempt) {
        if (tabs != null) return@LaunchedEffect
        failed = false
        runCatching { repo.exploreTabs() }
            .onSuccess { t -> if (t.isEmpty()) failed = true else { ExploreTabsCache.tabs = t; tabs = t } }
            .onFailure { if (it is CancellationException) throw it; failed = true }
    }
    val list = tabs
    if (list == null) {
        Box(Modifier.fillMaxSize().padding(32.dp), Alignment.Center) {
            if (!failed) LoadingIndicator()
            else Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Explore couldn't load.", textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(onClick = { attempt++ }, modifier = Modifier.padding(top = 12.dp)) { Text("Try again") }
            }
        }
        return
    }
    val pager = rememberPagerState { list.size }
    val scope = rememberCoroutineScope()
    ContentTabs(
        list, list[pager.targetPage.coerceIn(0, list.lastIndex)], { t -> scope.launch { pager.animateScrollToPage(list.indexOf(t)) } }, { it.label },
        scrollable = true, pager = pager,
    )
    HorizontalPager(pager, Modifier.fillMaxSize(), key = { list[it].id }) { page ->
        val t = list[page]
        val vm = rememberTimeline("explore-${t.id}", root = true) { cursor -> repo.exploreTimeline(t.id, cursor) }
        TimelineList(
            vm, rememberLazyListState(),
            contentPadding = PaddingValues(bottom = LocalBottomInset.current),
            emptyText = "Nothing trending here right now.",
        )
    }
}
