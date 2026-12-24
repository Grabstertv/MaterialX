package com.grabsterstudios.materialx.ui.home

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.model.TimelineItem
import com.grabsterstudios.materialx.ui.nav.LocalBottomInset
import com.grabsterstudios.materialx.ui.timeline.TrendRow
import com.grabsterstudios.materialx.ui.timeline.UserRow
import com.grabsterstudios.materialx.ui.timeline.rememberTimeline

private const val STALE_MS = 15 * 60 * 1000L
private const val MAX_TRENDS = 8
private const val MAX_PEOPLE = 5

/**
 * Beside Home on the unfolded screen while no post is open there (D80): what's trending and who to
 * follow. Your ad and "Who to follow" switches apply, as in any feed.
 */
@Composable
fun SideColumn() {
    val container = LocalAppContainer.current
    val vm = rememberTimeline("home-side", root = true) { cursor -> container.repo.sidebar(cursor) }
    val state by vm.state.collectAsStateWithLifecycle()
    val loadedAt = remember(state.generation) { android.os.SystemClock.elapsedRealtime() }
    LaunchedEffect(Unit) { if (android.os.SystemClock.elapsedRealtime() - loadedAt > STALE_MS) vm.refresh() }
    val trends = state.items.filterIsInstance<TimelineItem.Trend>().take(MAX_TRENDS)
    val people = state.items.filterIsInstance<TimelineItem.UserItem>().take(MAX_PEOPLE)
    LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PaddingValues(top = 8.dp, bottom = LocalBottomInset.current)) {
        if (state.initialLoading) item("loading") {
            androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().padding(48.dp), Alignment.Center) { LoadingIndicator() }
        }
        else if (trends.isEmpty() && people.isEmpty()) item("empty") {
            Row(Modifier.padding(horizontal = 24.dp, vertical = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(state.error ?: "Nothing trending right now.", Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = vm::refresh, modifier = Modifier.heightIn(min = 48.dp)) { Text("Try again") }
            }
        }
        if (trends.isNotEmpty()) {
            item("trends") { Title("Trending") }
            items(trends, key = { it.key }) { TrendRow(it) }
        }
        if (people.isNotEmpty()) {
            item("people") { Spacer(Modifier.height(12.dp)); Title("Who to follow") }
            items(people, key = { it.key }) { UserRow(it.user) }
        }
    }
}

@Composable
private fun Title(text: String) = Text(
    text, style = MaterialTheme.typography.titleLargeEmphasized,
    modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp).semantics { heading() },
)
