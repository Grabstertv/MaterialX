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
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.content.contentReceiver
import androidx.compose.foundation.content.consume
import androidx.compose.foundation.content.hasMediaType
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.ui.draganddrop.mimeTypes
import androidx.compose.ui.draganddrop.toAndroidDragEvent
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
import androidx.compose.ui.layout.onSizeChanged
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
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.debounce
import androidx.compose.foundation.layout.ime

/**
 * What the composer is for: a new post, a reply to [replyTo], or a quote of [quote]; [draft]: a
 * saved draft being picked up again (its reply and quote come with it when the posts can't be shown).
 */
data class ComposeRequest(
    val replyTo: Post? = null,
    val quote: Post? = null,
    val draft: com.grabsterstudios.materialx.data.drafts.Draft? = null,
)

/**
 * The button the composer opens from, as it looks: the window [bounds] of what you see of it,
 * [color] / [contentColor] (null = the compose button's own), its [icon] and corner radius
 * ([cornerPx], null = 16dp). The panel starts as an exact copy of it, so the tap visibly turns
 * into the composer. [snapshot]: the button as drawn (recorded live, over [snapshotBounds], its
 * whole node incl. touch padding), shown instead of the bare icon: count and all.
 */
data class ComposeSource(
    val bounds: androidx.compose.ui.geometry.Rect,
    val color: androidx.compose.ui.graphics.Color? = null,
    val contentColor: androidx.compose.ui.graphics.Color? = null,
    val icon: androidx.compose.ui.graphics.vector.ImageVector = Icons.Filled.Edit,
    val cornerPx: Float? = null,
    val snapshot: androidx.compose.ui.graphics.layer.GraphicsLayer? = null,
    val snapshotBounds: androidx.compose.ui.geometry.Rect? = null,
    /** The button's current [bounds], read every frame while the composer opens and closes. */
    val live: (() -> androidx.compose.ui.geometry.Rect?)? = null,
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

    /** Switches what's being written (a draft picked from the list) without closing. */
    fun replace(request: ComposeRequest) { this.request = request }

    fun close() { request = null }

    /** Where the compose button is; the FAB and rail report it as they lay out. */
    var fabBounds: androidx.compose.ui.geometry.Rect? = null
    val fabCenter: Offset? get() = fabBounds?.center
}

val LocalCompose = staticCompositionLocalOf { ComposeController() }

/** Remembers this element's centre in the window, for [ComposeController.open]'s `from`. */
@Composable
fun Modifier.trackCenter(onCenter: (Offset) -> Unit): Modifier = onGloballyPositioned { onCenter(it.boundsInWindow().center) }

/**
 * One post of a thread being written. [appearing]: added to a thread, so it grows in; [shown]
 * also drives it growing away when removed (it leaves the list once that has finished).
 */
@Stable
private class Segment(appearing: Boolean = false, initial: com.grabsterstudios.materialx.data.drafts.DraftSegment? = null) {
    val shown = MutableTransitionState(!appearing).apply { targetState = true }
    val removing get() = !shown.targetState
    /**
     * The text, in a state-based field: it takes photos, videos and GIFs from the keyboard and the
     * clipboard (the older value-based field turned them away).
     */
    val state = androidx.compose.foundation.text.input.TextFieldState(initial?.text.orEmpty())
    val text: String get() = state.text.toString()
    val value: androidx.compose.ui.text.input.TextFieldValue
        get() = androidx.compose.ui.text.input.TextFieldValue(state.text.toString(), state.selection)
    /** Premium formatting over [text], and the formats applied to what's typed next. */
    var styles by mutableStateOf(initial?.styles.orEmpty())
    var typing by mutableStateOf(setOf<Format>())

    /** Typing: formatting moves with the text, and what's typed takes the formats switched on. */
    val input = androidx.compose.foundation.text.input.InputTransformation {
        val old = originalText.toString()
        val new = asCharSequence().toString()
        var st = Formatting.shift(styles, old, new)
        val added = new.length - old.length
        if (added > 0 && typing.isNotEmpty() && selection.collapsed) {
            st = Formatting.applyTyping(st, selection.start - added, selection.start, typing)
        }
        styles = st
    }

