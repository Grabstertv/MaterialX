package com.grabsterstudios.materialx.ui.compose

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.mutableIntStateOf
import android.net.Uri
import android.text.format.DateUtils
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.automirrored.outlined.Reply
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.grabsterstudios.materialx.AppContainer
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.data.drafts.Draft
import com.grabsterstudios.materialx.ui.post.CardPosition
import com.grabsterstudios.materialx.ui.post.PostCache
import com.grabsterstudios.materialx.ui.post.cardShape
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import com.grabsterstudios.materialx.designsystem.ContentTabs
import com.grabsterstudios.materialx.model.ScheduledTweet
import com.grabsterstudios.materialx.ui.nav.LocalNavigator
import java.util.UUID

/**
 * Opens [draft] in the composer, with the post it replies to and the one it quotes when they can
 * be loaded. A thread that stopped partway carries on as a reply to its last posted part, with
 * only the parts still to post.
 */
fun openDraft(container: AppContainer, compose: ComposeController, draft: Draft) {
    container.appScope.launch {
        val f = draft.failure
        val d = if (f != null && f.posted > 0) draft.copy(
            segments = draft.remaining,
            replyToId = f.lastPostedId ?: draft.replyToId,
            replyToHandle = if (f.lastPostedId != null) (container.knownUser(draft.accountId) ?: container.viewer.value)?.handle ?: draft.replyToHandle else draft.replyToHandle,
            quoteId = null, quoteUrl = null, failure = null,
            // Only from the account that began it, unless that one signed out.
            continues = draft.accountId != null && container.accounts.state.value.accounts.any { it.id == draft.accountId },
        ).also { withContext(Dispatchers.IO) { container.drafts.save(it) } } else draft
        suspend fun load(id: String?) = id?.let { PostCache[it] ?: runCatching { container.repo.post(it) }.getOrNull() }
        val request = ComposeRequest(replyTo = load(d.replyToId), quote = load(d.quoteId), draft = d)
        // Already writing (picked from the drafts list): the composer stays open and switches over.
        if (compose.request != null) compose.replace(request) else compose.open(request)
    }
}

/** The Unsent panel's tabs. */
private enum class UnsentTab(val label: String) { Drafts("Drafts"), Scheduled("Scheduled"), Templates("Templates") }

/** One row under Scheduled: a post X holds, or one this phone holds (a draft with a time). */
private sealed interface ScheduledRow {
    val at: Long
    val key: String
    data class OnX(val post: ScheduledTweet) : ScheduledRow {
        override val at get() = post.executeAt
        override val key get() = "x:" + post.id
    }
    data class OnPhone(val draft: Draft) : ScheduledRow {
        override val at get() = draft.schedule!!.at
        override val key get() = "p:" + draft.id
    }
}

