package com.grabsterstudios.materialx.ui.home

import com.grabsterstudios.materialx.ui.common.PageMessage
import com.grabsterstudios.materialx.ui.common.PageLoading
import com.grabsterstudios.materialx.designsystem.Space
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
 * follow. Your ad and "Who to follow" switches apply, as in any feed. Hidden until asked for;
 * [onHide] puts it away again (D93).
 */
@Composable
fun SideColumn(onHide: () -> Unit) {
    val container = LocalAppContainer.current
    val vm = rememberTimeline("home-side", root = true) { cursor -> container.repo.sidebar(cursor) }
    val state by vm.state.collectAsStateWithLifecycle()
    val loadedAt = remember(state.generation) { android.os.SystemClock.elapsedRealtime() }
    LaunchedEffect(Unit) { if (android.os.SystemClock.elapsedRealtime() - loadedAt > STALE_MS) vm.refresh() }
    val trends = state.items.filterIsInstance<TimelineItem.Trend>().take(MAX_TRENDS)
    val people = state.items.filterIsInstance<TimelineItem.UserItem>().take(MAX_PEOPLE)
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
    // As tall as Home's top bar beside it, and always there, so the column can be put away at any time.
    Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(end = Space.flush), verticalAlignment = Alignment.CenterVertically) {
        Title(if (trends.isEmpty() && people.isNotEmpty()) "Who to follow" else "Trending", Modifier.weight(1f))
        IconButton(onClick = onHide, shapes = IconButtonDefaults.shapes()) { Icon(Icons.Outlined.Close, "Hide trending") }
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = LocalBottomInset.current)) {
        if (state.initialLoading) item("loading") {
            PageLoading()
        }
        else if (trends.isEmpty() && people.isEmpty()) item("empty") {
            PageMessage(state.error ?: "Nothing trending right now.", action = "Try again", onAction = vm::refresh)
        }
        items(trends, key = { it.key }) { TrendRow(it) }
        if (people.isNotEmpty()) {
            if (trends.isNotEmpty()) item("people") { Title("Who to follow", Modifier.padding(top = Space.m)) }
            items(people, key = { it.key }) { UserRow(it.user) }
        }
    }
    }
}

@Composable
private fun Title(text: String, modifier: Modifier = Modifier) = Text(
    text, style = MaterialTheme.typography.titleLargeEmphasized,
    modifier = modifier.padding(horizontal = Space.text, vertical = Space.s).semantics { heading() },
)
