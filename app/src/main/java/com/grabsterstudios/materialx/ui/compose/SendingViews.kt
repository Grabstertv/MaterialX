package com.grabsterstudios.materialx.ui.compose

import com.grabsterstudios.materialx.ui.common.pageCard
import com.grabsterstudios.materialx.designsystem.Space
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.grabsterstudios.materialx.designsystem.revealOut
import com.grabsterstudios.materialx.designsystem.revealIn
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.grabsterstudios.materialx.AppContainer
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.data.send.Outgoing
import com.grabsterstudios.materialx.data.send.SendState
import com.grabsterstudios.materialx.model.Post
import com.grabsterstudios.materialx.ui.post.Avatar
import com.grabsterstudios.materialx.ui.post.CardPosition
import com.grabsterstudios.materialx.ui.post.cardShape
import java.io.File

/** Still on its way: waiting out undo, uploading or posting (not finished or failed). */
private val Outgoing.active get() =
    state is SendState.Waiting || state is SendState.Uploading || state is SendState.Posting || state is SendState.Scheduling

/** What an outgoing post is doing, in a few words. */
private fun label(state: SendState, now: Long): String = when (state) {
    is SendState.Waiting -> "Sending in ${((state.until - now + 999) / 1000).coerceAtLeast(0)}s"
    is SendState.Uploading -> when {
        state.fraction == null -> "Processing video…"
        state.of > 1 -> "Uploading · post ${state.part} of ${state.of}"
        else -> "Uploading media…"
    }
    is SendState.Posting -> if (state.of > 1) "Posting ${state.part} of ${state.of}…" else "Posting…"
    SendState.Scheduling -> "Scheduling…"
    is SendState.Scheduled -> "Scheduled for ${scheduleLabel(state.at)}"
    is SendState.Done -> "Posted"
    is SendState.Failed -> "Couldn't post"
}

/** The wall clock, every frame, while the undo countdown shows. */
@Composable
private fun frameClock() = produceState(System.currentTimeMillis()) {
    while (true) { withFrameMillis { }; value = System.currentTimeMillis() }
}

/** An M3E wavy bar: the undo countdown filling, upload progress, or busy while X works. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SendProgress(state: SendState, now: Long, modifier: Modifier = Modifier) {
    val m = modifier.fillMaxWidth()
    when (state) {
        is SendState.Waiting -> {
            val p = (1f - (state.until - now).toFloat() / state.length).coerceIn(0f, 1f)
            LinearWavyProgressIndicator(progress = { p }, modifier = m)
        }
        is SendState.Uploading -> state.fraction?.let { f -> LinearWavyProgressIndicator(progress = { f }, modifier = m) }
            ?: LinearWavyProgressIndicator(modifier = m)
        is SendState.Posting, SendState.Scheduling -> LinearWavyProgressIndicator(modifier = m)
        else -> Unit
    }
}

/** Takes a post back from its undo window into the composer. */
fun editOutgoing(container: AppContainer, compose: ComposeController, id: String) {
    val draft = container.sender.cancel(id) ?: return
    openDraft(container, compose, draft)
}

/**
 * The sending pill, floating above the navigation on every screen while anything is on its way
 * (D61): your picture, what it's doing, a wavy progress bar, and during the undo window Edit and
 * Send now.
 */
