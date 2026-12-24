package com.grabsterstudios.materialx.ui.settings

import android.content.Context
import android.net.Uri
import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.AutoAwesomeMotion
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.PersonOff
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.adblock.FilterBackup
import com.grabsterstudios.materialx.adblock.FilterRule
import com.grabsterstudios.materialx.adblock.FilterSettings
import com.grabsterstudios.materialx.adblock.RuleAction
import com.grabsterstudios.materialx.adblock.RuleKind
import com.grabsterstudios.materialx.adblock.WebList
import com.grabsterstudios.materialx.data.filters.BlockCounts
import com.grabsterstudios.materialx.designsystem.ChoiceChipsRow
import com.grabsterstudios.materialx.ui.common.compactCount
import com.grabsterstudios.materialx.ui.filters.RuleEditorSheet
import com.grabsterstudios.materialx.ui.filters.icon
import com.grabsterstudios.materialx.ui.filters.label
import com.grabsterstudios.materialx.ui.filters.timeLeft
import com.grabsterstudios.materialx.ui.nav.LocalNavigator
import com.grabsterstudios.materialx.ui.post.CardPosition
import com.grabsterstudios.materialx.ui.post.cardShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.UUID

private const val FEW_RULES = 6

private fun positionOf(i: Int, size: Int) = when {
    size == 1 -> CardPosition.Single
    i == 0 -> CardPosition.First
    i == size - 1 -> CardPosition.Last
    else -> CardPosition.Middle
}

