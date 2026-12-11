package com.grabsterstudios.materialx.ui.compose

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.util.lerp
import com.grabsterstudios.materialx.ui.common.GestureBackHandler
import coil3.compose.AsyncImage
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.model.Post
import com.grabsterstudios.materialx.model.Verification
import com.grabsterstudios.materialx.ui.nav.LocalNavigator
import com.grabsterstudios.materialx.ui.nav.PostKey
import com.grabsterstudios.materialx.ui.post.Avatar
import com.grabsterstudios.materialx.ui.post.QuoteCard
import com.grabsterstudios.materialx.ui.post.url
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** What the composer is for: a new post, a reply to [replyTo], or a quote of [quote]. */
data class ComposeRequest(val replyTo: Post? = null, val quote: Post? = null)

/**
 * The button the composer opens from, as it looks: window [bounds], [color] / [contentColor]
 * (null = the compose button's own), its [icon] and corner radius ([cornerPx], null = 16dp).
 * The panel starts as an exact copy of it, so the tap visibly turns into the composer.
 */
data class ComposeSource(
    val bounds: androidx.compose.ui.geometry.Rect,
    val color: androidx.compose.ui.graphics.Color? = null,
    val contentColor: androidx.compose.ui.graphics.Color? = null,
    val icon: androidx.compose.ui.graphics.vector.ImageVector = Icons.Filled.Edit,
    val cornerPx: Float? = null,
)

@Stable
class ComposeController {
    var request by mutableStateOf<ComposeRequest?>(null)
        private set

    /** The button the composer grows out of (and shrinks back into); null = low centre. */
    var source: ComposeSource? = null
        private set

    /** Opens out of [source], the button that was tapped (its bounds, colours and icon). */
    fun open(request: ComposeRequest = ComposeRequest(), source: ComposeSource? = null) {
        this.source = source
        this.request = request
    }

    /** Opens from the compose button's [bounds], so it morphs out of that shape. */
    fun openFrom(bounds: androidx.compose.ui.geometry.Rect?, request: ComposeRequest = ComposeRequest()) =
        open(request, bounds?.let { ComposeSource(it) })

    fun close() { request = null }

    /** Where the compose button is; the FAB and rail report it as they lay out. */
    var fabBounds: androidx.compose.ui.geometry.Rect? = null
    val fabCenter: Offset? get() = fabBounds?.center
}

val LocalCompose = staticCompositionLocalOf { ComposeController() }

/** Remembers this element's centre in the window, for [ComposeController.open]'s `from`. */
@Composable
fun Modifier.trackCenter(onCenter: (Offset) -> Unit): Modifier = onGloballyPositioned { onCenter(it.boundsInWindow().center) }

private data class Attachment(val uri: Uri, val mime: String, val alt: String = "")

/** One post of a thread being written. */
@Stable
private class Segment {
    var value by mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(""))
        private set
    val text: String get() = value.text
    /** Premium formatting over [text], and the formats applied to what's typed next. */
    var styles by mutableStateOf(listOf<com.grabsterstudios.materialx.model.TextStyleSpan>())
    var typing by mutableStateOf(setOf<Format>())

    fun edit(new: androidx.compose.ui.text.input.TextFieldValue) {
        val old = value.text
        var st = Formatting.shift(styles, old, new.text)
        val added = new.text.length - old.length
        if (added > 0 && typing.isNotEmpty() && new.selection.collapsed) {
            st = Formatting.applyTyping(st, new.selection.start - added, new.selection.start, typing)
        }
        styles = st
        value = new
    }

    /** The bold / italic button: over the selection, or for what's typed next. */
    fun toggle(f: Format) {
        val sel = value.selection
        if (sel.collapsed) typing = if (f in typing) typing - f else typing + f
        else styles = Formatting.toggle(styles, sel.min, sel.max, f)
    }

    fun isOn(f: Format): Boolean {
        val sel = value.selection
        return if (sel.collapsed) f in typing else Formatting.covers(styles, sel.min, sel.max, f)
    }
    val media: SnapshotStateList<Attachment> = mutableStateListOf()
    val focus = FocusRequester()
    val isEmpty get() = text.isBlank() && media.isEmpty()
}

/**
 * Writing a post, reply, quote or a whole thread, full screen (D32). The composer grows out of
 * the button that opened it and shrinks back into it; the keyboard only comes up once it has
 * arrived. Each post of a thread has its own media and character ring. Leaving with something
 * written asks first. Publishing continues in the background with progress in a snackbar.
 */
