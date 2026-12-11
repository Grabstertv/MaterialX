package com.grabsterstudios.materialx.ui.compose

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
import androidx.compose.material.icons.outlined.Delete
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
import androidx.compose.runtime.collectAsState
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
            replyToHandle = if (f.lastPostedId != null) container.viewer.value?.handle ?: draft.replyToHandle else draft.replyToHandle,
            quoteId = null, quoteUrl = null, failure = null,
        ).also { withContext(Dispatchers.IO) { container.drafts.save(it) } } else draft
        suspend fun load(id: String?) = id?.let { PostCache[it] ?: runCatching { container.repo.post(it) }.getOrNull() }
        val request = ComposeRequest(replyTo = load(d.replyToId), quote = load(d.quoteId), draft = d)
        // Already writing (picked from the drafts list): the composer stays open and switches over.
        if (compose.request != null) compose.replace(request) else compose.open(request)
    }
}

/**
 * The drafts list, inside the composer (D61): you're still writing, so it slides in over the
 * editor rather than leaving it. Pick one to carry on with it (what you were writing is kept),
 * retry a failed one, or delete one (asked first). [exclude]: the draft being edited.
 */
@Composable
internal fun DraftsPanel(exclude: String, onPick: (Draft) -> Unit, onClose: () -> Unit) {
    val container = LocalAppContainer.current
    val all by container.drafts.drafts.collectAsState()
    val drafts = all.filter { !it.sending && !it.isEmpty && it.id != exclude }
    var deleting by remember { mutableStateOf<Draft?>(null) }
    Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back to writing") }
                Column(Modifier.padding(start = 4.dp)) {
                    Text("Drafts", style = MaterialTheme.typography.titleLargeEmphasized)
                    Text("Saved on this phone", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (drafts.isEmpty()) item("empty") {
                    Text(
                        "No other drafts. What you write is saved here as you type, until it's posted.",
                        style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
                itemsIndexed(drafts, key = { _, d -> d.id }) { i, d ->
                    val position = when {
                        drafts.size == 1 -> CardPosition.Single
                        i == 0 -> CardPosition.First
                        i == drafts.lastIndex -> CardPosition.Last
                        else -> CardPosition.Middle
                    }
                    Box(Modifier.animateItem()) {
                        DraftRow(
                            d, position,
                            onOpen = { onPick(d) },
                            onRetry = { container.sender.enqueue(d) },
                            onDelete = { deleting = d },
                        )
                    }
                }
            }
        }
    }
    deleting?.let { d ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete this draft?") },
            text = { Text(if (d.isThread) "The whole thread will be gone for good." else "It will be gone for good.") },
            confirmButton = {
                TextButton(onClick = {
                    deleting = null
                    container.appScope.launch(Dispatchers.IO) { container.drafts.delete(d.id) }
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } },
        )
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DraftRow(d: Draft, position: CardPosition, onOpen: () -> Unit, onRetry: () -> Unit, onDelete: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val parts = d.segments.filter { !it.isEmpty }
    val first = parts.firstOrNull() ?: return
    val failure = d.failure
    // What it is, at a glance: a shaped badge (red when it failed to send).
    val (icon, shape) = when {
        parts.size > 1 -> Icons.Outlined.Forum to MaterialShapes.Cookie9Sided
        d.replyToId != null -> Icons.AutoMirrored.Outlined.Reply to MaterialShapes.Clover4Leaf
        d.quoteUrl != null -> Icons.Outlined.FormatQuote to MaterialShapes.Pentagon
        else -> Icons.Outlined.EditNote to MaterialShapes.Sunny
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
                // The words first: that's what tells drafts apart.
                Text(
                    first.text.trim().ifBlank {
                        when {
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
                // Then what it is and when, quietly.
                Text(
                    listOfNotNull(
                        d.replyToHandle?.let { "Reply to @$it" } ?: if (d.quoteUrl != null) "Quote" else null,
                        if (parts.size > 1) "${parts.size} posts" else null,
                        if (System.currentTimeMillis() - d.updated < 60_000) "Just now"
                        else DateUtils.getRelativeTimeSpanString(d.updated, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString(),
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 8.dp),
                )
                failure?.let { f ->
                    Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Didn't send" + (if (f.posted > 0) " (${f.posted} of ${parts.size} posted)" else "") + ": " + f.message,
                            style = MaterialTheme.typography.labelLarge, color = scheme.error,
                            maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        FilledTonalButton(onClick = onRetry, shapes = androidx.compose.material3.ButtonDefaults.shapes(), modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(if (f.posted > 0) "Continue" else "Retry")
                        }
                    }
                }
            }
            IconButton(onClick = onDelete) { Icon(Icons.Outlined.Delete, "Delete draft", tint = scheme.onSurfaceVariant) }
        }
    }
}
