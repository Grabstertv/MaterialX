package com.grabsterstudios.materialx.data.send

import com.grabsterstudios.materialx.data.drafts.Draft
import com.grabsterstudios.materialx.data.drafts.DraftFailure
import com.grabsterstudios.materialx.data.drafts.DraftMedia
import com.grabsterstudios.materialx.data.drafts.DraftPoll
import com.grabsterstudios.materialx.data.drafts.DraftStore
import com.grabsterstudios.materialx.model.Post
import com.grabsterstudios.materialx.model.ReplyControl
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

/** What the sender needs from X: uploading media (with alt text), polls, and creating a post. */
interface Poster {
    /** Uploads [media]; [onProgress] gets 0..1 while sending bytes, null while X processes it. */
    suspend fun upload(media: DraftMedia, onProgress: (Float?) -> Unit): String
    /** Makes [poll]'s card on X; its uri goes with the post. */
    suspend fun pollCard(poll: DraftPoll): String
    /** [text] as written (untrimmed) with its [styles] over it. */
    suspend fun create(
        text: String, styles: List<TextStyleSpan>, replyTo: String?, quoteUrl: String?, mediaIds: List<String>,
        cardUri: String? = null, replyControl: ReplyControl = ReplyControl.Everyone,
        /** Set to change that post instead of making a new one. */
        editOf: String? = null,
    ): Post?
    /**
     * Hands a single post to X's own scheduler for [at] (epoch ms), or changes the one with id
     * [replaces]; returns its scheduled id.
     */
    suspend fun schedule(text: String, mediaIds: List<String>, at: Long, replaces: String? = null): String
}

/** Where an outgoing post is. Parts count from 1 over the whole thread. */
sealed interface SendState {
    /** The undo window: nothing has gone out yet. */
    data class Waiting(val until: Long, val length: Long) : SendState
    /** [fraction] of this part's media sent; null while X processes a video. */
    data class Uploading(val part: Int, val of: Int, val fraction: Float?) : SendState
    data class Posting(val part: Int, val of: Int) : SendState
    /** Being handed to X's scheduler (after any uploads). */
    data object Scheduling : SendState
    data class Done(val post: Post?) : SendState
    /** X took it and will publish it at [at]. */
    data class Scheduled(val at: Long) : SendState
    data class Failed(val message: String) : SendState
}

data class Outgoing(val draft: Draft, val state: SendState)

sealed interface SendEvent {
    /** One post went out (each part of a thread), replying to [replyTo]. */
    data class Part(val post: Post?, val replyTo: String?) : SendEvent
    /** Everything went out; [first] is the post (or the thread's first one). */
    data class Sent(val draft: Draft, val first: Post?) : SendEvent
    /** X will publish it at [at]. */
    data class Scheduled(val draft: Draft, val at: Long) : SendEvent
    /** It stopped; the draft is kept, flagged with why. */
    data class Failed(val draft: Draft, val message: String) : SendEvent
}

/**
 * Sends posts, replies, quotes and threads in the background, one draft at a time per item (D61):
 * an undo window first ([undoMs]), then media uploads and posts in order with progress in
 * [outgoing]. The draft is kept in [store] while it's on its way (flagged `sending`) and removed
 * once it's out; if anything fails it stays, marked failed with how far a thread got, so sending
 * it again carries on from there. Also hands single posts to X's scheduler ([scheduleOnX]) and
 * sends the ones the phone held for their time ([sendScheduled], D62).
 *
 * Every post belongs to one account from the moment it's handed over (its [Draft.accountId], else
 * the active one), so switching accounts while it waits or uploads can't change who posts it (D88).
 * [posterFor] gives the poster that writes as that account, or throws if it's signed out.
 */