@Composable
fun ComposeSheet(controller: ComposeController) {
    val request = controller.request
    val motion = MaterialTheme.motionScheme
    // 0 = folded into its button, 1 = full screen. A container transform (D54): the panel starts
    // as an exact copy of the button that was tapped (bounds, corners, colour, icon) and grows to
    // the screen on the spatial spring. Inside it's a fade-through: the button's icon is gone in
    // the first quarter, then the composer, laid out full size and scaled to the panel's width,
    // fades in. Closing runs the same backwards into the button.
    val progress = remember { Animatable(0f) }
    // Predictive back: 0..1 while a back gesture is in progress.
    val back = com.grabsterstudios.materialx.ui.common.rememberGestureProgress()
    var present by remember { mutableStateOf(false) }
    var arrived by remember { mutableStateOf(false) }
    // The composer itself joins from the second frame: the first one only has to draw the
    // button copy, so the morph starts on time instead of after a long first frame.
    var contentOn by remember { mutableStateOf(false) }
    val closer = remember { arrayOfNulls<() -> Unit>(1) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(request) {
        if (request != null) {
            present = true
            back.snap(0f)
            launch { androidx.compose.runtime.withFrameNanos { }; contentOn = true }
            launch { snapshotFlow { progress.value >= 0.7f }.collect { if (it) arrived = true } }
            progress.animateTo(1f, motion.defaultSpatialSpec())
        } else if (present) {
            arrived = false
            progress.animateTo(0f, motion.defaultSpatialSpec())
            present = false
            contentOn = false
        }
    }
    // Back while open always lands here (never falls through and closes the app): with the
    // keyboard up it only puts the keyboard away, and the panel doesn't preview a close.
    @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
    val imeUp = androidx.compose.foundation.layout.WindowInsets.isImeVisible
    val imeNow by androidx.compose.runtime.rememberUpdatedState(imeUp)
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = LocalFocusManager.current
    GestureBackHandler(
        enabled = request != null,
        onProgress = { p -> if (!imeNow) back.follow(p) },
        onCancel = { back.animateTo(0f, motion.fastSpatialSpec()) },
        onBack = {
            if (imeNow) { focus.clearFocus(); keyboard?.hide(); back.snap(0f) }
            else closer[0]?.invoke() ?: controller.close()
        },
    )
    // Stay composed until the exit animation finishes.
    if (!present && request == null) return
    val shown = remember { arrayOfNulls<ComposeRequest>(1) }
    if (request != null) shown[0] = request
    val active = request ?: shown[0] ?: return

    val density = LocalDensity.current
    val window = LocalWindowInfo.current.containerSize
    val colors = MaterialTheme.colorScheme
    val fabCorner = with(density) { 16.dp.toPx() }
    val edge = with(density) { 24.dp.toPx() }
    val ink = com.grabsterstudios.materialx.designsystem.LocalBrandInk.current
    val source = controller.source
    val sourceColor = source?.color ?: ink?.fab ?: colors.primaryContainer
    val sourceContent = source?.contentColor ?: ink?.onFab ?: colors.onPrimaryContainer
    val full = Rect(0f, 0f, window.width.toFloat(), window.height.toFloat())
    val from = source?.bounds ?: Rect(Offset(full.center.x, full.height * 0.85f), 66f)
    val fromCorner = minOf(source?.cornerPx ?: fabCorner, from.minDimension / 2)
    // The panel's bounds at progress p: the button's at 0, the window's at 1.
    fun panel(p: Float) = Rect(
        lerp(from.left, full.left, p), lerp(from.top, full.top, p),
        lerp(from.right, full.right, p), lerp(from.bottom, full.bottom, p),
    )
    Box(
        Modifier.fillMaxSize().zIndex(10f).graphicsLayer {
            val p = progress.value.coerceIn(0f, 1f)
            val b = back.value
            val r = panel(p)
            val corner = lerp(fromCorner, 0f, p) + b * 2 * fabCorner
            shape = object : Shape {
                override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density) =
                    Outline.Rounded(RoundRect(r, CornerRadius(corner)))
            }
            clip = true
            // Following a back gesture: the panel shrinks a little and drifts toward the edge.
            val s = 1f - 0.1f * b
            scaleX = s; scaleY = s
            translationX = b * edge
        },
    ) {
        // Every per-frame value is read in draw/layer lambdas, so the morph never recomposes.
        val surface = colors.surface
        Box(Modifier.fillMaxSize().drawBehind {
            drawRect(lerp(sourceColor, surface, com.grabsterstudios.materialx.designsystem.Motion.window(progress.value, 0f, 0.6f)))
        })
        // The button's icon, centred in the panel, gone in the first quarter.
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                val p = progress.value.coerceIn(0f, 1f)
                alpha = 1f - com.grabsterstudios.materialx.designsystem.Motion.window(p, 0f, 0.25f)
                val r = panel(p)
                translationX = r.center.x - size.width / 2
                translationY = r.center.y - size.height / 2
            },
            contentAlignment = Alignment.Center,
        ) { Icon(source?.icon ?: Icons.Filled.Edit, null, tint = sourceContent) }
        // The composer: full-size layout scaled to the panel's width from its top-left corner (a
        // window cut out of the full screen showed whatever happened to sit under the button).
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                val p = progress.value.coerceIn(0f, 1f)
                alpha = com.grabsterstudios.materialx.designsystem.Motion.window(p, 0.25f, 0.7f)
                val r = panel(p)
                val s = if (full.width > 0f) r.width / full.width else 1f
                transformOrigin = TransformOrigin(0f, 0f)
                scaleX = s; scaleY = s
                translationX = r.left; translationY = r.top
            },
        ) {
            if (contentOn) ComposeContent(
                request = active,
                arrived = arrived,
                onClosed = { controller.close() },
                registerCloser = { closer[0] = it },
                onKeepOpen = { back.animateTo(0f, motion.fastSpatialSpec()) },
            )
        }
    }
}

