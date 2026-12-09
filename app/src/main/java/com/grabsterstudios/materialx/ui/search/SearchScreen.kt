package com.grabsterstudios.materialx.ui.search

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
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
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
import androidx.compose.ui.text.font.FontWeight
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

private val TABS = listOf(SearchTab.Top, SearchTab.Latest, SearchTab.People, SearchTab.Media)

/** Search: a pill field on top and Top / Latest / People / Media results. Explore and trends come in Phase 5. */
@Composable
fun SearchScreen(initialQuery: String?, isRoot: Boolean) {
    val nav = LocalNavigator.current
    val focus = LocalFocusManager.current
    var text by rememberSaveable { mutableStateOf(initialQuery.orEmpty()) }
    var query by rememberSaveable { mutableStateOf(initialQuery.orEmpty()) }
    val pager = androidx.compose.foundation.pager.rememberPagerState { TABS.size }
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        TextField(
            value = text,
            onValueChange = { text = it },
            placeholder = { Text("Search") },
            leadingIcon = {
                if (isRoot) Icon(Icons.Filled.Search, null)
                else IconButton(onClick = nav::back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            },
            trailingIcon = {
                if (text.isNotEmpty()) IconButton(onClick = { text = "" }) { Icon(Icons.Filled.Close, "Clear") }
            },
            singleLine = true,
            shape = CircleShape,
            colors = TextFieldDefaults.colors(focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { query = text.trim(); focus.clearFocus() }),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        )
        if (query.isBlank()) {
            Box(Modifier.fillMaxSize().padding(32.dp), Alignment.Center) {
                Text(
                    "Search for people, posts and topics.\nExplore and trends arrive in Phase 5.",
                    textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            return@Column
        }
        // Swipe between Top / Latest / People / Media, or tap a tab; each keeps its own results.
        com.grabsterstudios.materialx.designsystem.ContentTabs(
            TABS, TABS[pager.targetPage], { t -> scope.launch { pager.animateScrollToPage(TABS.indexOf(t)) } }, { it.name },
            scrollable = true, pager = pager,
        )
        val repo = LocalAppContainer.current.repo
        val q = query
        androidx.compose.foundation.pager.HorizontalPager(pager, Modifier.fillMaxSize(), key = { TABS[it].name }) { page ->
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