/**
 * Unsent posts, inside the composer (D61, D62): you're still writing, so it slides in over the
 * editor rather than leaving it. Drafts (saved on this phone), Scheduled (on X, or held by this
 * phone) and Templates. Pick one to carry on with it (what you were writing is kept), retry a
 * failed one, or delete one (asked first). [exclude]: the draft being edited. [onSaveTemplate]:
 * keeps what's being written as a template.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun UnsentPanel(
    exclude: String, onPick: (Draft) -> Unit, onClose: () -> Unit, onSaveTemplate: (() -> Unit)? = null,
    onPickScheduled: (ScheduledTweet) -> Unit,
) {
    val container = LocalAppContainer.current
    val nav = LocalNavigator.current
    val all by container.drafts.drafts.collectAsStateWithLifecycle()
    val templates by container.templates.drafts.collectAsStateWithLifecycle()
    val drafts = all.filter { !it.sending && !it.isEmpty && it.id != exclude && it.schedule == null }
    val held = all.filter { !it.sending && !it.isEmpty && it.id != exclude && it.schedule != null }
    // What X holds: asked when the panel opens, and again after a change.
    var onX by remember { mutableStateOf<List<ScheduledTweet>?>(null) }
    var xError by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    LaunchedEffect(reload) {
        runCatching { container.repo.scheduledTweets() }
            .onSuccess { onX = it; xError = null }
            .onFailure { xError = it.message ?: "Couldn't load what's scheduled on X" }
    }
    val scheduled = (onX.orEmpty().map { ScheduledRow.OnX(it) } + held.map { ScheduledRow.OnPhone(it) }).sortedBy { it.at }
    var deleting by remember { mutableStateOf<Draft?>(null) }
    var deletingTemplate by remember { mutableStateOf<Draft?>(null) }
    var deletingX by remember { mutableStateOf<ScheduledTweet?>(null) }
    val pager = rememberPagerState { UnsentTab.entries.size }
    val scope = rememberCoroutineScope()
    Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back to writing") }
                Text("Unsent", style = MaterialTheme.typography.titleLargeEmphasized, modifier = Modifier.padding(start = 4.dp))
            }
            val tabs = UnsentTab.entries
            ContentTabs(
                tabs, tabs[pager.targetPage], { t -> scope.launch { pager.animateScrollToPage(t.ordinal) } },
                { t ->
                    val n = when (t) { UnsentTab.Drafts -> drafts.size; UnsentTab.Scheduled -> scheduled.size; UnsentTab.Templates -> templates.size }
                    if (n > 0) "${t.label} ($n)" else t.label
                },
                pager = pager,
            )
            HorizontalPager(pager, Modifier.fillMaxSize()) { page ->
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    when (tabs[page]) {
                        UnsentTab.Drafts -> {
                            if (drafts.isEmpty()) item("empty") { Empty("No other drafts. What you write is saved here as you type, until it's posted. Drafts stay on this phone.") }
                            itemsIndexed(drafts, key = { _, d -> d.id }) { i, d ->
                                Box(Modifier.animateItem()) {
                                    DraftRow(
                                        d, positionOf(i, drafts.size),
                                        onOpen = { onPick(d) },
                                        onRetry = { container.sender.enqueue(d) },
                                        onDelete = { deleting = d },
                                    )
                                }
                            }
                        }
                        UnsentTab.Scheduled -> {
                            xError?.let { e ->
                                item("x-error") {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 8.dp)) {
                                        Text(
                                            "Couldn't load posts scheduled on X: $e", color = MaterialTheme.colorScheme.error,
                                            style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f),
                                        )
                                        TextButton(onClick = { reload++ }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Retry") }
                                    }
                                }
                            }
                            if (onX == null && xError == null) item("loading") {
                                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                    LoadingIndicator()
                                }
                            } else if (scheduled.isEmpty() && xError == null) item("empty") {
                                Empty("Nothing scheduled. Use the arrow next to Post to pick a time.")
                            }
                            itemsIndexed(scheduled, key = { _, r -> r.key }) { i, r ->
                                Box(Modifier.animateItem()) {
                                    when (r) {
                                        is ScheduledRow.OnPhone -> DraftRow(
                                            r.draft, positionOf(i, scheduled.size),
                                            onOpen = { onPick(r.draft) },
                                            onRetry = {},
                                            onDelete = { deleting = r.draft },
                                            scheduledAt = r.at,
                                            onSendNow = { container.phoneScheduler.sendNow(r.draft.id) },
                                        )
                                        is ScheduledRow.OnX -> ScheduledOnXRow(
                                            r.post, positionOf(i, scheduled.size),
                                            onOpen = { onPickScheduled(r.post) },
                                            onDelete = { deletingX = r.post },
                                        )
                                    }
                                }
                            }
                        }
                        UnsentTab.Templates -> {
                            onSaveTemplate?.let { save ->
                                item("save") {
                                    FilledTonalButton(
                                        onClick = save, shapes = ButtonDefaults.shapes(),
                                        modifier = Modifier.padding(bottom = 12.dp).heightIn(min = 48.dp),
                                    ) {
                                        Icon(Icons.Outlined.BookmarkAdd, null, Modifier.size(20.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("Save what you're writing")
                                    }
                                }
                            }
                            if (templates.isEmpty()) item("empty") { Empty("No templates yet. Save a post you write often, then start new ones from it here.") }
                            itemsIndexed(templates, key = { _, d -> d.id }) { i, t ->
                                Box(Modifier.animateItem()) {
                                    DraftRow(
                                        t, positionOf(i, templates.size),
                                        onOpen = {
                                            // A fresh copy: the template stays as it is.
                                            val now = System.currentTimeMillis()
                                            onPick(t.copy(id = UUID.randomUUID().toString(), created = now, updated = now, name = ""))
                                        },
                                        onRetry = {},
                                        onDelete = { deletingTemplate = t },
                                        template = true,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    deleting?.let { d ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(if (d.schedule != null) "Delete this scheduled post?" else "Delete this draft?") },
            text = { Text(if (d.isThread) "The whole thread will be gone for good." else "It will be gone for good.") },
            confirmButton = {
                TextButton(onClick = {
                    deleting = null
                    container.phoneScheduler.cancel(d.id)
                    container.appScope.launch(Dispatchers.IO) { container.drafts.delete(d.id) }
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } },
        )
    }
    deletingTemplate?.let { t ->
        AlertDialog(
            onDismissRequest = { deletingTemplate = null },
            title = { Text("Delete this template?") },
            text = { Text("Posts you made from it stay as they are.") },
            confirmButton = {
                TextButton(onClick = {
                    deletingTemplate = null
                    container.appScope.launch(Dispatchers.IO) { container.templates.delete(t.id) }
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deletingTemplate = null }) { Text("Cancel") } },
        )
    }
    deletingX?.let { p ->
        AlertDialog(
            onDismissRequest = { deletingX = null },
            title = { Text("Delete this scheduled post?") },
            text = { Text("X won't post it. It's removed from x.com's scheduled list too.") },
            confirmButton = {
                TextButton(onClick = {
                    deletingX = null
                    onX = onX?.filter { it.id != p.id }
                    container.appScope.launch {
                        runCatching { container.repo.deleteScheduled(p.id) }
                            .onFailure { nav.showMessage("Couldn't delete it: ${it.message}"); reload++ }
                    }
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deletingX = null }) { Text("Cancel") } },
        )
    }
}

private fun positionOf(i: Int, size: Int) = when {
    size == 1 -> CardPosition.Single
    i == 0 -> CardPosition.First
    i == size - 1 -> CardPosition.Last
    else -> CardPosition.Middle
}

@Composable
private fun Empty(text: String) {
    Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(16.dp))
}

/** A post X will publish: its time, text and media previews; tap to change it. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ScheduledOnXRow(p: ScheduledTweet, position: CardPosition, onOpen: () -> Unit, onDelete: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val shapeCard = cardShape(position, 28.dp)
    Surface(color = scheme.surfaceContainer, shape = shapeCard, modifier = Modifier.fillMaxWidth().clip(shapeCard).clickable(onClick = onOpen)) {
        Row(Modifier.padding(start = 16.dp, top = 16.dp, bottom = 16.dp, end = 4.dp)) {
            Surface(
                color = scheme.primaryContainer, contentColor = scheme.onPrimaryContainer,
                shape = MaterialShapes.Cookie9Sided.toShape(), modifier = Modifier.size(44.dp),
            ) { Box(contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Schedule, null, Modifier.size(22.dp)) } }
            Column(Modifier.weight(1f).padding(start = 16.dp, end = 4.dp)) {
                Text(scheduleLabel(p.executeAt), style = MaterialTheme.typography.titleSmallEmphasized, color = scheme.primary)
                Text(
                    p.text.trim().ifBlank { if (p.mediaIds.size > 1) "${p.mediaIds.size} photos or videos" else "Photo or video" },
                    style = MaterialTheme.typography.bodyLarge, maxLines = 3, overflow = TextOverflow.Ellipsis,
                    color = if (p.text.isBlank()) scheme.onSurfaceVariant else scheme.onSurface, modifier = Modifier.padding(top = 4.dp),
                )
                if (p.mediaUrls.isNotEmpty()) {
                    Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        p.mediaUrls.take(4).forEach { u ->
                            AsyncImage(u, null, contentScale = ContentScale.Crop, modifier = Modifier.size(56.dp).clip(RoundedCornerShape(14.dp)))
                        }
                    }
                }
                Text(
                    "On X · posts even if this phone is off", style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp),
                )
            }
            IconButton(onClick = onDelete) { Icon(Icons.Outlined.Delete, "Delete scheduled post", tint = scheme.onSurfaceVariant) }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DraftRow(
    d: Draft, position: CardPosition, onOpen: () -> Unit, onRetry: () -> Unit, onDelete: () -> Unit,
    scheduledAt: Long? = null, onSendNow: (() -> Unit)? = null, template: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val parts = d.segments.filter { !it.isEmpty }
    val first = parts.firstOrNull() ?: return
    val failure = d.failure
    // What it is, at a glance: one badge shape for every row, the icon says what it is (red when it failed).
    val shape = MaterialShapes.Cookie9Sided
    val icon = when {
        scheduledAt != null -> Icons.Outlined.Schedule
        template -> Icons.Outlined.Bookmarks
        parts.size > 1 -> Icons.Outlined.Forum
        d.replyToId != null -> Icons.AutoMirrored.Outlined.Reply
        d.quoteUrl != null -> Icons.Outlined.FormatQuote
        else -> Icons.Outlined.EditNote
    }
    val shapeCard = cardShape(position, 28.dp)
    Surface(
        color = scheme.surfaceContainer,
        shape = shapeCard,
        modifier = Modifier.fillMaxWidth().clip(shapeCard).clickable(onClick = onOpen),
    ) {
        Row(Modifier.padding(start = 16.dp, top = 16.dp, bottom = 16.dp, end = 4.dp)) {
            Surface(
                color = if (failure != null) scheme.errorContainer else scheme.secondaryContainer,
                contentColor = if (failure != null) scheme.onErrorContainer else scheme.onSecondaryContainer,
                shape = shape.toShape(),
                modifier = Modifier.size(44.dp),
            ) { Box(contentAlignment = Alignment.Center) { Icon(icon, null, Modifier.size(22.dp)) } }
            Column(Modifier.weight(1f).padding(start = 16.dp, end = 4.dp)) {
                scheduledAt?.let {
                    Text(scheduleLabel(it), style = MaterialTheme.typography.titleSmallEmphasized, color = scheme.tertiary, modifier = Modifier.padding(bottom = 4.dp))
                }
                if (template && d.name.isNotBlank()) {
                    Text(d.name, style = MaterialTheme.typography.titleSmallEmphasized, color = scheme.primary, modifier = Modifier.padding(bottom = 4.dp))
                }
                // The words first: that's what tells drafts apart.
                Text(
                    first.text.trim().ifBlank {
                        when {
                            first.poll != null -> "Poll"
                            first.media.any { it.mime.startsWith("video") } -> "Video"
                            first.media.size > 1 -> "${first.media.size} photos"
                            else -> "Photo"
                        }
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (first.text.isBlank()) scheme.onSurfaceVariant else scheme.onSurface,
                    maxLines = 3, overflow = TextOverflow.Ellipsis,
                )
                if (first.media.isNotEmpty()) {
                    Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        first.media.forEach { m ->
                            AsyncImage(
                                Uri.fromFile(File(m.path)), m.alt.ifBlank { null }, contentScale = ContentScale.Crop,
                                modifier = Modifier.size(56.dp).clip(RoundedCornerShape(14.dp)),
                            )
                        }
                    }
                }
                first.poll?.let { poll ->
                    Text(
                        "Poll: " + poll.filled.joinToString(" / "), style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp),
                    )
                }
                // Then what it is and when, quietly.
                Text(
                    listOfNotNull(
                        if (scheduledAt != null) "This phone sends it" else null,
                        LocalAppContainer.current.fromOther(d.accountId).trim().replaceFirstChar { it.uppercase() }.ifEmpty { null },
                        if (d.replyControl != com.grabsterstudios.materialx.model.ReplyControl.Everyone) d.replyControl.rowLabel else null,
                        d.replyToHandle?.let { "Reply to @$it" } ?: if (d.quoteUrl != null) "Quote" else null,
                        if (parts.size > 1) "${parts.size} posts" else null,
                        when {
                            scheduledAt != null -> null
                            System.currentTimeMillis() - d.updated < 60_000 -> "Just now"
                            else -> DateUtils.getRelativeTimeSpanString(d.updated, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString()
                        },
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 8.dp),
                )
                failure?.let { f ->
                    Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            (if (f.scheduledFor != null) "Couldn't schedule" else "Didn't send") +
                                (if (f.posted > 0) " (${f.posted} of ${parts.size} posted)" else "") + ": " + f.message,
                            style = MaterialTheme.typography.labelLarge, color = scheme.error,
                            maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        // A schedule that didn't go through reopens with its time (Retry would post it now).
                        FilledTonalButton(
                            onClick = if (f.scheduledFor != null) onOpen else onRetry,
                            shapes = ButtonDefaults.shapes(), modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text(if (f.scheduledFor != null) "Open" else if (f.posted > 0) "Continue" else "Retry")
                        }
                    }
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Outlined.Delete,
                        if (template) "Delete template" else if (scheduledAt != null) "Delete scheduled post" else "Delete draft",
                        tint = scheme.onSurfaceVariant,
                    )
                }
                onSendNow?.let { send ->
                    TextButton(onClick = send, modifier = Modifier.heightIn(min = 48.dp)) { Text("Send now") }
                }
            }
        }
    }
}
