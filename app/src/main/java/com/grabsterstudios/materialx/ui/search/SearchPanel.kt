package com.grabsterstudios.materialx.ui.search

import com.grabsterstudios.materialx.designsystem.Space
import androidx.compose.foundation.lazy.rememberLazyListState
import com.grabsterstudios.materialx.ui.common.scrollTarget
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.network.Typeahead
import com.grabsterstudios.materialx.ui.nav.LocalBottomInset
import com.grabsterstudios.materialx.ui.timeline.UserRow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/** Under the search field while it's in use: recent searches, then suggestions as you type. */
@Composable
internal fun SearchPanel(text: String, onPick: (String) -> Unit) {
    val container = LocalAppContainer.current
    val recent by container.recentSearches.list.collectAsStateWithLifecycle()
    val typed = text.trim()
    // An operator (from:, lang:) isn't something X suggests for.
    val asks = typed.isNotEmpty() && ':' !in typed
    var found by remember { mutableStateOf<Typeahead?>(null) }
    LaunchedEffect(typed) {
        if (!asks) { found = null; return@LaunchedEffect }
        delay(200)
        // Suggestions are a help, not the point: without them the search still works.
        runCatching { container.repo.searchSuggestions(typed) }
            .onSuccess { found = it }
            .onFailure { if (it is CancellationException) throw it; found = null }
    }
    val past = if (typed.isEmpty()) recent else recent.filter { it.contains(typed, ignoreCase = true) && !it.equals(typed, ignoreCase = true) }.take(3)
    val list = rememberLazyListState()
    LazyColumn(Modifier.fillMaxSize().scrollTarget(list), list, contentPadding = PaddingValues(bottom = LocalBottomInset.current)) {
        if (typed.isEmpty() && recent.isNotEmpty()) item("recent") {
            Row(Modifier.fillMaxWidth().padding(start = Space.text, end = Space.flush), verticalAlignment = Alignment.CenterVertically) {
                Text("Recent", style = MaterialTheme.typography.titleSmallEmphasized, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f).semantics { heading() })
                TextButton(onClick = container.recentSearches::clear, modifier = Modifier.heightIn(min = 48.dp)) { Text("Clear all") }
            }
        }
        if (typed.isNotEmpty()) item("typed") { TextRow(Icons.Filled.Search, "Search for \"$typed\"") { onPick(typed) } }
        items(past, key = { "r-$it" }) { q ->
            TextRow(Icons.Outlined.History, q, Modifier.animateItem(), onRemove = { container.recentSearches.remove(q) }) { onPick(q) }
        }
        val s = found.takeIf { asks }
        if (s != null) {
            items(s.hashtags.filterNot { it.equals(typed, ignoreCase = true) }.take(5), key = { "t-$it" }) { t -> TextRow(Icons.Filled.Search, t) { onPick(t) } }
            items(s.users.take(8), key = { "u-${it.id}" }) { UserRow(it) }
        }
    }
}

@Composable
private fun TextRow(icon: ImageVector, text: String, modifier: Modifier = Modifier, onRemove: (() -> Unit)? = null, onClick: () -> Unit) {
    Row(
        modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = "Search", onClick = onClick).heightIn(min = 56.dp).padding(start = Space.text, end = Space.flush),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(horizontal = 16.dp))
        if (onRemove != null) IconButton(onClick = onRemove) { Icon(Icons.Filled.Close, "Remove \"$text\"") }
    }
}