@Composable
fun SendingPill(modifier: Modifier = Modifier) {
    val container = LocalAppContainer.current
    val compose = LocalCompose.current
    val outgoing by container.sender.outgoing.collectAsStateWithLifecycle()
    val viewer by container.viewer.collectAsStateWithLifecycle()
    val active = outgoing.filter { it.active }
    val o = active.firstOrNull()
    AnimatedVisibility(
        visible = o != null,
        enter = revealIn(),
        exit = revealOut(),
        modifier = modifier,
    ) {
        // Kept through the exit animation.
        val shown = o ?: return@AnimatedVisibility
        val now by frameClock()
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            shape = RoundedCornerShape(28.dp),
            shadowElevation = 6.dp,
            modifier = Modifier.padding(horizontal = Space.page, vertical = Space.xs).widthIn(max = 560.dp).fillMaxWidth()
                // Said once per stage, not on every tick of the countdown.
                .semantics { liveRegion = LiveRegionMode.Polite; contentDescription = if (shown.state is SendState.Waiting) "Sending soon" else "Sending your post" },
        ) {
            Row(Modifier.padding(start = Space.m, end = Space.s, top = Space.s, bottom = Space.s), verticalAlignment = Alignment.CenterVertically) {
                // Of the account it goes out from (D88).
                (container.knownUser(shown.draft.accountId) ?: viewer)?.let { Avatar(it, 36.dp, clickable = false) }
                Spacer(Modifier.width(Space.s))
                Column(Modifier.weight(1f)) {
                    Text(
                        label(shown.state, now) + if (active.size > 1) " · ${active.size - 1} more" else "",
                        style = MaterialTheme.typography.titleSmallEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    // On its own line: beside the countdown the name was cut off.
                    container.fromOther(shown.draft.accountId).trim().takeIf { it.isNotEmpty() }?.let {
                        Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.size(Space.s))
                    SendProgress(shown.state, now)
                }
                if (shown.state is SendState.Waiting) {
                    Spacer(Modifier.width(4.dp))
                    TextButton(onClick = { editOutgoing(container, compose, shown.draft.id) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Edit") }
                    FilledTonalButton(onClick = { container.sender.sendNow(shown.draft.id) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Send now") }
                }
            }
        }
    }
}

/**
 * Your own posts on their way and just sent, on top of a feed (Home, your profile): each one
 * still going out as a greyed card with its progress, then the post itself once it's live, until
 * the feed brings it ([present]: ids the feed already shows).
 */
fun LazyListScope.ownSending(outgoing: List<Outgoing>, sent: List<Post>, present: Set<String>, row: @Composable (Post) -> Unit) {
    outgoing.filter { it.active && it.draft.replyToId == null }.forEach { o ->
        item("sending-${o.draft.id}") { Box(Modifier.animateItem()) { PendingPostCard(o) } }
    }
    sent.filter { it.id !in present }.forEach { p ->
        item("sent-${p.id}") { Box(Modifier.animateItem()) { row(p) } }
    }
}

/** A post being sent, as it will look, greyed out, with its progress and (while it can) Edit / Send now. */
@Composable
fun PendingPostCard(o: Outgoing, modifier: Modifier = Modifier) {
    val container = LocalAppContainer.current
    val compose = LocalCompose.current
    val viewer by container.viewer.collectAsStateWithLifecycle()
    val now by frameClock()
    val parts = o.draft.remaining
    val first = parts.firstOrNull() ?: return
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = cardShape(CardPosition.Single, 28.dp),
        modifier = modifier.pageCard(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Column(Modifier.graphicsLayer { alpha = 0.55f }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    viewer?.let { Avatar(it, 44.dp, clickable = false) }
                    Spacer(Modifier.width(Space.s))
                    Column {
                        Text(viewer?.name.orEmpty(), style = MaterialTheme.typography.titleSmallEmphasized, maxLines = 1)
                        Text("@${viewer?.handle.orEmpty()}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                }
                if (first.text.isNotBlank()) {
                    Text(first.text.trim(), style = MaterialTheme.typography.bodyLarge, maxLines = 8, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = Space.s))
                }
                if (first.media.isNotEmpty()) {
                    Row(Modifier.padding(top = Space.s), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        first.media.forEach { m ->
                            AsyncImage(
                                Uri.fromFile(File(m.path)), m.alt.ifBlank { null }, contentScale = ContentScale.Crop,
                                modifier = Modifier.weight(1f).aspectRatio(if (first.media.size == 1) 16f / 9f else 1f).clip(RoundedCornerShape(16.dp)),
                            )
                        }
                    }
                }
                if (parts.size > 1) {
                    Text(
                        "+ ${parts.size - 1} more ${if (parts.size == 2) "post" else "posts"} in this thread",
                        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
            Spacer(Modifier.size(Space.m))
            Text(label(o.state, now), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.size(Space.s))
            SendProgress(o.state, now)
            if (o.state is SendState.Waiting) {
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { editOutgoing(container, compose, o.draft.id) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Edit") }
                    Spacer(Modifier.width(8.dp))
                    FilledTonalButton(onClick = { container.sender.sendNow(o.draft.id) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Send now") }
                }
            }
        }
    }
}
