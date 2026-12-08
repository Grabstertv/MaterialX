package com.grabsterstudios.materialx.ui.compose

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.model.Post
import com.grabsterstudios.materialx.model.Verification
import com.grabsterstudios.materialx.ui.nav.LocalNavigator
import com.grabsterstudios.materialx.ui.nav.PostKey
import com.grabsterstudios.materialx.ui.post.Avatar
import com.grabsterstudios.materialx.ui.post.QuoteCard
import com.grabsterstudios.materialx.ui.post.url
import kotlinx.coroutines.launch

/** What the compose sheet is for: a new post, a reply to [replyTo], or a quote of [quote]. */
data class ComposeRequest(val replyTo: Post? = null, val quote: Post? = null)

@Stable
class ComposeController {
    var request by mutableStateOf<ComposeRequest?>(null)
        private set

    fun open(request: ComposeRequest = ComposeRequest()) { this.request = request }
    fun close() { request = null }
}

val LocalCompose = staticCompositionLocalOf { ComposeController() }

private data class Attachment(val uri: Uri, val mime: String, var alt: String = "")

/**
 * Writing a post, reply or quote, as a full-height sheet over whatever you were reading. The
 * character ring follows X's weighting; up to four photos or one video/GIF, each with alt text.
 * Leaving with unsent text asks first. Publishing continues in the background, so the sheet
 * closes at once and a snackbar reports the result.
 */
@Composable
fun ComposeSheet(controller: ComposeController) {
    val request = controller.request ?: return
    val container = LocalAppContainer.current
    val nav = LocalNavigator.current
    val context = LocalContext.current
    val viewer by container.viewer.collectAsState()
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    var text by remember(request) { mutableStateOf("") }
    val media = remember(request) { mutableStateListOf<Attachment>() }
    var confirmDiscard by remember { mutableStateOf(false) }
    var altFor by remember { mutableStateOf<Int?>(null) }
    val focus = remember { FocusRequester() }

    val premium = viewer?.verification?.let { it != Verification.None } == true
    val limit = if (premium) 25_000 else 280
    val used = weightedLength(text)
    val over = used > limit
    val canPost = (text.isNotBlank() || media.isNotEmpty()) && !over

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(4)) { uris ->
        uris.forEach { uri ->
            val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
            val isVideo = mime.startsWith("video") || mime == "image/gif"
            // X allows four photos, or a single video / GIF on its own.
            if (isVideo) { media.clear(); media.add(Attachment(uri, mime)) }
            else if (media.none { it.mime.startsWith("video") || it.mime == "image/gif" } && media.size < 4) media.add(Attachment(uri, mime))
        }
    }

    fun dismiss() {
        if (text.isNotBlank() || media.isNotEmpty()) confirmDiscard = true
        else scope.launch { sheet.hide() }.invokeOnCompletion { controller.close() }
    }

    fun send() {
        val body = text.trim()
        val attachments = media.toList()
        val long = weightedLength(body) > 280
        scope.launch { sheet.hide() }.invokeOnCompletion { controller.close() }
        nav.showMessage(if (attachments.isEmpty()) "Posting…" else "Uploading ${attachments.size} item${if (attachments.size > 1) "s" else ""}…")
        // The app scope, so closing the sheet or leaving the screen doesn't cancel the post.
        container.appScope.launch {
            runCatching {
                val ids = attachments.map { a ->
                    val bytes = MediaPrep.read(context, a.uri, a.mime)
                    val id = container.repo.uploadMedia(bytes.first, bytes.second)
                    if (a.alt.isNotBlank()) runCatching { container.repo.setAltText(id, a.alt.trim()) }
                    id
                }
                container.repo.createPost(body, request.replyTo?.id, request.quote?.let { it.url() }, ids, long)
            }.onSuccess { post ->
                container.createdPosts.tryEmit(post to request.replyTo?.id)
                nav.showMessage(
                    when { request.replyTo != null -> "Reply posted"; request.quote != null -> "Quote posted"; else -> "Posted" },
                    action = post?.let { p -> "View" to { nav.open(PostKey(p.id)) } },
                )
            }.onFailure { e ->
                if (e is kotlinx.coroutines.CancellationException) throw e
                nav.showMessage("Couldn't post: ${e.message ?: "something went wrong"}")
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = { dismiss() },
        sheetState = sheet,
        sheetGesturesEnabled = text.isBlank() && media.isEmpty(),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(Modifier.fillMaxWidth().imePadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { dismiss() }, shapes = IconButtonDefaults.shapes()) { Icon(Icons.Filled.Close, "Close") }
                Text(
                    when { request.replyTo != null -> "Reply"; request.quote != null -> "Quote"; else -> "New post" },
                    style = MaterialTheme.typography.titleLargeEmphasized, modifier = Modifier.weight(1f).padding(start = 4.dp),
                )
                Button(onClick = { send() }, enabled = canPost, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(if (request.replyTo != null) "Reply" else "Post")
                }
            }
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
                request.replyTo?.let { parent ->
                    Text(
                        "Replying to @${parent.author.handle}", style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp, bottom = 6.dp),
                    )
                    QuoteCard(parent)
                }
                Row(Modifier.padding(top = 12.dp)) {
                    viewer?.let { Avatar(it, 44.dp, clickable = false) }
                    Spacer(Modifier.width(12.dp))
                    Box(Modifier.weight(1f).heightIn(min = 120.dp)) {
                        if (text.isEmpty()) {
                            Text(
                                if (request.replyTo != null) "Post your reply" else if (request.quote != null) "Add a comment" else "What's happening?",
                                style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        BasicTextField(
                            value = text, onValueChange = { text = it },
                            textStyle = MaterialTheme.typography.headlineSmall.merge(TextStyle(color = MaterialTheme.colorScheme.onSurface)),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier.fillMaxWidth().focusRequester(focus),
                        )
                    }
                }
                if (media.isNotEmpty()) {
                    LazyRow(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(media, key = { _, a -> a.uri.toString() }) { i, a ->
                            Box(Modifier.size(132.dp).clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
                                AsyncImage(a.uri, a.alt.ifBlank { null }, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSizeCompat())
                                FilledTonalIconButton(
                                    onClick = { media.removeAt(i) }, modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(36.dp),
                                ) { Icon(Icons.Filled.Close, "Remove", Modifier.size(18.dp)) }
                                if (!a.mime.startsWith("video")) {
                                    Surface(
                                        onClick = { altFor = i }, shape = RoundedCornerShape(10.dp),
                                        color = if (a.alt.isBlank()) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier.align(Alignment.BottomStart).padding(6.dp),
                                    ) { Text("ALT", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) }
                                }
                            }
                        }
                    }
                }
                request.quote?.let { QuoteCard(it, Modifier.padding(top = 12.dp)) }
                Spacer(Modifier.height(16.dp))
            }
            // Tools: add media on the left, the character ring on the right.
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                FilledTonalIconButton(
                    onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) },
                    enabled = media.size < 4 && media.none { it.mime.startsWith("video") || it.mime == "image/gif" },
                    shapes = IconButtonDefaults.shapes(),
                    modifier = Modifier.size(48.dp),
                ) { Icon(Icons.Outlined.Image, "Add photos or video") }
                Spacer(Modifier.weight(1f))
                CharacterRing(used, limit)
            }
        }
    }

    LaunchedEffect(request) { runCatching { focus.requestFocus() } }

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text("Discard this post?") },
            text = { Text("What you've written will be lost.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDiscard = false
                    scope.launch { sheet.hide() }.invokeOnCompletion { controller.close() }
                }) { Text("Discard") }
            },
            dismissButton = { TextButton(onClick = { confirmDiscard = false }) { Text("Keep editing") } },
        )
    }
    altFor?.let { i ->
        var alt by remember(i) { mutableStateOf(media.getOrNull(i)?.alt.orEmpty()) }
        AlertDialog(
            onDismissRequest = { altFor = null },
            title = { Text("Describe this image") },
            text = {
                OutlinedTextField(alt, { alt = it.take(1000) }, placeholder = { Text("Alt text helps people who can't see it") }, minLines = 3)
            },
            confirmButton = { TextButton(onClick = { media.getOrNull(i)?.let { media[i] = it.copy(alt = alt) }; altFor = null }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { altFor = null }) { Text("Cancel") } },
        )
    }
}