/** Ads, your own filters, web blocklists, and moving them between phones (D76, D77). */
@Composable
fun AdBlockSettingsScreen(onBack: () -> Unit) {
    val container = LocalAppContainer.current
    val nav = LocalNavigator.current
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val filters by container.filters.state.collectAsStateWithLifecycle()
    val counts by container.filters.stats.counts.collectAsStateWithLifecycle()
    val listInfo by container.filters.lists.info.collectAsStateWithLifecycle()
    val updating by container.filters.lists.updating.collectAsStateWithLifecycle()
    fun update(f: (FilterSettings) -> FilterSettings) { container.appScope.launch { container.filters.update(f) } }

    var kind by rememberSaveable { mutableStateOf<RuleKind?>(null) }
    var all by rememberSaveable { mutableStateOf(false) }
    var editing by remember { mutableStateOf<FilterRule?>(null) }
    var adding by remember { mutableStateOf(false) }
    var addList by remember { mutableStateOf(false) }
    var resetting by remember { mutableStateOf(false) }
    var incoming by remember { mutableStateOf<FilterBackup.Import?>(null) }

    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) container.appScope.launch {
            val text = FilterBackup.write(container.settings.filtersNow())
            runCatching { withContext(Dispatchers.IO) { writeText(context, uri, text) } }
                .onSuccess { nav.showMessage("Filters exported") }
                .onFailure { nav.showMessage("Couldn't save the file") }
        }
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) container.appScope.launch {
            runCatching { withContext(Dispatchers.IO) { FilterBackup.read(readText(context, uri)) } }
                .onSuccess { incoming = it }
                .onFailure { nav.showMessage((it as? IllegalArgumentException)?.message ?: "Couldn't read the file") }
        }
    }

    val shown = filters.rules.filter { kind == null || it.kind == kind }
    val visible = if (all) shown else shown.take(FEW_RULES)
    val now = remember(filters, counts) { System.currentTimeMillis() }

    SettingsPage("Content & Ad Blocking", "Ads, your filters and web blocklists", onBack) {
        item("count") { CountCard(counts) { resetting = true } }

        item { GroupLabel("Your filters") }
        item("kinds") {
            ChoiceChipsRow(
                listOf<RuleKind?>(null) + RuleKind.entries, kind, { kind = it },
                { when (it) { null -> "All"; RuleKind.Word -> "Words"; RuleKind.Pattern -> "Patterns"; RuleKind.Account -> "Accounts"; RuleKind.Website -> "Websites" } },
                contentPadding = PaddingValues(bottom = 8.dp),
            )
        }
        if (shown.isEmpty()) item("no-rules") {
            Surface(color = scheme.surfaceContainer, shape = MaterialTheme.shapes.extraLarge, modifier = Modifier.fillMaxWidth()) {
                Text(
                    "Hide or collapse posts by word, account or website. Filters work in your feeds, search, notifications and replies, " +
                        "not on profiles you open or in your bookmarks.",
                    style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, modifier = Modifier.padding(20.dp),
                )
            }
        }
        items(visible, key = { "rule-" + it.id }) { r ->
            val i = visible.indexOf(r)
            RuleRow(
                r, now, counts.byRule[r.id] ?: 0, positionOf(i, visible.size), onClick = { editing = r },
                onEnabled = { on -> update { s -> s.copy(rules = s.rules.map { if (it.id == r.id) it.copy(enabled = on) else it }) } },
            )
        }
        item("add-rule") {
            Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                FilledTonalButton(onClick = { adding = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Filled.Add, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Add filter")
                }
                if (shown.size > FEW_RULES) TextButton(onClick = { all = !all }, modifier = Modifier.padding(start = 8.dp).heightIn(min = 48.dp)) {
                    Text(if (all) "Show fewer" else "Show all ${shown.size}")
                }
            }
        }

        item { GroupLabel("Hide from timelines") }
        item {
            SwitchRow(Icons.Outlined.Campaign, "Promoted posts", "Ads in Home, search, profiles and replies", scheme.secondaryContainer, scheme.onSecondaryContainer, CircleShape,
                CardPosition.First, filters.blockPromotedPosts) { v -> update { it.copy(blockPromotedPosts = v) } }
        }
        item {
            SwitchRow(Icons.Outlined.PersonOff, "Promoted accounts", "Sponsored follow suggestions", scheme.secondaryContainer, scheme.onSecondaryContainer, CircleShape,
                CardPosition.Middle, filters.blockPromotedAccounts) { v -> update { it.copy(blockPromotedAccounts = v) } }
        }
        item {
            SwitchRow(Icons.AutoMirrored.Outlined.TrendingUp, "Promoted trends", "Sponsored trends in Explore", scheme.secondaryContainer, scheme.onSecondaryContainer, CircleShape,
                CardPosition.Middle, filters.blockPromotedTrends) { v -> update { it.copy(blockPromotedTrends = v) } }
        }
        item {
            SwitchRow(Icons.Outlined.PersonAdd, "Who to follow", "All follow suggestions in feeds", scheme.secondaryContainer, scheme.onSecondaryContainer, CircleShape,
                CardPosition.Middle, filters.blockWhoToFollow) { v -> update { it.copy(blockWhoToFollow = v) } }
        }
        item {
            SwitchRow(Icons.Outlined.AutoAwesomeMotion, "Other inserts", "Premium upsells, carousels and modules", scheme.secondaryContainer, scheme.onSecondaryContainer, CircleShape,
                CardPosition.Last, filters.blockUnsupportedInserts) { v -> update { it.copy(blockUnsupportedInserts = v) } }
        }

        item { GroupLabel("Blocklists for web pages") }
        items(filters.webLists, key = { "list-" + it.id }) { l ->
            val info = listInfo[l.id]
            ListRow(
                l, positionOf(filters.webLists.indexOf(l), filters.webLists.size + 1),
                when {
                    l.id in updating -> "Updating…"
                    info?.error != null -> info.error + if (info.rules > 0) ". Using the last copy." else ""
                    info != null && info.rules > 0 -> "${compactCount(info.rules.toLong())} rules · updated " +
                        DateUtils.getRelativeTimeSpanString(info.updatedAt, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS)
                    l.id == "easylist" -> "Ads"
                    l.id == "easyprivacy" -> "Trackers"
                    else -> l.url
                },
                info?.error != null && l.id !in updating,
                onEnabled = { on -> update { s -> s.copy(webLists = s.webLists.map { if (it.id == l.id) it.copy(enabled = on) else it }) } },
                onRemove = if (l.builtIn) null else ({
                    update { s -> s.copy(webLists = s.webLists.filter { it.id != l.id }) }
                    nav.showMessage("List removed", action = "Undo" to { update { s -> s.copy(webLists = s.webLists + l) } })
                }),
            )
        }
        item("add-list") {
            SettingsRow(
                Icons.AutoMirrored.Outlined.PlaylistAdd, "Add a list", "A link to a list in EasyList or hosts format",
                scheme.tertiaryContainer, scheme.onTertiaryContainer, CircleShape, CardPosition.Last,
            ) { addList = true }
        }
        item("list-note") {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Text(
                    "For X's web pages inside the app: Grok, Chat, Premium and X's settings. Lists come straight from their makers and update weekly on Wi-Fi.",
                    style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant,
                )
                if (filters.webLists.any { it.enabled }) TextButton(
                    onClick = { container.appScope.launch { container.filters.refresh() } }, enabled = updating.isEmpty(), modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Outlined.Refresh, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Update now")
                }
            }
        }

        item { GroupLabel("Move your filters") }
        item {
            SettingsRow(Icons.Outlined.FileUpload, "Export", "Save your filters, switches and list links to a file", scheme.secondaryContainer, scheme.onSecondaryContainer,
                CircleShape, CardPosition.First) { runCatching { export.launch("materialx-filters.json") }.onFailure { nav.showMessage("No app can save files") } }
        }
        item {
            SettingsRow(Icons.Outlined.FileDownload, "Import", "From a MaterialX file, or a text file with one word per line", scheme.secondaryContainer, scheme.onSecondaryContainer,
                CircleShape, CardPosition.Last) {
                // Some file apps call .json files "octet-stream": any file can be picked, and is checked when read.
                runCatching { import.launch(arrayOf("*/*")) }.onFailure { nav.showMessage("No app can open files") }
            }
        }
    }

    if (adding) RuleEditorSheet(null, startKind = kind ?: RuleKind.Word) { adding = false }
    editing?.let { r -> androidx.compose.runtime.key(r.id) { RuleEditorSheet(r) { editing = null } } }
    if (addList) AddListDialog(filters.webLists, onDismiss = { addList = false }) { l -> addList = false; update { it.copy(webLists = it.webLists + l) } }
    if (resetting) AlertDialog(
        onDismissRequest = { resetting = false },
        title = { Text("Start counting again?") }, text = { Text("Your filters stay. Only the numbers go back to zero.") },
        confirmButton = { TextButton(onClick = { resetting = false; container.filters.stats.reset() }) { Text("Reset") } },
        dismissButton = { TextButton(onClick = { resetting = false }) { Text("Cancel") } },
    )
    incoming?.let { file ->
        ImportDialog(file, filters.rules.size, onDismiss = { incoming = null }) { change ->
            incoming = null
            container.appScope.launch {
                val before = container.settings.filtersNow()
                container.filters.update { change(it) }
                nav.showMessage("Filters imported", action = "Undo" to { update { before } })
            }
        }
    }
}