@Composable
private fun ComposeContent(
    request: ComposeRequest, arrived: Boolean, onClosed: () -> Unit,
    registerCloser: (() -> Unit) -> Unit, onKeepOpen: () -> Unit,
) {
    val container = LocalAppContainer.current
    val nav = LocalNavigator.current
    val context = LocalContext.current
    val viewer by container.viewer.collectAsState()
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()

    val segments = remember(request) { mutableStateListOf(Segment()) }
    var current by remember(request) { mutableIntStateOf(0) }
    var confirmDiscard by remember { mutableStateOf(false) }
    var altFor by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    val list = rememberLazyListState()

    val premium = viewer?.verification?.let { it != Verification.None } == true
    val limit = if (premium) 25_000 else 280
    // Empty posts of a thread are simply left out.
    val canPost = segments.any { !it.isEmpty } && segments.all { it.isEmpty || weightedLength(it.text) <= limit }
    val countText by container.settings.composerCountText.collectAsState(true)

    // The keyboard waits for the composer to finish growing, so the panel always arrives first.
    LaunchedEffect(arrived) { if (arrived) runCatching { segments[current].focus.requestFocus() } }

    // Closing: keyboard down first, then the panel shrinks back to where it came from.
    fun close() {
        focusManager.clearFocus(); keyboard?.hide()
        scope.launch { delay(90); onClosed() }
    }
    fun dismiss() {
        if (segments.any { !it.isEmpty }) { onKeepOpen(); confirmDiscard = true } else close()
    }
    // Back (gesture or button) lands here through the sheet's predictive back handler.
    registerCloser { dismiss() }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(4)) { uris ->
        val media = segments.getOrNull(current)?.media ?: return@rememberLauncherForActivityResult
        uris.forEach { uri ->
            val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
            val isVideo = mime.startsWith("video") || mime == "image/gif"
            // X allows four photos, or a single video / GIF on its own.
            if (isVideo) { media.clear(); media.add(Attachment(uri, mime)) }
            else if (media.none { it.mime.startsWith("video") || it.mime == "image/gif" } && media.size < 4) media.add(Attachment(uri, mime))
        }
    }

    // Camera: the system camera writes straight into a file of ours, then it's attached like a pick.
    var cameraMenu by remember { mutableStateOf(false) }
    val pendingCapture = remember { arrayOfNulls<Pair<Uri, String>>(1) }
    fun captureTarget(ext: String): Uri {
        val dir = java.io.File(context.cacheDir, "camera").apply { mkdirs() }
        val file = java.io.File(dir, "capture-${System.currentTimeMillis()}.$ext")
        return androidx.core.content.FileProvider.getUriForFile(context, context.packageName + ".files", file)
    }
    fun attachCapture(ok: Boolean) {
        val (uri, mime) = pendingCapture[0] ?: return
        pendingCapture[0] = null
        if (!ok) return
        val media = segments.getOrNull(current)?.media ?: return
        if (mime.startsWith("video")) { media.clear(); media.add(Attachment(uri, mime)) }
        else if (media.none { it.mime.startsWith("video") || it.mime == "image/gif" } && media.size < 4) media.add(Attachment(uri, mime))
    }
    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { attachCapture(it) }
    val recordVideo = rememberLauncherForActivityResult(ActivityResultContracts.CaptureVideo()) { attachCapture(it) }

    fun send() {
        val parts = segments.filter { !it.isEmpty }.map { Triple(it.text.trim(), it.media.toList(), Formatting.forBody(it.styles, it.text)) }
        close()
        nav.showMessage(if (parts.size > 1) "Posting thread…" else if (parts[0].second.isEmpty()) "Posting…" else "Uploading…")
        // The app scope, so closing the composer or leaving the screen doesn't cancel the post.
        container.appScope.launch {
            var previous: String? = request.replyTo?.id
            var first: Post? = null
            parts.forEachIndexed { i, (body, attachments, styles) ->
                val result = runCatching {
                    if (parts.size > 1) nav.showMessage("Posting ${i + 1} of ${parts.size}…")
                    val ids = attachments.map { a ->
                        val bytes = MediaPrep.read(context, a.uri, a.mime)
                        val id = container.repo.uploadMedia(bytes.first, bytes.second)
                        if (a.alt.isNotBlank()) runCatching { container.repo.setAltText(id, a.alt.trim()) }
                        id
                    }
                    container.repo.createPost(
                        body, previous, if (i == 0) request.quote?.url() else null, ids, weightedLength(body) > 280,
                        styles = if (premium) styles else emptyList(),
                    )
                }
                val post = result.getOrElse { e ->
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    nav.showMessage(
                        if (parts.size > 1) "Post ${i + 1} of ${parts.size} couldn't be posted: ${e.message ?: "error"}"
                        else "Couldn't post: ${e.message ?: "something went wrong"}",
                    )
                    return@launch
                }
                container.createdPosts.tryEmit(post to previous)
                if (first == null) first = post
                previous = post?.id ?: return@forEachIndexed
            }
            nav.showMessage(
                when { parts.size > 1 -> "Thread posted"; request.replyTo != null -> "Reply posted"; request.quote != null -> "Quote posted"; else -> "Posted" },
                action = first?.let { p -> "View" to { nav.open(PostKey(p.id)) } },
            )
        }
    }

    Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { dismiss() }, shapes = IconButtonDefaults.shapes()) { Icon(Icons.Filled.Close, "Close") }
                Text(
                    when { segments.size > 1 -> "New thread"; request.replyTo != null -> "Reply"; request.quote != null -> "Quote"; else -> "New post" },
                    style = MaterialTheme.typography.titleLargeEmphasized, modifier = Modifier.weight(1f).padding(start = 4.dp),
                )
                Button(onClick = { send() }, enabled = canPost, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(if (segments.size > 1) "Post all" else if (request.replyTo != null) "Reply" else "Post")
                }
            }
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = list) {
                request.replyTo?.let { parent ->
                    item("parent") {
                        Column(Modifier.padding(horizontal = 16.dp)) {
                            Text(
                                "Replying to @${parent.author.handle}", style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 4.dp, bottom = 6.dp),
                            )
                            QuoteCard(parent)
                        }
                    }
                }
                itemsIndexed(segments, key = { _, s -> System.identityHashCode(s) }) { i, seg ->
                    SegmentEditor(
                        seg = seg, index = i, count = segments.size, viewer = viewer, limit = limit,
                        placeholder = when {
                            i > 0 -> "Add another post"
                            request.replyTo != null -> "Post your reply"
                            request.quote != null -> "Add a comment"
                            else -> "What's happening?"
                        },
                        onFocused = { current = i },
                        onRemove = {
                            segments.removeAt(i)
                            current = (i - 1).coerceAtLeast(0)
                            scope.launch { delay(50); runCatching { segments[current].focus.requestFocus() } }
                        },
                        onAlt = { m -> altFor = i to m },
                        modifier = Modifier.animateItem(),
                    )
                    if (i == 0) request.quote?.let { QuoteCard(it, Modifier.padding(start = 72.dp, end = 16.dp, top = 4.dp)) }
                }
                item("add") {
                    // Threads: another post continues from the last one, whether or not it has text yet.
                    FilledTonalButton(
                        onClick = {
                            segments.add(Segment()); current = segments.lastIndex
                            scope.launch { delay(60); list.animateScrollToItem(list.layoutInfo.totalItemsCount - 1); runCatching { segments[current].focus.requestFocus() } }
                        },
                        modifier = Modifier.padding(start = 68.dp, top = 4.dp, bottom = 24.dp).heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Filled.Add, null, Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("New thread")
                    }
                }
            }
            // Tools for the post being edited: media on the left, its character ring on the right.
            val seg = segments.getOrNull(current) ?: segments.last()
            Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                FilledTonalIconButton(
                    onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) },
                    enabled = seg.media.size < 4 && seg.media.none { it.mime.startsWith("video") || it.mime == "image/gif" },
                    shapes = IconButtonDefaults.shapes(),
                    modifier = Modifier.size(48.dp),
                ) { Icon(Icons.Outlined.Image, "Add photos or video") }
                Spacer(Modifier.width(8.dp))
                Box {
                    FilledTonalIconButton(
                        onClick = { cameraMenu = true },
                        enabled = seg.media.size < 4 && seg.media.none { it.mime.startsWith("video") || it.mime == "image/gif" },
                        shapes = IconButtonDefaults.shapes(),
                        modifier = Modifier.size(48.dp),
                    ) { Icon(Icons.Outlined.PhotoCamera, "Camera") }
                    androidx.compose.material3.DropdownMenu(cameraMenu, onDismissRequest = { cameraMenu = false }) {
                        androidx.compose.material3.DropdownMenuItem(
                            text = { Text("Take photo") },
                            leadingIcon = { Icon(Icons.Outlined.PhotoCamera, null) },
                            onClick = {
                                cameraMenu = false
                                val uri = captureTarget("jpg"); pendingCapture[0] = uri to "image/jpeg"
                                runCatching { takePhoto.launch(uri) }.onFailure { nav.showMessage("No camera app found") }
                            },
                        )
                        androidx.compose.material3.DropdownMenuItem(
                            text = { Text("Record video") },
                            leadingIcon = { Icon(Icons.Outlined.Videocam, null) },
                            enabled = seg.media.isEmpty(),
                            onClick = {
                                cameraMenu = false
                                val uri = captureTarget("mp4"); pendingCapture[0] = uri to "video/mp4"
                                runCatching { recordVideo.launch(uri) }.onFailure { nav.showMessage("No camera app found") }
                            },
                        )
                    }
                }
                // Bold / italic for Premium accounts (X only accepts formatting from them).
                if (premium) {
                    Spacer(Modifier.width(8.dp))
                    Format.entries.forEach { f ->
                        androidx.compose.material3.FilledTonalIconToggleButton(
                            checked = seg.isOn(f), onCheckedChange = { seg.toggle(f) },
                            shapes = IconButtonDefaults.toggleableShapes(),
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(
                                if (f == Format.Bold) Icons.Filled.FormatBold else Icons.Filled.FormatItalic,
                                if (f == Format.Bold) "Bold" else "Italic",
                            )
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                CharacterRing(weightedLength(seg.text), limit, countText)
            }
        }
    }

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text(if (segments.size > 1) "Discard this thread?" else "Discard this post?") },
            text = { Text("What you've written will be lost.") },
            confirmButton = { TextButton(onClick = { confirmDiscard = false; close() }) { Text("Discard") } },
            dismissButton = { TextButton(onClick = { confirmDiscard = false }) { Text("Keep editing") } },
        )
    }
    altFor?.let { (s, m) ->
        val media = segments.getOrNull(s)?.media
        var alt by remember(s, m) { mutableStateOf(media?.getOrNull(m)?.alt.orEmpty()) }
        AlertDialog(
            onDismissRequest = { altFor = null },
            title = { Text("Describe this image") },
            text = { OutlinedTextField(alt, { alt = it.take(1000) }, placeholder = { Text("Alt text helps people who can't see it") }, minLines = 3) },
            confirmButton = { TextButton(onClick = { media?.getOrNull(m)?.let { media[m] = it.copy(alt = alt) }; altFor = null }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { altFor = null }) { Text("Cancel") } },
        )
    }
}

