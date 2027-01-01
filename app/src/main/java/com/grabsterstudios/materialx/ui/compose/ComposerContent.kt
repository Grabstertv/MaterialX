package com.grabsterstudios.materialx.ui.compose

import com.grabsterstudios.materialx.ui.common.pageCard
import com.grabsterstudios.materialx.designsystem.Space
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.grabsterstudios.materialx.designsystem.revealOut
import com.grabsterstudios.materialx.designsystem.revealIn
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.ui.draganddrop.mimeTypes
import androidx.compose.ui.draganddrop.toAndroidDragEvent
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Poll
import androidx.compose.material3.Button
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalDensity
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.model.Post
import com.grabsterstudios.materialx.ui.nav.LocalNavigator
import com.grabsterstudios.materialx.ui.post.QuoteCard
import com.grabsterstudios.materialx.ui.post.url
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.debounce
import androidx.compose.foundation.layout.ime
import android.app.Activity
import android.content.ClipboardManager
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.core.content.FileProvider
import com.grabsterstudios.materialx.data.drafts.Draft
import com.grabsterstudios.materialx.data.drafts.DraftPoll
import com.grabsterstudios.materialx.data.drafts.DraftSegment
import com.grabsterstudios.materialx.data.send.ScheduleRoute
import com.grabsterstudios.materialx.designsystem.Motion
import com.grabsterstudios.materialx.network.Typeahead
import com.grabsterstudios.materialx.ui.common.BackgroundAccess
import com.grabsterstudios.materialx.ui.common.BackgroundAccessReason
import com.grabsterstudios.materialx.ui.post.PostCache
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.withTimeoutOrNull

/**
 * One post of a thread being written. [appearing]: added to a thread, so it grows in; [shown]
 * also drives it growing away when removed (it leaves the list once that has finished).
 */
@Stable
internal class Segment(appearing: Boolean = false, initial: DraftSegment? = null) {
    val shown = MutableTransitionState(!appearing).apply { targetState = true }
    val removing get() = !shown.targetState
    /**
     * The text, in a state-based field: it takes photos, videos and GIFs from the keyboard and the
     * clipboard (the older value-based field turned them away).
     */
    val state = TextFieldState(initial?.text.orEmpty())
    val text: String get() = state.text.toString()
    val value: TextFieldValue
        get() = TextFieldValue(state.text.toString(), state.selection)
    /** Premium formatting over [text], and the formats applied to what's typed next. */
    var styles by mutableStateOf(initial?.styles.orEmpty())
    var typing by mutableStateOf(setOf<Format>())