/** The big number, and what it's made of. */
@Composable
private fun CountCard(c: BlockCounts, onReset: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(color = scheme.primaryContainer, contentColor = scheme.onPrimaryContainer, shape = MaterialTheme.shapes.extraLarge, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(color = scheme.primary, contentColor = scheme.onPrimary, shape = MaterialShapes.Cookie9Sided.toShape(), modifier = Modifier.size(72.dp)) {
                androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Shield, null, Modifier.size(32.dp)) }
            }
            Column(Modifier.weight(1f).padding(start = 20.dp)) {
                Text(compactCount(c.total, showZero = true), style = MaterialTheme.typography.displaySmallEmphasized)
                Text(
                    "blocked since " + DateUtils.formatDateTime(LocalContext.current, c.since, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    "${compactCount(c.ads, showZero = true)} ads and inserts · ${compactCount(c.filtered, showZero = true)} by your filters · ${compactCount(c.web, showZero = true)} on web pages",
                    style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp),
                )
            }
            if (c.total > 0) IconButton(onClick = onReset) { Icon(Icons.Outlined.Refresh, "Reset the count") }
        }
    }
}

@Composable
private fun RuleRow(r: FilterRule, now: Long, hits: Long, position: CardPosition, onClick: () -> Unit, onEnabled: (Boolean) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(onClick = onClick, color = scheme.surfaceContainer, shape = cardShape(position, 28.dp), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.heightIn(min = 76.dp).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(color = scheme.tertiaryContainer, contentColor = scheme.onTertiaryContainer, shape = CircleShape, modifier = Modifier.size(48.dp)) {
                androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) { Icon(r.kind.icon, r.kind.name) }
            }
            Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                Text(r.label(), style = MaterialTheme.typography.titleMediumEmphasized, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    listOfNotNull(
                        if (r.action == RuleAction.Hide) "Hide" else "Collapse", r.timeLeft(now),
                        if (hits > 0) "${compactCount(hits)} blocked" else null,
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant,
                )
            }
            Switch(r.enabled, onEnabled, modifier = Modifier.semantics { contentDescription = "Use ${r.label()}" })
        }
    }
}

