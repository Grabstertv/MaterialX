package com.grabsterstudios.materialx.data.send

import com.grabsterstudios.materialx.data.drafts.Draft
import com.grabsterstudios.materialx.data.drafts.DraftFailure
import com.grabsterstudios.materialx.data.drafts.DraftMedia
import com.grabsterstudios.materialx.data.drafts.DraftStore
import com.grabsterstudios.materialx.model.Post
import com.grabsterstudios.materialx.model.TextStyleSpan
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** What the sender needs from X: uploading media (with alt text) and creating a post. */
interface Poster {
    /** Uploads [media]; [onProgress] gets 0..1 while sending bytes, null while X processes it. */
    suspend fun upload(media: DraftMedia, onProgress: (Float?) -> Unit): String
    /** [text] as written (untrimmed) with its [styles] over it. */
    suspend fun create(text: String, styles: List<TextStyleSpan>, replyTo: String?, quoteUrl: String?, mediaIds: List<String>): Post?
}

/** Where an outgoing post is. Parts count from 1 over the whole thread. */
sealed interface SendState {
    /** The undo window: nothing has gone out yet. */
    data class Waiting(val until: Long, val length: Long) : SendState
    /** [fraction] of this part's media sent; null while X processes a video. */
    data class Uploading(val part: Int, val of: Int, val fraction: Float?) : SendState
    data class Posting(val part: Int, val of: Int) : SendState
    data class Done(val post: Post?) : SendState
    data class Failed(val message: String) : SendState
}

data class Outgoing(val draft: Draft, val state: SendState)

sealed interface SendEvent {
    /** One post went out (each part of a thread), replying to [replyTo]. */
    data class Part(val post: Post?, val replyTo: String?) : SendEvent
    /** Everything went out; [first] is the post (or the thread's first one). */
    data class Sent(val draft: Draft, val first: Post?) : SendEvent
    /** It stopped; the draft is kept, flagged with why. */
    data class Failed(val draft: Draft, val message: String) : SendEvent
}

/**
 * Sends posts, replies, quotes and threads in the background, one draft at a time per item (D61):
 * an undo window first ([undoMs]), then media uploads and posts in order with progress in
 * [outgoing]. The draft is kept in [store] while it's on its way (flagged `sending`) and removed
 * once it's out; if anything fails it stays, marked failed with how far a thread got, so sending
 * it again carries on from there.
 */
class Sender(
    private val store: DraftStore,
    private val poster: Poster,
    private val scope: CoroutineScope,
    private val undoMs: () -> Long,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val _outgoing = MutableStateFlow<List<Outgoing>>(emptyList())
    val outgoing: StateFlow<List<Outgoing>> = _outgoing.asStateFlow()

    private val _events = MutableSharedFlow<SendEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<SendEvent> = _events

    private val _sent = MutableStateFlow<List<Post>>(emptyList())

    /** Posts and threads (not replies) sent this session, newest first: shown on top of Home and
     *  your profile until the feed brings them itself. */
    val sent: StateFlow<List<Post>> = _sent.asStateFlow()

    private val jobs = mutableMapOf<String, Job>()
    private val go = mutableMapOf<String, CompletableDeferred<Unit>>()

    fun enqueue(draft: Draft) {
        if (draft.remaining.isEmpty()) return
        val d = draft.copy(sending = true, updated = now())
        store.save(d)
        val wait = undoMs().coerceAtLeast(0)
        val skip = CompletableDeferred<Unit>()
        synchronized(this) { go[d.id] = skip }
        set(d, if (wait > 0) SendState.Waiting(now() + wait, wait) else SendState.Posting(firstPart(d), total(d)))
        val job = scope.launch {
            if (wait > 0) withTimeoutOrNull(wait) { skip.await() }
            run(d)
        }
        synchronized(this) { jobs[d.id] = job }
    }

    /** Skips the rest of the undo window. */
    fun sendNow(id: String) { synchronized(this) { go[id] }?.complete(Unit) }

    /**
     * Takes a post back while it's still in its undo window (Edit). Returns its draft, no longer
     * sending, or null if it has already started going out.
     */
    fun cancel(id: String): Draft? {
        val o = _outgoing.value.firstOrNull { it.draft.id == id } ?: return null
        if (o.state !is SendState.Waiting) return null
        synchronized(this) { go.remove(id); jobs.remove(id) }?.cancel()
        val d = o.draft.copy(sending = false)
        store.save(d)
        _outgoing.update { l -> l.filter { it.draft.id != id } }
        return d
    }

    private fun total(d: Draft) = (d.failure?.posted ?: 0) + d.remaining.size
    private fun firstPart(d: Draft) = (d.failure?.posted ?: 0) + 1

    private suspend fun run(d: Draft) {
        val skipped = d.failure?.posted ?: 0
        val parts = d.remaining
        val total = skipped + parts.size
        var previous = d.failure?.lastPostedId ?: d.replyToId
        var posted = skipped
        var first: Post? = null
        try {
            parts.forEachIndexed { i, seg ->
                val n = skipped + i + 1
                val ids = seg.media.mapIndexed { m, media ->
                    set(d, SendState.Uploading(n, total, m.toFloat() / seg.media.size))
                    poster.upload(media) { f -> set(d, SendState.Uploading(n, total, f?.let { (m + it) / seg.media.size })) }
                }
                set(d, SendState.Posting(n, total))
                // X answering without the post means it wasn't made (a reply to a deleted post): kept
                // as failed rather than reported as posted.
                val post = poster.create(seg.text, seg.styles, previous, if (n == 1) d.quoteUrl else null, ids)
                    ?: throw IllegalStateException("X didn't confirm it was posted. Check your profile before trying again")
                posted = n
                if (first == null) first = post
                _events.tryEmit(SendEvent.Part(post, previous))
                previous = post.id
            }
            store.delete(d.id)
            if (d.replyToId == null) first?.let { p -> _sent.update { (listOf(p) + it).take(20) } }
            set(d, SendState.Done(first))
            _events.tryEmit(SendEvent.Sent(d, first))
            delay(DONE_LINGER_MS)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            val message = e.message?.takeIf { it.isNotBlank() } ?: "Something went wrong"
            val failed = d.copy(
                sending = false, updated = now(),
                failure = DraftFailure(message, posted, if (posted > 0) previous else null),
            )
            store.save(failed)
            set(failed, SendState.Failed(message))
            _events.tryEmit(SendEvent.Failed(failed, message))
            delay(FAILED_LINGER_MS)
        } finally {
            synchronized(this) { jobs.remove(d.id); go.remove(d.id) }
            _outgoing.update { l -> l.filter { it.draft.id != d.id } }
        }
    }

    private fun set(d: Draft, state: SendState) = _outgoing.update { l ->
        if (l.any { it.draft.id == d.id }) l.map { if (it.draft.id == d.id) Outgoing(d, state) else it } else l + Outgoing(d, state)
    }

    companion object {
        /** How long a finished post stays in [outgoing] (the pending card turning into the post). */
        const val DONE_LINGER_MS = 1_200L
        const val FAILED_LINGER_MS = 3_000L
    }
}
