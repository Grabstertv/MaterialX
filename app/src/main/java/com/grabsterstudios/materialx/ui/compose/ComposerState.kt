package com.grabsterstudios.materialx.ui.compose

import android.content.ContentResolver
import android.net.Uri
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.grabsterstudios.materialx.data.drafts.Draft
import com.grabsterstudios.materialx.data.drafts.DraftMedia
import com.grabsterstudios.materialx.data.drafts.DraftPoll
import com.grabsterstudios.materialx.data.drafts.DraftSchedule
import com.grabsterstudios.materialx.data.drafts.DraftSegment
import com.grabsterstudios.materialx.data.drafts.DraftStore
import com.grabsterstudios.materialx.model.ReplyControl
import com.grabsterstudios.materialx.model.TextStyleSpan
import com.grabsterstudios.materialx.ui.post.url
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

/**
 * What one composer session is writing, apart from how it's shown: the thread's posts, who can
 * reply, when it's scheduled, and how it becomes a [Draft]. One per [ComposeRequest]; the screen
 * ([ComposeContent]) keeps only UI state (sheets, menus, focus) and the Android launchers.
 */
@Stable
internal class ComposerState(val request: ComposeRequest, private val store: DraftStore, private val resolver: ContentResolver) {
    val segments = run {
        val saved = request.draft?.segments?.takeIf { it.isNotEmpty() }
            ?: request.scheduled?.let { listOf(DraftSegment(it.text)) }
            ?: request.edit?.let { listOf(DraftSegment(it.text, it.styles)) }
        if (saved == null) mutableStateListOf(Segment()) else mutableStateListOf(*saved.map { Segment(initial = it) }.toTypedArray())
    }

    // Scheduling and who can reply (D62). Changing a post scheduled on X: only its text, time and
    // media (it stays a plain single post that X schedules); its media on X are kept by id.
    val editingOnX = request.scheduled
    // Changing a post already out (or a failed try at it, kept as a draft) works the same way.
    val editOf: String? = request.edit?.id ?: request.draft?.editOf
    private val editMedia: List<String> = request.edit?.media?.mapNotNull { it.id } ?: request.draft?.keepMedia.orEmpty()
    var keptIds by mutableStateOf(request.scheduled?.mediaIds ?: editMedia)
    val keptUrls: List<String> = request.scheduled?.mediaUrls ?: request.edit?.media?.map { it.previewUrl }.orEmpty()
    /** Whether an edit differs from the post as it is on X. */
    fun editChanged(): Boolean = segments.firstOrNull().let { it?.text != request.edit?.text || it?.styles != request.edit?.styles } ||
        segments.any { it.media.isNotEmpty() } || keptIds != editMedia
    var replyControl by mutableStateOf(request.edit?.replyControl ?: request.draft?.replyControl ?: ReplyControl.Everyone)
    var scheduleAt by mutableStateOf(request.draft?.schedule?.at ?: request.scheduled?.executeAt ?: request.draft?.failure?.scheduledFor)

    /** The account picked for this post (D88); null = whichever one is active. Never outlasts the post. */
    var accountId by mutableStateOf(request.draft?.schedule?.accountId ?: request.draft?.accountId)

    /** Changing a post that's on X already, or going on with a thread that partly is: its account is settled. */
    val accountFixed: Boolean = editOf != null || editingOnX != null || request.draft?.continues == true

    /**
     * A post the phone was holding, opened to change: it's paused while open, so it can't go out
     * half-edited; closing puts it back on its schedule.
     */
    val wasHeld = request.draft?.schedule != null

    /** The post of the thread being typed in. */
    var current by mutableIntStateOf(0)

    // Drafts (D61): what's written is saved on the phone as you type, so nothing is lost if the
    // app closes; closing asks whether to keep it. Picked media is copied in once (the picker's
    // permission lapses), then reused.
    val draftId = request.draft?.id ?: UUID.randomUUID().toString()
    private val created = request.draft?.created ?: System.currentTimeMillis()
    val kept = ConcurrentHashMap<Uri, String>()

    /** Set once the post is handed to the sender: no auto-save may overwrite it after that. */
    val handedOff = AtomicBoolean(false)

    /** One post of the thread as it stands, read on the main thread and safe to hand to IO. */
    class Part(val text: String, val styles: List<TextStyleSpan>, val media: List<Attachment>, val poll: DraftPoll?)

    fun parts() = segments.filter { !it.removing }.map { Part(it.text, it.styles, it.media.toList(), it.poll) }

    /** Copies picked media into the draft store (once per item). Off the main thread. */
    fun keepMedia(a: Attachment): DraftMedia? {
        val path = kept[a.uri] ?: run {
            val p = a.uri.path
            if (a.uri.scheme == "file" && p != null && store.owns(p)) p
            else runCatching {
                resolver.openInputStream(a.uri)!!.use { store.keep(it, mediaExtension(a.mime)) }.path
            }.getOrNull()
        }?.also { kept[a.uri] = it } ?: return null
        return DraftMedia(path, a.mime, a.alt)
    }

    /** The draft these [parts] make. Off the main thread: copies media in. */
    fun buildDraft(parts: List<Part>) = Draft(
        id = draftId, created = created, updated = System.currentTimeMillis(),
        replyToId = request.replyTo?.id ?: request.draft?.replyToId,
        replyToHandle = request.replyTo?.author?.handle ?: request.draft?.replyToHandle,
        quoteId = request.quote?.id ?: request.draft?.quoteId,
        quoteUrl = request.quote?.url() ?: request.draft?.quoteUrl,
        segments = parts.map { p -> DraftSegment(p.text, p.styles, p.media.mapNotNull(::keepMedia), p.poll) },
        failure = request.draft?.failure,
        replyControl = replyControl,
        editOf = editOf,
        keepMedia = if (editOf != null) keptIds else emptyList(),
        // A held post stays held (paused while it's open, see above).
        schedule = request.draft?.schedule?.let { held -> scheduleAt?.let { DraftSchedule(it, accountId ?: held.accountId) } },
        accountId = accountId,
        continues = request.draft?.continues == true,
    )
}