class Sender(
    private val store: DraftStore,
    private val scope: CoroutineScope,
    private val undoMs: () -> Long,
    private val now: () -> Long = System::currentTimeMillis,
    private val activeAccount: () -> String?,
    private val posterFor: suspend (accountId: String) -> Poster,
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
        val d = pinned(draft)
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

    /** [draft] on its way, tied to its account from now on. */
    private fun pinned(draft: Draft) =
        draft.copy(sending = true, schedule = null, updated = now(), accountId = draft.accountId ?: activeAccount())

    private suspend fun poster(d: Draft): Poster =
        posterFor(d.accountId ?: throw IllegalStateException("No account is signed in"))

    /**
     * Hands a single post to X's scheduler for [at]: its media uploaded first, then X keeps it
     * (the draft goes). No undo window: it can still be changed or deleted under Scheduled.
     * Editing one already on X: [keepIds] are its media kept as they are, and [replaces] is its
     * id (X's own edit, so it keeps its place).
     */
    fun scheduleOnX(draft: Draft, at: Long, keepIds: List<String> = emptyList(), replaces: String? = null) {
        val seg = draft.remaining.singleOrNull() ?: draft.segments.first().takeIf { keepIds.isNotEmpty() } ?: return
        val d = pinned(draft)
        store.save(d)
        val job = scope.launch {
            try {
                val poster = poster(d)
                val ids = seg.media.mapIndexed { m, media ->
                    set(d, SendState.Uploading(1, 1, m.toFloat() / seg.media.size))
                    poster.upload(media) { f -> set(d, SendState.Uploading(1, 1, f?.let { (m + it) / seg.media.size })) }
                }
                set(d, SendState.Scheduling)
                poster.schedule(seg.text.trim(), keepIds + ids, at, replaces)
                store.delete(d.id)
                set(d, SendState.Scheduled(at))
                _events.tryEmit(SendEvent.Scheduled(d, at))
                delay(DONE_LINGER_MS)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                fail(d, e, posted = 0, lastPosted = null, scheduledFor = at)
            } finally {
                finish(d.id)
            }
        }
        synchronized(this) { jobs[d.id] = job }
    }

    /**
     * Sends a draft the phone held until its time (D62), right away and to the end. False if it
     * wasn't sent: gone, already on its way, or it failed (then it's kept as a failed draft).
     */
    suspend fun sendScheduled(id: String): Boolean {
        val held = synchronized(this) {
            val d = store[id] ?: return false
            if (d.sending || d.schedule == null || jobs.containsKey(id)) return false
            d.copy(sending = true, updated = now()).also { store.save(it); jobs[id] = Job() }
        }
        return run(held.copy(schedule = null, accountId = held.schedule!!.accountId))
    }

    /** Another account is active now: posts sent from the last one don't belong on its Home. */
    fun forgetSent() { _sent.value = emptyList() }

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

    /** Posts [d]'s remaining parts as its account. Only the active account's posts show on Home. */
    private suspend fun run(d: Draft): Boolean {
        val skipped = d.failure?.posted ?: 0
        val parts = d.remaining
        val total = skipped + parts.size
        var previous = d.failure?.lastPostedId ?: d.replyToId
        var posted = skipped
        var first: Post? = null
        try {
            // Fails here if that account signed out meanwhile: kept as a failed draft to send from another.
            val via = poster(d)
            parts.forEachIndexed { i, seg ->
                val n = skipped + i + 1
                val ids = seg.media.mapIndexed { m, media ->
                    set(d, SendState.Uploading(n, total, m.toFloat() / seg.media.size))
                    via.upload(media) { f -> set(d, SendState.Uploading(n, total, f?.let { (m + it) / seg.media.size })) }
                }
                set(d, SendState.Posting(n, total))
                val card = seg.poll?.let { via.pollCard(it) }
                // X answering without the post means it wasn't made (a reply to a deleted post): kept
                // as failed rather than reported as posted.
                val post = via.create(seg.text, seg.styles, previous, if (n == 1) d.quoteUrl else null, d.keepMedia + ids, card, d.replyControl, d.editOf)
                    ?: throw IllegalStateException("X didn't confirm it was posted. Check your profile before trying again")
                posted = n
                if (first == null) first = post
                _events.tryEmit(SendEvent.Part(post, previous))
                previous = post.id
            }
            store.delete(d.id)
            if (d.accountId == activeAccount() && d.replyToId == null) first?.let { p -> _sent.update { l -> (listOf(p) + l.filter { it.id != d.editOf }).take(20) } }
            set(d, SendState.Done(first))
            _events.tryEmit(SendEvent.Sent(d, first))
            delay(DONE_LINGER_MS)
            return true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            fail(d, e, posted, if (posted > 0) previous else null)
            return false
        } finally {
            finish(d.id)
        }
    }

    private suspend fun fail(d: Draft, e: Throwable, posted: Int, lastPosted: String?, scheduledFor: Long? = null) {
        val message = e.message?.takeIf { it.isNotBlank() } ?: "Something went wrong"
        val failed = d.copy(
            sending = false, schedule = null, updated = now(),
            failure = DraftFailure(message, posted, lastPosted, scheduledFor),
        )
        store.save(failed)
        set(failed, SendState.Failed(message))
        _events.tryEmit(SendEvent.Failed(failed, message))
        delay(FAILED_LINGER_MS)
    }

    private fun finish(id: String) {
        synchronized(this) { jobs.remove(id); go.remove(id) }
        _outgoing.update { l -> l.filter { it.draft.id != id } }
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