    /** Typing: formatting moves with the text, and what's typed takes the formats switched on. */
    val input = InputTransformation {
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
    fun set(new: TextFieldValue) {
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
        initial?.media?.forEach { add(Attachment(Uri.fromFile(File(it.path)), it.mime, it.alt)) }
    }
    /** A poll instead of media (X allows one or the other). */
    var poll by mutableStateOf(initial?.poll)
    val focus = FocusRequester()
    val isEmpty get() = removing || (text.isBlank() && media.isEmpty() && poll == null)
}

@Composable
internal fun ComposeContent(
    request: ComposeRequest, arrived: Boolean, onClosed: () -> Unit,
    registerCloser: (() -> Unit) -> Unit, onKeepOpen: () -> Unit,
) {
    val container = LocalAppContainer.current
    val nav = LocalNavigator.current
    val context = LocalContext.current
    val viewer by container.viewer.collectAsStateWithLifecycle()
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()

    // The post itself (its posts, reply and schedule choices, the draft it saves as) lives in
    // ComposerState; local names keep the code below reading as before.
    val state = remember(request) { ComposerState(request, container.drafts, context.contentResolver) }
    val segments = state.segments
    val editingOnX = state.editingOnX
    val editing = state.editOf != null
    // Both change one post that is already on X: no thread, poll, template or drafts beside it.
    val single = editingOnX != null || editing
    var keptIds by state::keptIds
    var replyControl by state::replyControl
    var scheduleAt by state::scheduleAt
    var pickTime by remember { mutableStateOf(false) }
    var replySheet by remember { mutableStateOf(false) }
    var templateName by remember { mutableStateOf<String?>(null) }
    val wasHeld = state.wasHeld
    // A held post is paused while it is open (see ComposerState.wasHeld).
    LaunchedEffect(request) { request.draft?.takeIf { it.schedule != null }?.let { container.phoneScheduler.cancel(it.id) } }
    var current by state::current
    var confirmDiscard by remember { mutableStateOf(false) }
    var confirmPublic by remember { mutableStateOf(false) }

    val store = container.drafts
    val draftId = state.draftId
    val kept = state.kept
    val handedOff = state.handedOff
    var draftNotice by remember { mutableStateOf(false) }
    val noticeShown by container.settings.draftsNoticeShown.collectAsStateWithLifecycle(true)
    fun parts() = state.parts()
    // Who it goes out from (D88): the active account, or another one picked for this post only.
    val accounts by container.accounts.state.collectAsStateWithLifecycle()
    val accountId = PostAs.account(state.accountId, accounts)
    val other = accountId != accounts.active?.id
    // Its Premium status decides how long the post can be and whether it can have formatting.
    val otherUser by androidx.compose.runtime.produceState(container.knownUser(accountId), accountId) {
        value = container.knownUser(accountId)
        if (accountId != null && other) container.accountUser(accountId)?.let { value = it }
    }
    val author = if (other) otherUser else viewer
    val repo = remember(accountId, other) { if (other && accountId != null) container.repoFor(accountId) else container.repo }
    fun buildDraft(parts: List<ComposerState.Part>) = state.buildDraft(parts)
    suspend fun saveDraft(parts: List<ComposerState.Part>) {
        // A post scheduled on X lives on X: changes to it aren't kept as a draft.
        if (editingOnX != null || request.edit != null) return
        val saved = kotlinx.coroutines.withContext(Dispatchers.IO) {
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
    @OptIn(FlowPreview::class)
    LaunchedEffect(request) {
        snapshotFlow { parts().map { listOf(it.text, it.styles, it.media, it.poll) } to Triple(replyControl, scheduleAt, state.accountId) }
            .drop(1)
            .debounce(600)
            .collect { saveDraft(parts()) }
    }
    var altFor by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    val list = rememberLazyListState()

    val premium = author?.isPremium == true
    val limit = PostAs.limit(author)
    // Empty posts of a thread are simply left out.
    val canPost = (segments.any { !it.isEmpty } || keptIds.isNotEmpty()) &&
        segments.all { it.isEmpty || weightedLength(it.text) <= limit } &&
        segments.all { it.removing || it.poll?.isComplete != false }
    val countText by container.settings.composerCountText.collectAsStateWithLifecycle(true)

    // The keyboard waits for the composer to finish growing, so the panel always arrives first.
    LaunchedEffect(arrived) {
        if (!arrived) return@LaunchedEffect
        // Under a tall post the field doesn't exist yet, so there was nothing to focus and no
        // keyboard: go there first, with the end of that post still in view.
        val key = segments.getOrNull(current)?.let { System.identityHashCode(it) }
        val shown = list.layoutInfo
        if (shown.visibleItemsInfo.isNotEmpty() && shown.visibleItemsInfo.none { it.key == key }) {
            val first = if (request.replyTo != null || request.draft?.replyToHandle != null) 1 else 0
            list.animateScrollToItem(first + current, -shown.viewportSize.height / 4)
        }
        runCatching { segments[current].focus.requestFocus() }
    }

    // Closing: the keyboard all the way down first, then the panel shrinks back to where it came
    // from (shrinking while it was still sliding away left it over the feed afterwards).
    val density = LocalDensity.current
    val imeHeight = WindowInsets.ime.getBottom(density)
    val imeNow by rememberUpdatedState(imeHeight)
    fun close() {
        focusManager.clearFocus(); keyboard?.hide()
        scope.launch {
            withTimeoutOrNull(500) { snapshotFlow { imeNow }.first { it == 0 } }
            onClosed()
        }
    }
    var showDrafts by remember(request) { mutableStateOf(false) }
    fun dismiss() {
        // Back from the drafts list returns to writing.
        if (showDrafts) { onKeepOpen(); showDrafts = false; return }
        if (editingOnX != null) {
            val changed = segments.firstOrNull()?.text != editingOnX.text || segments.size > 1 || segments.any { it.media.isNotEmpty() } ||
                keptIds != editingOnX.mediaIds || scheduleAt != editingOnX.executeAt
            if (changed) { onKeepOpen(); confirmDiscard = true } else close()
            return
        }
        if (request.edit != null) {
            if (state.editChanged()) { onKeepOpen(); confirmDiscard = true } else close()
            return
        }
        if (segments.any { !it.isEmpty }) { onKeepOpen(); confirmDiscard = true } else {
            // Emptied out: an earlier save of it goes too.
            if (store[draftId] != null) container.appScope.launch(Dispatchers.IO) { store.delete(draftId) }
            close()
        }
    }
    /** Closes, keeping what's written as a draft (saved right away, not after the pause). */
    fun closeKeeping() {
        val p = parts()
        close()
        container.appScope.launch {
            saveDraft(p)
            // A held post goes back on its schedule, with the changes.
            if (wasHeld) store[draftId]?.let { d -> d.schedule?.let { s -> container.phoneScheduler.hold(d, s.at, s.accountId) } }
        }
    }
    fun discard() {
        handedOff.set(true)
        close()
        if (editingOnX != null) return
        container.appScope.launch(Dispatchers.IO) { store.delete(draftId) }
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
    val clipboard = remember { context.getSystemService(ClipboardManager::class.java) }
    var clipMedia by remember { mutableStateOf(false) }
    fun checkClip() {
        clipMedia = runCatching {
            val d = clipboard?.primaryClipDescription ?: return@runCatching false
            (0 until d.mimeTypeCount).any { isPostMedia(d.getMimeType(it)) }
        }.getOrDefault(false)
    }
    DisposableEffect(clipboard) {
        checkClip()
        val listener = ClipboardManager.OnPrimaryClipChangedListener { checkClip() }
        clipboard?.addPrimaryClipChangedListener(listener)
        onDispose { clipboard?.removePrimaryClipChangedListener(listener) }
    }
    fun pasteClip() {
        val clip = runCatching { clipboard?.primaryClip }.getOrNull() ?: return
        receive((0 until clip.itemCount).mapNotNull { i ->
            clip.getItemAt(i).uri?.let { it to (context.contentResolver.getType(it) ?: clip.description.getMimeType(0)) }
        })
    }
    val activity = context as? Activity
    val dropTarget = remember {
        object : DragAndDropTarget {
            override fun onDrop(event: DragAndDropEvent): Boolean {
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
    var suggestions by remember { mutableStateOf<Typeahead?>(null) }
    // What the app has already seen shows at once (people and hashtags from posts on screen; X
    // no longer suggests hashtags); X's own people suggestions join first once typing pauses.
    LaunchedEffect(token?.text, repo) {
        val t = token ?: run { suggestions = null; return@LaunchedEffect }
        val cache = PostCache
        val local = Typeahead(
            if (t.sigil == '@') cache.users(t.query) else emptyList(),
            if (t.sigil == '#') cache.hashtags(t.text) else emptyList(),
        )
        suggestions = local
        delay(220)
        runCatching { repo.typeahead(t.text) }.onSuccess { remote ->
            suggestions = Typeahead(
                (remote.users + local.users).distinctBy { it.handle.lowercase() },
                (remote.hashtags + local.hashtags).distinctBy { it.lowercase() },
            )
        }
    }

    // Camera: the system camera writes straight into a file of ours, then it's attached like a pick.
    var cameraMenu by remember { mutableStateOf(false) }
    val pendingCapture = remember { arrayOfNulls<Pair<Uri, String>>(1) }
    fun captureTarget(ext: String): Uri {
        val dir = File(context.cacheDir, "camera").apply { mkdirs() }
        val file = File(dir, "capture-${System.currentTimeMillis()}.$ext")
        return FileProvider.getUriForFile(context, context.packageName + ".files", file)
    }
    fun attachCapture(ok: Boolean) {
        val (uri, mime) = pendingCapture[0] ?: return
        pendingCapture[0] = null
        if (!ok) return
        segments.getOrNull(current)?.media?.attach(Attachment(uri, mime))
    }
    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { attachCapture(it) }
    val recordVideo = rememberLauncherForActivityResult(ActivityResultContracts.CaptureVideo()) { attachCapture(it) }

    val askPublic by container.settings.confirmPublic.collectAsStateWithLifecycle(false)
    // Posting: handed to the sender, which waits out the undo window, uploads and posts in the
    // background with progress on screen (D61), and keeps it as a draft if anything fails.
    fun send(confirmed: Boolean = false) {
        val at = scheduleAt
        if (at != null && at < System.currentTimeMillis() + MIN_AHEAD_MS / 2) { nav.showMessage("That time has passed. Pick a later one"); pickTime = true; return }
        if (askPublic && !confirmed) { onKeepOpen(); confirmPublic = true; return }
        val p = parts().filter { it.text.isNotBlank() || it.media.isNotEmpty() || it.poll != null }
        if (p.isEmpty() && keptIds.isEmpty()) return
        // The account on screen right now, whatever happens while it's on its way.
        val from = accountId ?: return
        handedOff.set(true)
        close()
        container.appScope.launch {
            val draft = kotlinx.coroutines.withContext(Dispatchers.IO) {
                buildDraft(p.ifEmpty { parts().take(1) }).copy(schedule = null, accountId = from)
            }
            when {
                at == null -> container.sender.enqueue(draft)
                editingOnX != null -> container.sender.scheduleOnX(draft, at, keptIds, replaces = editingOnX.id)
                ScheduleRoute.of(draft, ::weightedLength) == ScheduleRoute.X ->
                    container.sender.scheduleOnX(draft, at)
                else -> {
                    kotlinx.coroutines.withContext(Dispatchers.IO) {
                        container.phoneScheduler.hold(draft, at, from)
                    }
                    nav.showMessage("Scheduled for ${scheduleLabel(at)}${container.fromOther(from)}. This phone will send it.")
                    // It depends on the phone waking up for it: ask for what's missing (D63).
                    if (!BackgroundAccess.allGranted(context)) {
                        container.backgroundAccessAsk.value = BackgroundAccessReason.PhoneSchedule
                    }
                }
            }
        }
    }
    /** Keeps what's written as a template (its own copy of the media), named [name]. */
    fun saveTemplate(name: String) {
        val p = parts()
        container.appScope.launch(Dispatchers.IO) {
            val d = buildDraft(p)
            val t = container.templates.adopt(
                d.copy(id = UUID.randomUUID().toString(), created = System.currentTimeMillis(), updated = System.currentTimeMillis(),
                    failure = null, schedule = null, sending = false, name = name.trim(), accountId = null, continues = false),
            )
            container.templates.save(t)
            kotlinx.coroutines.withContext(Dispatchers.Main) { nav.showMessage("Saved as a template") }
        }
    }

    val replying = request.replyTo != null || request.draft?.replyToId != null
    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxSize().dragAndDropTarget(
            shouldStartDragAndDrop = { e -> e.mimeTypes().any { isPostMedia(it) } },
            target = dropTarget,
        ),
    ) {
        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = Space.flush, vertical = Space.s), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { dismiss() }, shapes = IconButtonDefaults.shapes()) { Icon(Icons.Filled.Close, "Close") }
                Column(Modifier.weight(1f).padding(start = Space.xs)) {
                    Text(
                        when {
                            editingOnX != null -> "Scheduled post"
                            editing -> "Edit post"
                            segments.size > 1 -> "New thread"; replying -> "Reply"; request.quote != null -> "Quote"; else -> "New post"
                        },
                        style = MaterialTheme.typography.titleLargeEmphasized, maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    // Not the account the app is on: always said, so it's never a surprise.
                    AnimatedVisibility(other, enter = revealIn(), exit = revealOut()) {
                        Text(
                            "as @${author?.handle.orEmpty()}", style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                // Drafts, scheduled posts and templates, one tap away (this one is kept on the way out).
                if (!single) {
                    TextButton(
                        onClick = { focusManager.clearFocus(); keyboard?.hide(); showDrafts = true },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text("Unsent") }
                    Spacer(Modifier.width(4.dp))
                }
                if (editing) Button(
                    onClick = { send() }, enabled = canPost && (request.edit == null || state.editChanged()),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("Update") } else PostSplitButton(
                    label = when {
                        scheduleAt != null -> "Schedule"
                        segments.size > 1 -> "Post all"; replying -> "Reply"; else -> "Post"
                    },
                    enabled = canPost, onPost = { send() },
                    scheduled = scheduleAt != null,
                    onSchedule = { focusManager.clearFocus(); keyboard?.hide(); pickTime = true },
                    onUnschedule = { scheduleAt = null },
                    canTemplate = segments.any { !it.isEmpty } && editingOnX == null,
                    onTemplate = { templateName = "" },
                    canUnschedule = editingOnX == null,
                )
            }
            scheduleAt?.let { at ->
                val probe = Draft(
                    replyToId = request.replyTo?.id ?: request.draft?.replyToId,
                    quoteUrl = request.quote?.url() ?: request.draft?.quoteUrl,
                    failure = request.draft?.failure,
                    replyControl = replyControl,
                    segments = segments.filter { !it.isEmpty }.map { s ->
                        DraftSegment(s.text, s.styles, poll = s.poll)
                    }.ifEmpty { listOf(DraftSegment(" ")) },
                )
                ScheduleChip(
                    at = at,
                    phoneReason = if (editingOnX != null) null else ScheduleRoute.phoneReason(probe, ::weightedLength),
                    onEdit = { focusManager.clearFocus(); keyboard?.hide(); pickTime = true },
                    onClear = { scheduleAt = null },
                    canClear = editingOnX == null,
                )
            }
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = list) {
                // A reply picked up from a draft whose post couldn't be loaded: who it answers, at least.
                if (request.replyTo == null) request.draft?.replyToHandle?.let { handle ->
                    item("parent") {
                        Text(
                            "Replying to @$handle", style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = Space.l, top = Space.xs, bottom = Space.s),
                        )
                    }
                }
                request.replyTo?.let { parent ->
                    item("parent") {
                        Column(Modifier.padding(horizontal = Space.page)) {
                            Text(
                                "Replying to @${parent.author.handle}", style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = Space.m, top = Space.xs, bottom = Space.s),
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
                        enter = expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec(), expandFrom = Alignment.Top) +
                            fadeIn(Motion.fadeInSpec(delay = 60)),
                        exit = shrinkVertically(MaterialTheme.motionScheme.fastSpatialSpec(), shrinkTowards = Alignment.Top) +
                            fadeOut(Motion.fadeOutSpec()),
                        // No placement animation: growing and folding already move what's below, and a
                        // lagging placement slid posts over the reply above while the list scrolled.
                    ) {
                        SegmentEditor(
                            seg = seg, index = i, count = segments.count { !it.removing }, viewer = author, limit = limit,
                            accounts = accounts.takeIf { it.accounts.size > 1 && !state.accountFixed },
                            onAccount = { state.accountId = it }, formatted = premium,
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
                            kept = if (i == 0) keptIds.size else 0,
                            onRemoveKept = { keptIds = emptyList() },
                            keptUrls = state.keptUrls,
                        )
                    }
                    // Gone from the screen: now it leaves the thread.
                    if (seg.removing && seg.shown.isIdle) LaunchedEffect(seg) {
                        val at = segments.indexOf(seg)
                        segments.remove(seg)
                        if (at in 0..current && current > 0) current--
                    }
                    if (i == 0) request.quote?.let { QuoteCard(it, Modifier.padding(start = WRITING_START, end = Space.l, top = Space.s)) }
                }
                // Who can reply, for the whole post or thread (replies follow their conversation's).
                if (!replying && !single) item("reply-control") {
                    ReplyControlRow(
                        replyControl, enabled = true,
                        onClick = { focusManager.clearFocus(); keyboard?.hide(); replySheet = true },
                        modifier = Modifier.padding(start = WRITING_START - Space.s, top = Space.s),
                    )
                }
                if (!single) item("add") {
                    // Threads: another post continues from the last one, whether or not it has text yet.
                    FilledTonalButton(
                        onClick = {
                            segments.add(Segment(appearing = true)); current = segments.lastIndex
                            scope.launch { delay(60); list.animateScrollToItem(list.layoutInfo.totalItemsCount - 1); runCatching { segments[current].focus.requestFocus() } }
                        },
                        modifier = Modifier.padding(start = WRITING_START, top = Space.s, bottom = Space.l).heightIn(min = 48.dp),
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
                enter = revealIn(),
                exit = revealOut(),
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.pageCard(),
                ) {
                    Row(Modifier.padding(start = Space.m, end = Space.s, top = Space.xs, bottom = Space.xs), verticalAlignment = Alignment.CenterVertically) {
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
                enter = revealIn(),
                exit = revealOut(),
            ) {
                AssistChip(
                    onClick = { pasteClip(); clipMedia = false },
                    label = { Text("Paste copied media") },
                    leadingIcon = { Icon(Icons.Outlined.ContentPaste, null, Modifier.size(18.dp)) },
                    modifier = Modifier.padding(start = Space.l).heightIn(min = 48.dp),
                )
            }
            Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = Space.m, vertical = Space.s), verticalAlignment = Alignment.CenterVertically) {
                FilledTonalIconButton(
                    onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) },
                    enabled = seg.media.size + (if (seg === segments.firstOrNull()) keptIds.size else 0) < MAX_MEDIA && seg.poll == null,
                    shapes = IconButtonDefaults.shapes(),
                    modifier = Modifier.size(48.dp),
                ) { Icon(Icons.Outlined.Image, "Add photos or video") }
                Spacer(Modifier.width(8.dp))
                Box {
                    FilledTonalIconButton(
                        onClick = { cameraMenu = true },
                        enabled = seg.media.size < MAX_MEDIA && seg.poll == null,
                        shapes = IconButtonDefaults.shapes(),
                        modifier = Modifier.size(48.dp),
                    ) { Icon(Icons.Outlined.PhotoCamera, "Camera") }
                    DropdownMenu(cameraMenu, onDismissRequest = { cameraMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("Take photo") },
                            leadingIcon = { Icon(Icons.Outlined.PhotoCamera, null) },
                            onClick = {
                                cameraMenu = false
                                val uri = captureTarget("jpg"); pendingCapture[0] = uri to "image/jpeg"
                                runCatching { takePhoto.launch(uri) }.onFailure { nav.showMessage("No camera app found") }
                            },
                        )
                        DropdownMenuItem(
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
                // A poll instead of media (X takes one or the other); not on a post scheduled on X.
                Spacer(Modifier.width(8.dp))
                FilledTonalIconButton(
                    onClick = { seg.poll = DraftPoll() },
                    enabled = seg.poll == null && seg.media.isEmpty() && !single,
                    shapes = IconButtonDefaults.shapes(),
                    modifier = Modifier.size(48.dp),
                ) { Icon(Icons.Outlined.Poll, "Add a poll") }
                // Bold / italic for Premium accounts (X only accepts formatting from them).
                if (premium) {
                    Spacer(Modifier.width(8.dp))
                    Format.entries.forEach { f ->
                        FilledTonalIconToggleButton(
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
            enter = slideInHorizontally(MaterialTheme.motionScheme.defaultSpatialSpec()) { it / 3 } +
                fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()),
            exit = slideOutHorizontally(MaterialTheme.motionScheme.fastSpatialSpec()) { it / 3 } +
                fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
        ) {
            val compose = LocalCompose.current
            UnsentPanel(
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
                onPickScheduled = { st ->
                    val p = parts()
                    container.appScope.launch {
                        saveDraft(p)
                        handedOff.set(true)
                        compose.replace(ComposeRequest(scheduled = st))
                    }
                },
                onSaveTemplate = if (segments.any { !it.isEmpty } && !single) ({ templateName = "" }) else null,
            )
        }
    }

    if (confirmDiscard) {
        val held = wasHeld && scheduleAt != null
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = {
                Text(
                    when {
                        editingOnX != null || request.edit != null -> "Discard your changes?"
                        held -> "Keep it scheduled?"
                        segments.size > 1 -> "Save this thread?"
                        else -> "Save this post?"
                    },
                )
            },
            text = {
                Text(
                    when {
                        editingOnX != null -> "The post stays scheduled on X as it was."
                        request.edit != null -> "The post stays as it is on X."
                        held -> "It goes out ${scheduleLabel(scheduleAt!!)} with your changes, or you can delete it."
                        else -> "Keep it in Drafts on this phone to finish later, or discard it."
                    },
                )
            },
            confirmButton = {
                Row {
                    if (editingOnX != null || request.edit != null) {
                        TextButton(onClick = { confirmDiscard = false; discard() }) { Text("Discard") }
                    } else {
                        TextButton(onClick = { confirmDiscard = false; discard() }) { Text(if (held) "Delete" else "Discard") }
                        TextButton(onClick = { confirmDiscard = false; closeKeeping() }) { Text(if (held) "Keep scheduled" else "Save draft") }
                    }
                }
            },
            dismissButton = { TextButton(onClick = { confirmDiscard = false }) { Text("Keep editing") } },
        )
    }
    if (pickTime) {
        SchedulePicker(
            initial = scheduleAt,
            onPick = { scheduleAt = it; pickTime = false },
            onDismiss = { pickTime = false },
        )
    }
    if (replySheet) {
        ReplyControlSheet(replyControl, onPick = { replyControl = it; replySheet = false }, onDismiss = { replySheet = false })
    }
    templateName?.let { name ->
        var text by remember { mutableStateOf(name) }
        AlertDialog(
            onDismissRequest = { templateName = null },
            title = { Text("Save as template") },
            text = {
                Column {
                    Text("Start new posts from it later, under Unsent → Templates. Its photos and videos are kept with it.")
                    Spacer(Modifier.size(Space.m))
                    OutlinedTextField(
                        text, { text = it.take(60) }, singleLine = true,
                        label = { Text("Name (optional)") }, shape = RoundedCornerShape(16.dp),
                    )
                }
            },
            confirmButton = { TextButton(onClick = { saveTemplate(text); templateName = null }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { templateName = null }) { Text("Cancel") } },
        )
    }
    if (confirmPublic) {
        AlertDialog(
            onDismissRequest = { confirmPublic = false },
            title = { Text("This will be public") },
            text = { Text("Anyone on X can see ${if (segments.count { !it.isEmpty } > 1) "this thread" else "this post"}, and it can show up in search and on other sites." + if (other) " It goes out from @${author?.handle.orEmpty()}." else "") },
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