@Composable
private fun ListRow(l: WebList, position: CardPosition, detail: String, failed: Boolean, onEnabled: (Boolean) -> Unit, onRemove: (() -> Unit)?) {
    val scheme = MaterialTheme.colorScheme
    Surface(color = scheme.surfaceContainer, shape = cardShape(position, 28.dp), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.heightIn(min = 76.dp).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(l.name, style = MaterialTheme.typography.titleMediumEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(detail, style = MaterialTheme.typography.bodyMedium, color = if (failed) scheme.error else scheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            onRemove?.let { IconButton(onClick = it) { Icon(Icons.Outlined.Delete, "Remove ${l.name}") } }
            Switch(l.enabled, onEnabled, modifier = Modifier.semantics { contentDescription = "Use ${l.name}" })
        }
    }
}

@Composable
private fun AddListDialog(current: List<WebList>, onDismiss: () -> Unit, onAdd: (WebList) -> Unit) {
    var url by rememberSaveable { mutableStateOf("") }
    val link = url.trim().let { if (it.isNotEmpty() && "://" !in it) "https://$it" else it }
    val host = runCatching { java.net.URI(link).host }.getOrNull()
    val error = when {
        url.isBlank() -> null
        !link.startsWith("https://") -> "Only https:// links work"
        host == null || '.' !in host -> "That isn't a link"
        current.any { it.url == link } -> "This list is already here"
        else -> null
    }
    AlertDialog(
        onDismissRequest = onDismiss, title = { Text("Add a list") },
        text = {
            OutlinedTextField(
                url, { url = it.trim() }, label = { Text("Link to the list") }, singleLine = true, isError = error != null,
                supportingText = { Text(error ?: "Only add lists you trust: a bad one can break pages.") }, modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(enabled = url.isNotBlank() && error == null, onClick = { onAdd(WebList(UUID.randomUUID().toString(), host.orEmpty().removePrefix("www."), link, enabled = true)) }) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun ImportDialog(file: FilterBackup.Import, mine: Int, onDismiss: () -> Unit, onApply: ((FilterSettings) -> FilterSettings) -> Unit) {
    fun n(count: Int, one: String, many: String) = if (count == 1) "1 $one" else "$count $many"
    AlertDialog(
        onDismissRequest = onDismiss, title = { Text("Import filters?") },
        text = {
            Column {
                Text("This file has " + n(file.rules.size, "filter", "filters") + (if (file.webLists.isEmpty()) "." else " and " + n(file.webLists.size, "blocklist link", "blocklist links") + "."))
                if (file.skipped > 0) Text("${n(file.skipped, "entry", "entries")} can't be used and will be left out.", Modifier.padding(top = 8.dp))
                Text("Add keeps what you have and adds what's new.", Modifier.padding(top = 8.dp))
                Text("Replace swaps ${n(mine, "filter", "filters")} of yours" + (if (file.settings != null) ", your switches and your lists" else "") + " for the file's.", Modifier.padding(top = 8.dp))
            }
        },
        confirmButton = { TextButton(onClick = { onApply { FilterBackup.merge(it, file) } }) { Text("Add") } },
        dismissButton = {
            Row {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                TextButton(onClick = { onApply { FilterBackup.replace(it, file) } }) { Text("Replace") }
            }
        },
    )
}

private fun writeText(context: Context, uri: Uri, text: String) {
    // "wt": an existing longer file is cut, not just written over.
    (context.contentResolver.openOutputStream(uri, "wt") ?: throw IOException("no stream")).use { it.write(text.toByteArray()) }
}

private fun readText(context: Context, uri: Uri): String {
    val bytes = (context.contentResolver.openInputStream(uri) ?: throw IOException("no stream")).use { s ->
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        while (true) {
            val n = s.read(buf)
            if (n < 0) break
            out.write(buf, 0, n)
            require(out.size() <= FilterBackup.MAX_BYTES) { "This file is too big to be a filters file" }
        }
        out.toByteArray()
    }
    return String(bytes, Charsets.UTF_8)
}