/** One post of the thread: avatar and a connector to the next post, the text, and its media. */
@Composable
private fun SegmentEditor(
    seg: Segment, index: Int, count: Int, viewer: com.grabsterstudios.materialx.model.User?, limit: Int,
    placeholder: String, onFocused: () -> Unit, onRemove: () -> Unit, onAlt: (Int) -> Unit, modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val line = scheme.outlineVariant
    Row(
        modifier.fillMaxWidth()
            // The thread line runs from this avatar down to the next post's.
            .drawBehind {
                if (index < count - 1) {
                    val x = (16 + 20).dp.toPx()
                    drawLine(line, Offset(x, (12 + 40 + 6).dp.toPx()), Offset(x, size.height + 6.dp.toPx()), 2.dp.toPx(), StrokeCap.Round)
                }
            }
            .padding(start = 16.dp, end = 12.dp, top = 12.dp),
    ) {
        viewer?.let { Avatar(it, 40.dp, clickable = false) } ?: Box(Modifier.size(40.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Box(Modifier.fillMaxWidth().heightIn(min = 72.dp)) {
                if (seg.text.isEmpty()) {
                    Text(placeholder, style = MaterialTheme.typography.headlineSmall, color = scheme.onSurfaceVariant)
                }
                BasicTextField(
                    value = seg.value, onValueChange = { seg.edit(it) },
                    visualTransformation = Formatting.visual(seg.styles),
                    textStyle = MaterialTheme.typography.headlineSmall.merge(TextStyle(color = scheme.onSurface)),
                    cursorBrush = SolidColor(scheme.primary),
                    modifier = Modifier.fillMaxWidth().focusRequester(seg.focus).onFocusChanged { if (it.isFocused) onFocused() },
                )
            }
            if (seg.media.isNotEmpty()) {
                LazyRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(seg.media, key = { _, a -> a.uri.toString() }) { m, a ->
                        Box(Modifier.size(132.dp).clip(RoundedCornerShape(20.dp)).background(scheme.surfaceContainerHighest)) {
                            AsyncImage(a.uri, a.alt.ifBlank { null }, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                            if (a.mime.startsWith("video")) {
                                Icon(
                                    Icons.Filled.PlayArrow, "Video", tint = scheme.onPrimaryContainer,
                                    modifier = Modifier.align(Alignment.Center).size(44.dp).background(scheme.primaryContainer, androidx.compose.foundation.shape.CircleShape).padding(8.dp),
                                )
                            }
                            FilledTonalIconButton(
                                onClick = { seg.media.removeAt(m) }, modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(36.dp),
                            ) { Icon(Icons.Filled.Close, "Remove", Modifier.size(18.dp)) }
                            if (!a.mime.startsWith("video")) {
                                Surface(
                                    onClick = { onAlt(m) }, shape = RoundedCornerShape(10.dp),
                                    color = if (a.alt.isBlank()) scheme.surfaceContainerHighest else scheme.primaryContainer,
                                    modifier = Modifier.align(Alignment.BottomStart).padding(6.dp),
                                ) { Text("ALT", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) }
                            }
                        }
                    }
                }
            }
            if (count > 1 && weightedLength(seg.text) > limit) {
                Text("Too long by ${weightedLength(seg.text) - limit}", color = scheme.error, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 4.dp))
            }
        }
        if (index > 0) {
            IconButton(onClick = onRemove, shapes = IconButtonDefaults.shapes()) { Icon(Icons.Filled.Close, "Remove this post") }
        }
    }
}