/** Remaining characters as a ring that fills up, turns amber near the end and red when over. */
@Composable
private fun CharacterRing(used: Int, limit: Int) {
    val scheme = MaterialTheme.colorScheme
    val fraction by animateFloatAsState((used.toFloat() / limit).coerceIn(0f, 1f), MaterialTheme.motionScheme.fastSpatialSpec(), label = "ring")
    val left = limit - used
    val color = when { left < 0 -> scheme.error; left <= 20 -> scheme.tertiary; else -> scheme.primary }
    Row(verticalAlignment = Alignment.CenterVertically) {
        AnimatedVisibility(left <= 20) {
            Text(left.toString(), color = color, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(end = 8.dp))
        }
        Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(progress = { fraction }, color = color, trackColor = scheme.surfaceContainerHighest, strokeWidth = 3.dp, modifier = Modifier.size(28.dp))
        }
    }
}

private fun Modifier.matchParentSizeCompat() = this.then(Modifier.fillMaxWidth().height(132.dp))

/**
 * X's counting: links count as 23, and characters outside the Latin/basic punctuation ranges
 * (CJK, most emoji) count double.
 */
fun weightedLength(text: String): Int {
    val url = Regex("""https?://\S+""")
    var total = 0
    var rest = text
    url.findAll(text).forEach { total += 23 }
    rest = url.replace(rest, "")
    var i = 0
    while (i < rest.length) {
        val cp = rest.codePointAt(i)
        total += if (cp in 0..4351 || cp in 8192..8205 || cp in 8208..8223 || cp in 8242..8247) 1 else 2
        i += Character.charCount(cp)
    }
    return total
}