    /** A change made by the app (a suggestion picked): formatting moves with it too. */
    fun set(new: androidx.compose.ui.text.input.TextFieldValue) {
        styles = Formatting.shift(styles, text, new.text)
        state.edit { replace(0, length, new.text); selection = new.selection }
    }

    /** The bold / italic button: over the selection, or for what's typed next. */
    fun toggle(f: Format) {
        val sel = state.selection
        if (sel.collapsed) typing = if (f in typing) typing - f else typing + f
        else styles = Formatting.toggle(styles, sel.min, sel.max, f)
    }

    fun isOn(f: Format): Boolean {
        val sel = state.selection
        return if (sel.collapsed) f in typing else Formatting.covers(styles, sel.min, sel.max, f)
    }
    val media: SnapshotStateList<Attachment> = mutableStateListOf<Attachment>().apply {
        initial?.media?.forEach { add(Attachment(Uri.fromFile(java.io.File(it.path)), it.mime, it.alt)) }
    }
    val focus = FocusRequester()
    val isEmpty get() = removing || (text.isBlank() && media.isEmpty())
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
            // The composer joins on the second frame (its first composition is long); the morph
            // starts on the first, on a clock that can't skip ahead (see morphTo).
            launch { androidx.compose.runtime.withFrameNanos { }; contentOn = true }
            morphTo(progress, 1f, CONTAINER_OPEN_MS)
            // Only now the keyboard: rising earlier squeezed the composer while it was still growing.
            arrived = true
        } else if (present) {
            arrived = false
            morphTo(progress, 0f, CONTAINER_CLOSE_MS)
            back.snap(0f)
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
    val captured = source?.bounds ?: Rect(Offset(full.center.x, full.height * 0.85f), 66f)
    // Where the button is now (read every frame): the post can move while the composer is open
    // (live counts resize the pill, the feed shifts), and closing lands on the button, not on
    // where it was. Off screen: its last known spot.
    val lastSeen = remember(source) { arrayOf(captured) }
    fun from(): Rect = source?.live?.invoke()?.takeIf { it.width > 0f && it.height > 0f }?.also { lastSeen[0] = it } ?: lastSeen[0]
    val fromCorner = minOf(source?.cornerPx ?: fabCorner, captured.minDimension / 2)
    // The panel's bounds at progress p: the button's at 0, the window's at 1.
    fun panel(p: Float): Rect {
        val from = from()
        return Rect(
            lerp(from.left, full.left, p), lerp(from.top, full.top, p),
            lerp(from.right, full.right, p), lerp(from.bottom, full.bottom, p),
        )
    }
    Box(
        Modifier.fillMaxSize().zIndex(10f).graphicsLayer {
            val p = progress.value.coerceIn(0f, 1f)
            // A released back gesture's shrink and drift fade out as the panel folds, so it lands
            // exactly on the button (kept at full strength, the copy ended up beside it).
            val b = back.value * p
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
            drawRect(lerp(sourceColor, surface, com.grabsterstudios.materialx.designsystem.Motion.window(progress.value, 0f, 0.5f)))
        })
        val shot = source?.snapshot
        val shotAt = source?.snapshotBounds
        if (shot != null && shotAt != null && captured.width > 0f && captured.height > 0f) {
            // Where the recorded node sits relative to the pill (its touch padding).
            val pad = Offset(shotAt.left - captured.left, shotAt.top - captured.top)
            // The button itself (recorded as it's drawn: icon, count, colour) at its own size,
            // riding the centre of the growing panel and gone in the first sixth; closing, it comes
            // back as the panel lands on it. (Stretched with the panel it smeared.)
            Box(
                Modifier.fillMaxSize()
                    .graphicsLayer { alpha = 1f - com.grabsterstudios.materialx.designsystem.Motion.window(progress.value.coerceIn(0f, 1f), 0f, 0.16f) }
                    .drawBehind {
                        if (shot.isReleased) return@drawBehind
                        val r = panel(progress.value.coerceIn(0f, 1f))
                        val from = from()
                        translate(r.center.x - from.width / 2 + pad.x, r.center.y - from.height / 2 + pad.y) {
                            drawLayer(shot)
                        }
                    },
            )
        } else Box(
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
                alpha = com.grabsterstudios.materialx.designsystem.Motion.window(p, 0.3f, 0.8f)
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

    val segments = remember(request) {
        val saved = request.draft?.segments?.takeIf { it.isNotEmpty() }
        if (saved == null) mutableStateListOf(Segment()) else mutableStateListOf(*saved.map { Segment(initial = it) }.toTypedArray())
    }
    var current by remember(request) { mutableIntStateOf(0) }
    var confirmDiscard by remember { mutableStateOf(false) }
    var confirmPublic by remember { mutableStateOf(false) }

    // Drafts (D61): what's written is saved on the phone as you type, so nothing is lost if the
    // app closes; closing asks whether to keep it. Picked media is copied in once (the picker's
    // permission lapses), then reused.
    val store = container.drafts
    val draftId = remember(request) { request.draft?.id ?: java.util.UUID.randomUUID().toString() }
    val created = remember(request) { request.draft?.created ?: System.currentTimeMillis() }
    val kept = remember(request) { java.util.concurrent.ConcurrentHashMap<Uri, String>() }
    // Set once the post is handed to the sender: no auto-save may overwrite it after that.
    val handedOff = remember(request) { java.util.concurrent.atomic.AtomicBoolean(false) }
    var draftNotice by remember { mutableStateOf(false) }
    val noticeShown by container.settings.draftsNoticeShown.collectAsState(true)
    class Part(val text: String, val styles: List<com.grabsterstudios.materialx.model.TextStyleSpan>, val media: List<Attachment>)
    fun parts() = segments.filter { !it.removing }.map { Part(it.text, it.styles, it.media.toList()) }
    fun keepMedia(a: Attachment): com.grabsterstudios.materialx.data.drafts.DraftMedia? {
        val path = kept[a.uri] ?: run {
            val p = a.uri.path
            if (a.uri.scheme == "file" && p != null && store.owns(p)) p
            else runCatching {
                context.contentResolver.openInputStream(a.uri)!!.use { store.keep(it, mediaExtension(a.mime)) }.path
            }.getOrNull()
        }?.also { kept[a.uri] = it } ?: return null
        return com.grabsterstudios.materialx.data.drafts.DraftMedia(path, a.mime, a.alt)
    }
    // Off the main thread: copies media in.
    fun buildDraft(parts: List<Part>) = com.grabsterstudios.materialx.data.drafts.Draft(
        id = draftId, created = created, updated = System.currentTimeMillis(),
        replyToId = request.replyTo?.id ?: request.draft?.replyToId,
        replyToHandle = request.replyTo?.author?.handle ?: request.draft?.replyToHandle,
        quoteId = request.quote?.id ?: request.draft?.quoteId,
        quoteUrl = request.quote?.url() ?: request.draft?.quoteUrl,
        segments = parts.map { p -> com.grabsterstudios.materialx.data.drafts.DraftSegment(p.text, p.styles, p.media.mapNotNull(::keepMedia)) },
        failure = request.draft?.failure,
    )
    suspend fun saveDraft(parts: List<Part>) {
        val saved = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            if (handedOff.get()) return@withContext false
            val d = buildDraft(parts)
            if (handedOff.get()) return@withContext false
            if (d.isEmpty) { if (store[draftId] != null) store.delete(draftId); false } else { store.save(d); true }
        }
        // The first time: say where drafts live.
        if (saved && !noticeShown && !draftNotice) {
            draftNotice = true
            container.settings.setDraftsNoticeShown()
        }
    }
    @OptIn(kotlinx.coroutines.FlowPreview::class)
    LaunchedEffect(request) {
        snapshotFlow { parts().map { Triple(it.text, it.styles, it.media) } }
            .drop(1)
            .debounce(600)
            .collect { saveDraft(parts()) }
    }
    var altFor by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    val list = rememberLazyListState()

    val premium = viewer?.verification?.let { it != Verification.None } == true
    val limit = if (premium) 25_000 else 280
    // Empty posts of a thread are simply left out.
    val canPost = segments.any { !it.isEmpty } && segments.all { it.isEmpty || weightedLength(it.text) <= limit }
    val countText by container.settings.composerCountText.collectAsState(true)

    // The keyboard waits for the composer to finish growing, so the panel always arrives first.
    LaunchedEffect(arrived) { if (arrived) runCatching { segments[current].focus.requestFocus() } }

    // Closing: the keyboard all the way down first, then the panel shrinks back to where it came
    // from (shrinking while it was still sliding away left it over the feed afterwards).
    val density = LocalDensity.current
    val imeHeight = androidx.compose.foundation.layout.WindowInsets.ime.getBottom(density)
    val imeNow by androidx.compose.runtime.rememberUpdatedState(imeHeight)
    fun close() {
        focusManager.clearFocus(); keyboard?.hide()
        scope.launch {
            kotlinx.coroutines.withTimeoutOrNull(500) { snapshotFlow { imeNow }.first { it == 0 } }
            onClosed()
        }
    }
    var showDrafts by remember(request) { mutableStateOf(false) }
    fun dismiss() {
        // Back from the drafts list returns to writing.
        if (showDrafts) { onKeepOpen(); showDrafts = false; return }
        if (segments.any { !it.isEmpty }) { onKeepOpen(); confirmDiscard = true } else {
            // Emptied out: an earlier save of it goes too.
            if (store[draftId] != null) container.appScope.launch(kotlinx.coroutines.Dispatchers.IO) { store.delete(draftId) }
            close()
        }
    }
    /** Closes, keeping what's written as a draft (saved right away, not after the pause). */
    fun closeKeeping() {
        val p = parts()
        close()
        container.appScope.launch { saveDraft(p) }
    }
    fun discard() {
        handedOff.set(true)
        close()
        container.appScope.launch(kotlinx.coroutines.Dispatchers.IO) { store.delete(draftId) }
    }
    // Back (gesture or button) lands here through the sheet's predictive back handler.
    registerCloser { dismiss() }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(4)) { uris ->
        val media = segments.getOrNull(current)?.media ?: return@rememberLauncherForActivityResult
        // Any mix of photos, videos and GIFs, up to four per post (X's limit); say so if some didn't fit.
        val left = uris.count { uri -> !media.attach(Attachment(uri, context.contentResolver.getType(uri) ?: "image/jpeg")) }
        if (left > 0) nav.showMessage("A post can have up to 4 photos, videos or GIFs")
    }

    // Media from other apps: pasted, dropped on the composer, or sent by the keyboard. It's copied
    // in first (the other app's permission can lapse before the post is sent), then attached to
    // the post being edited.
    fun receive(items: List<Pair<Uri, String>>) {
        val media = segments.getOrNull(current)?.media ?: return
        scope.launch {
            var added = 0
            items.filter { isPostMedia(it.second) }.forEach { (uri, mime) ->
                val local = importShared(context, uri, mime) ?: return@forEach
                if (media.attach(Attachment(local, mime))) added++
            }
            if (added == 0 && items.isNotEmpty()) nav.showMessage("A post can have up to 4 photos, videos or GIFs")
        }
    }
    // A copied photo or video: offered as a Paste button while it's on the clipboard. Only the
    // clipboard's description is read until it's tapped, so Android shows no "pasted" notice.
    val clipboard = remember { context.getSystemService(android.content.ClipboardManager::class.java) }
    var clipMedia by remember { mutableStateOf(false) }
    fun checkClip() {
        clipMedia = runCatching {
            val d = clipboard?.primaryClipDescription ?: return@runCatching false
            (0 until d.mimeTypeCount).any { isPostMedia(d.getMimeType(it)) }
        }.getOrDefault(false)
    }
    androidx.compose.runtime.DisposableEffect(clipboard) {
        checkClip()
        val listener = android.content.ClipboardManager.OnPrimaryClipChangedListener { checkClip() }
        clipboard?.addPrimaryClipChangedListener(listener)
        onDispose { clipboard?.removePrimaryClipChangedListener(listener) }
    }
    fun pasteClip() {
        val clip = runCatching { clipboard?.primaryClip }.getOrNull() ?: return
        receive((0 until clip.itemCount).mapNotNull { i ->
            clip.getItemAt(i).uri?.let { it to (context.contentResolver.getType(it) ?: clip.description.getMimeType(0)) }
        })
    }
    val activity = context as? android.app.Activity
    val dropTarget = remember {
        object : androidx.compose.ui.draganddrop.DragAndDropTarget {
            override fun onDrop(event: androidx.compose.ui.draganddrop.DragAndDropEvent): Boolean {
                val drag = event.toAndroidDragEvent()
                activity?.requestDragAndDropPermissions(drag)
                val clip = drag.clipData ?: return false
                receive((0 until clip.itemCount).mapNotNull { i ->
                    clip.getItemAt(i).uri?.let { it to (context.contentResolver.getType(it) ?: clip.description.getMimeType(0)) }
                })
                return true
            }
        }
    }

    // Suggestions for the @mention or #hashtag being typed, asked of X once typing pauses.
    val token = segments.getOrNull(current)?.let { ComposerText.activeToken(it.value) }
    var suggestions by remember { mutableStateOf<com.grabsterstudios.materialx.network.Typeahead?>(null) }
    // What the app has already seen shows at once (people and hashtags from posts on screen; X
    // no longer suggests hashtags); X's own people suggestions join first once typing pauses.
    LaunchedEffect(token?.text) {
        val t = token ?: run { suggestions = null; return@LaunchedEffect }
        val cache = com.grabsterstudios.materialx.ui.post.PostCache
        val local = com.grabsterstudios.materialx.network.Typeahead(
            if (t.sigil == '@') cache.users(t.query) else emptyList(),
            if (t.sigil == '#') cache.hashtags(t.text) else emptyList(),
        )
        suggestions = local
        delay(220)
        runCatching { container.repo.typeahead(t.text) }.onSuccess { remote ->
            suggestions = com.grabsterstudios.materialx.network.Typeahead(
                (remote.users + local.users).distinctBy { it.handle.lowercase() },
                (remote.hashtags + local.hashtags).distinctBy { it.lowercase() },
            )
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
        segments.getOrNull(current)?.media?.attach(Attachment(uri, mime))
    }
    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { attachCapture(it) }
    val recordVideo = rememberLauncherForActivityResult(ActivityResultContracts.CaptureVideo()) { attachCapture(it) }

    val askPublic by container.settings.confirmPublic.collectAsState(false)
    // Posting: handed to the sender, which waits out the undo window, uploads and posts in the
    // background with progress on screen (D61), and keeps it as a draft if anything fails.
    fun send(confirmed: Boolean = false) {
        if (askPublic && !confirmed) { onKeepOpen(); confirmPublic = true; return }
        val p = parts().filter { it.text.isNotBlank() || it.media.isNotEmpty() }
        if (p.isEmpty()) return
        handedOff.set(true)
        close()
        container.appScope.launch {
            val draft = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { buildDraft(p) }
            container.sender.enqueue(draft)
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxSize().dragAndDropTarget(
            shouldStartDragAndDrop = { e -> e.mimeTypes().any { isPostMedia(it) } },
            target = dropTarget,
        ),
    ) {
        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { dismiss() }, shapes = IconButtonDefaults.shapes()) { Icon(Icons.Filled.Close, "Close") }
                val replying = request.replyTo != null || request.draft?.replyToId != null
                Text(
                    when { segments.size > 1 -> "New thread"; replying -> "Reply"; request.quote != null -> "Quote"; else -> "New post" },
                    style = MaterialTheme.typography.titleLargeEmphasized, modifier = Modifier.weight(1f).padding(start = 4.dp),
                )
                // The other drafts, one tap away (this one is kept on the way out).
                val allDrafts by store.drafts.collectAsState()
                val others = allDrafts.count { it.id != draftId && !it.sending }
                if (others > 0) {
                    TextButton(
                        onClick = { focusManager.clearFocus(); keyboard?.hide(); showDrafts = true },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text("Drafts ($others)") }
                    Spacer(Modifier.width(4.dp))
                }
                Button(onClick = { send() }, enabled = canPost, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(if (segments.size > 1) "Post all" else if (replying) "Reply" else "Post")
                }
            }
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = list) {
                // A reply picked up from a draft whose post couldn't be loaded: who it answers, at least.
                if (request.replyTo == null) request.draft?.replyToHandle?.let { handle ->
                    item("parent") {
                        Text(
                            "Replying to @$handle", style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 16.dp, top = 4.dp, bottom = 6.dp),
                        )
                    }
                }
                request.replyTo?.let { parent ->
                    item("parent") {
                        Column(Modifier.padding(horizontal = 16.dp)) {
                            Text(
                                "Replying to @${parent.author.handle}", style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 4.dp, bottom = 6.dp),
                            )
                            // The post as it reads in the feed, all of it: the view scrolls to the reply below.
                            QuoteCard(parent, maxLines = Int.MAX_VALUE)
                        }
                    }
                }
                itemsIndexed(segments, key = { _, s -> System.identityHashCode(s) }) { i, seg ->
                    // Posts added to a thread grow in under the one before; removed ones fold away,
                    // and the list closes up behind them.
                    AnimatedVisibility(
                        visibleState = seg.shown,
                        enter = androidx.compose.animation.expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec(), expandFrom = Alignment.Top) +
                            fadeIn(com.grabsterstudios.materialx.designsystem.Motion.fadeInSpec(delay = 60)),
                        exit = androidx.compose.animation.shrinkVertically(MaterialTheme.motionScheme.fastSpatialSpec(), shrinkTowards = Alignment.Top) +
                            fadeOut(com.grabsterstudios.materialx.designsystem.Motion.fadeOutSpec()),
                        // No placement animation: growing and folding already move what's below, and a
                        // lagging placement slid posts over the reply above while the list scrolled.
                    ) {
                        SegmentEditor(
                            seg = seg, index = i, count = segments.count { !it.removing }, viewer = viewer, limit = limit,
                            placeholder = when {
                                i > 0 -> "Add another post"
                                request.replyTo != null -> "Post your reply"
                                request.quote != null -> "Add a comment"
                                else -> "What's happening?"
                            },
                            onFocused = { current = i },
                            onRemove = {
                                seg.shown.targetState = false
                                current = (i - 1).coerceAtLeast(0)
                                scope.launch { delay(50); runCatching { segments[current].focus.requestFocus() } }
                            },
                            onAlt = { m -> altFor = i to m },
                            onMedia = { receive(it) },
                        )
                    }
                    // Gone from the screen: now it leaves the thread.
                    if (seg.removing && seg.shown.isIdle) LaunchedEffect(seg) {
                        val at = segments.indexOf(seg)
                        segments.remove(seg)
                        if (at in 0..current && current > 0) current--
                    }
                    if (i == 0) request.quote?.let { QuoteCard(it, Modifier.padding(start = 72.dp, end = 16.dp, top = 4.dp)) }
                }
                item("add") {
                    // Threads: another post continues from the last one, whether or not it has text yet.
                    FilledTonalButton(
                        onClick = {
                            segments.add(Segment(appearing = true)); current = segments.lastIndex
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
            // The first draft ever saved: where drafts live.
            AnimatedVisibility(
                visible = draftNotice,
                enter = androidx.compose.animation.expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) + fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()),
                exit = androidx.compose.animation.shrinkVertically(MaterialTheme.motionScheme.fastSpatialSpec()) + fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Row(Modifier.padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Drafts save as you type and stay on this phone. They don't sync to x.com.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { draftNotice = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Got it") }
                    }
                }
            }
            SuggestionStrip(token, suggestions, onPick = { insert ->
                val t = ComposerText.activeToken(seg.value) ?: return@SuggestionStrip
                seg.set(ComposerText.complete(seg.value, t, insert))
                suggestions = null
            })
            // A photo or video waiting on the clipboard: one tap to paste it in.
            AnimatedVisibility(
                visible = clipMedia && seg.media.size < MAX_MEDIA,
                enter = androidx.compose.animation.expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) + fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()),
                exit = androidx.compose.animation.shrinkVertically(MaterialTheme.motionScheme.fastSpatialSpec()) + fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
            ) {
                androidx.compose.material3.AssistChip(
                    onClick = { pasteClip(); clipMedia = false },
                    label = { Text("Paste copied media") },
                    leadingIcon = { Icon(Icons.Outlined.ContentPaste, null, Modifier.size(18.dp)) },
                    modifier = Modifier.padding(start = 12.dp).heightIn(min = 48.dp),
                )
            }
            Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                FilledTonalIconButton(
                    onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) },
                    enabled = seg.media.size < MAX_MEDIA,
                    shapes = IconButtonDefaults.shapes(),
                    modifier = Modifier.size(48.dp),
                ) { Icon(Icons.Outlined.Image, "Add photos or video") }
                Spacer(Modifier.width(8.dp))
                Box {
                    FilledTonalIconButton(
                        onClick = { cameraMenu = true },
                        enabled = seg.media.size < MAX_MEDIA,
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
                            enabled = seg.media.size < MAX_MEDIA,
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
        // The drafts list slides in over the editor: still the composer, so Back returns here.
        AnimatedVisibility(
            visible = showDrafts,
            enter = androidx.compose.animation.slideInHorizontally(MaterialTheme.motionScheme.defaultSpatialSpec()) { it / 3 } +
                fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()),
            exit = androidx.compose.animation.slideOutHorizontally(MaterialTheme.motionScheme.fastSpatialSpec()) { it / 3 } +
                fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
        ) {
            val compose = LocalCompose.current
            DraftsPanel(
                exclude = draftId,
                onPick = { d ->
                    // What was being written is kept as a draft, then the picked one takes its place.
                    val p = parts()
                    container.appScope.launch {
                        saveDraft(p)
                        handedOff.set(true)
                        openDraft(container, compose, d)
                    }
                },
                onClose = { showDrafts = false },
            )
        }
    }

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text(if (segments.size > 1) "Save this thread?" else "Save this post?") },
            text = { Text("Keep it in Drafts on this phone to finish later, or discard it.") },
            confirmButton = {
                Row {
                    TextButton(onClick = { confirmDiscard = false; discard() }) { Text("Discard") }
                    TextButton(onClick = { confirmDiscard = false; closeKeeping() }) { Text("Save draft") }
                }
            },
            dismissButton = { TextButton(onClick = { confirmDiscard = false }) { Text("Keep editing") } },
        )
    }
    if (confirmPublic) {
        AlertDialog(
            onDismissRequest = { confirmPublic = false },
            title = { Text("This will be public") },
            text = { Text("Anyone on X can see ${if (segments.count { !it.isEmpty } > 1) "this thread" else "this post"}, and it can show up in search and on other sites.") },
            confirmButton = { TextButton(onClick = { confirmPublic = false; send(confirmed = true) }) { Text("Post") } },
            dismissButton = { TextButton(onClick = { confirmPublic = false }) { Text("Cancel") } },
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
    placeholder: String, onFocused: () -> Unit, onRemove: () -> Unit, onAlt: (Int) -> Unit,
    onMedia: (List<Pair<Uri, String>>) -> Unit, modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val line = scheme.outlineVariant
    // The post being written stays in view: when it gets the cursor, and again once the keyboard
    // has come up (which shrinks the list under it).
    val bring = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
    var focused by remember { mutableStateOf(false) }
    @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
    val ime = WindowInsets.isImeVisible
    // With the room below it too, so the last post's "New thread" button stays above the keyboard.
    var rowSize by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    val below = with(LocalDensity.current) { (if (index == count - 1) 88.dp else 12.dp).toPx() }
    LaunchedEffect(focused, ime) {
        if (focused) {
            delay(80)
            bring.bringIntoView(androidx.compose.ui.geometry.Rect(0f, 0f, rowSize.width.toFloat(), rowSize.height + below))
        }
    }
    Row(
        modifier.fillMaxWidth().bringIntoViewRequester(bring).onSizeChanged { rowSize = it }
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
                    state = seg.state,
                    inputTransformation = seg.input,
                    // Bold / italic and the highlighted mentions, hashtags and links, drawn over the text.
                    outputTransformation = remember(seg, scheme.primary) { Formatting.output({ seg.styles }, scheme.primary) },
                    textStyle = MaterialTheme.typography.headlineSmall.merge(TextStyle(color = scheme.onSurface)),
                    cursorBrush = SolidColor(scheme.primary),
                    modifier = Modifier.fillMaxWidth().focusRequester(seg.focus).onFocusChanged { focused = it.isFocused; if (it.isFocused) onFocused() }
                        // Photos, videos and GIFs from the keyboard or a paste land on this post.
                        .contentReceiver { content ->
                            if (!content.hasMediaType(androidx.compose.foundation.content.MediaType.Image) &&
                                !content.hasMediaType(androidx.compose.foundation.content.MediaType("video/*"))
                            ) return@contentReceiver content
                            val got = ArrayList<Pair<Uri, String>>()
                            val rest = content.consume { item ->
                                val uri = item.uri ?: return@consume false
                                val mime = content.clipEntry.clipData.description.let { d -> (0 until d.mimeTypeCount).map(d::getMimeType).firstOrNull(::isPostMedia) }
                                    ?: return@consume false
                                got += uri to mime; true
                            }
                            if (got.isNotEmpty()) onMedia(got)
                            rest
                        },
                )
            }
            if (seg.media.isNotEmpty()) {
                // Something attached: scroll it into view (a reply's post sits low, under the tools).
                val bring = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
                LaunchedEffect(seg.media.size) { delay(120); bring.bringIntoView() }
                MediaRow(
                    seg.media, onAlt = onAlt,
                    modifier = Modifier.padding(top = 8.dp).bringIntoViewRequester(bring),
                )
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

/** M3 container transform lengths: growing open, shrinking back. */
private const val CONTAINER_OPEN_MS = 500
private const val CONTAINER_CLOSE_MS = 400

/**
 * Moves [progress] to [target] on M3's emphasized curve over [durationMs], one frame at a time.
 * Time advances by at most one frame per frame: when a frame runs long (the composer's first
 * composition), the morph waits for it instead of jumping ahead, so it never skips from the
 * button to nearly full screen.
 */
private suspend fun morphTo(progress: Animatable<Float, *>, target: Float, durationMs: Int) {
    val from = progress.value
    if (from == target) return
    var elapsed = 0f
    var last = androidx.compose.runtime.withFrameNanos { it }
    while (elapsed < durationMs) {
        val now = androidx.compose.runtime.withFrameNanos { it }
        elapsed += ((now - last) / 1_000_000f).coerceAtMost(MAX_FRAME_MS)
        last = now
        val f = (elapsed / durationMs).coerceAtMost(1f)
        progress.snapTo(lerp(from, target, com.grabsterstudios.materialx.designsystem.Motion.EmphasizedPath.transform(f)))
    }
}

/** The most a single frame may move the morph on (a 60 Hz frame). */
private const val MAX_FRAME_MS = 17f