/**
 * Remaining characters as a ring that fills up, turns amber near the end and red when over.
 * With [showText] (a setting, on by default) the count left sits beside it.
 */
@Composable
private fun CharacterRing(used: Int, limit: Int, showText: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val fraction by animateFloatAsState((used.toFloat() / limit).coerceIn(0f, 1f), MaterialTheme.motionScheme.fastSpatialSpec(), label = "ring")
    val left = limit - used
    val color = when { left < 0 -> scheme.error; left <= 20 -> scheme.tertiary; else -> scheme.primary }
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (showText) {
            Text(
                java.text.NumberFormat.getIntegerInstance().format(left),
                color = if (left <= 20) color else scheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(end = 8.dp).semantics { contentDescription = "$left characters left" },
            )
        }
        Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(progress = { fraction }, color = color, trackColor = scheme.surfaceContainerHighest, strokeWidth = 3.dp, modifier = Modifier.size(28.dp))
        }
    }
}

/**
 * X's counting: links count as 23, and characters outside the Latin/basic punctuation ranges
 * (CJK, most emoji) count double.
 */
fun weightedLength(text: String): Int {
    val url = Regex("""https?://\S+""")
    var total = url.findAll(text).count() * 23
    val rest = url.replace(text, "")
    var i = 0
    while (i < rest.length) {
        val cp = rest.codePointAt(i)
        total += if (cp in 0..4351 || cp in 8192..8205 || cp in 8208..8223 || cp in 8242..8247) 1 else 2
        i += Character.charCount(cp)
    }
    return total
}
