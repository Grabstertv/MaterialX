package com.grabsterstudios.materialx.data.drafts

import com.grabsterstudios.materialx.model.ReplyControl
import com.grabsterstudios.materialx.model.TextStyleSpan
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID
import java.io.InputStream

/** A photo, video or GIF kept with a draft: a file of the draft store's own (see [DraftStore.keep]). */
@Serializable
data class DraftMedia(val path: String, val mime: String, val alt: String = "")

/** A text poll: 2–4 [choices] (25 characters each on X), open for [minutes] (5 min to 7 days). */
@Serializable
data class DraftPoll(val choices: List<String> = listOf("", ""), val minutes: Int = DEFAULT_MINUTES) {
    /** Ready to post: at least two choices filled in, none too long. */
    val isComplete: Boolean
        get() = choices.count { it.isNotBlank() } >= 2 && choices.all { it.trim().length <= MAX_CHOICE } && minutes in MIN_MINUTES..MAX_MINUTES

    /** The filled-in choices, in order (empty fields between them are skipped). */
    val filled: List<String> get() = choices.map { it.trim() }.filter { it.isNotEmpty() }

    companion object {
        const val MAX_CHOICE = 25
        const val MAX_CHOICES = 4
        const val MIN_MINUTES = 5
        const val MAX_MINUTES = 7 * 24 * 60
        const val DEFAULT_MINUTES = 24 * 60
    }
}

/** One post of a draft (a thread has several). A post has media or a poll, never both. */
@Serializable
data class DraftSegment(
    val text: String = "",
    val styles: List<TextStyleSpan> = emptyList(),
    val media: List<DraftMedia> = emptyList(),
    val poll: DraftPoll? = null,
) {
    val isEmpty: Boolean get() = text.isBlank() && media.isEmpty() && poll == null
}

/**
 * A post held on the phone to go out at [at] (epoch ms), from the account [accountId]: what X
 * itself can't schedule (threads, replies…), see [ScheduleRoute].
 */
@Serializable
data class DraftSchedule(val at: Long, val accountId: String)

/**
 * Why a draft didn't go out. [posted] parts of a thread did (the last one is [lastPostedId]):
 * sending it again picks up after them, replying to that post.
 */
@Serializable
data class DraftFailure(
    val message: String, val posted: Int = 0, val lastPostedId: String? = null,
    /** It was being scheduled for this time (epoch ms): opening it picks the time up again. */
    val scheduledFor: Long? = null,
)

/**
 * A post, reply, quote or thread not sent yet, kept on the phone (D61). [sending]: handed to the
 * sender and not finished; found set at startup, the app was closed mid-send, so it's marked
 * failed rather than sent again (it may have partly gone out).
 */
@Serializable
data class Draft(
    val id: String = UUID.randomUUID().toString(),
    val created: Long = System.currentTimeMillis(),
    val updated: Long = created,
    val replyToId: String? = null,
    val replyToHandle: String? = null,
    val quoteId: String? = null,
    val quoteUrl: String? = null,
    val segments: List<DraftSegment> = listOf(DraftSegment()),
    val failure: DraftFailure? = null,
    val sending: Boolean = false,
    /** Who can reply, for every post of it. */
    val replyControl: ReplyControl = ReplyControl.Everyone,
    /** Set when it waits on the phone for its time (shown under Scheduled, not Drafts). */
    val schedule: DraftSchedule? = null,
    /** A template's name (templates only; empty = its first line). */
    val name: String = "",
    /** The post this changes (an edit), and the ids of its photos and videos that stay on it. */
    val editOf: String? = null,
    val keepMedia: List<String> = emptyList(),
    /**
     * The account it goes out from: set when another one is picked in the composer, and always once
     * it has been sent off, so trying again never changes accounts. Null = whichever is active (D88).
     */
    val accountId: String? = null,
    /** The rest of a thread that partly went out: it can only go on from the account that began it. */
    val continues: Boolean = false,
) {
    /** The parts still to post: all of them, or those after a thread's posted ones. */
    val remaining: List<DraftSegment> get() =
        if (keepMedia.isNotEmpty()) segments.take(1) // an edit left with only its photos
        else segments.filter { !it.isEmpty }.drop(failure?.posted ?: 0)
    val isEmpty: Boolean get() = segments.all { it.isEmpty } && keepMedia.isEmpty()
    val isThread: Boolean get() = segments.count { !it.isEmpty } > 1
}

/**
 * Drafts as JSON files in [dir] (one per draft), their media under `dir/media`. Small and
 * synchronous: a handful of drafts, written on a background dispatcher by the callers.
 */
class DraftStore(private val dir: File) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val mediaDir = File(dir, "media")
    private val _drafts = MutableStateFlow(load())

    /** Newest first. */
    val drafts: StateFlow<List<Draft>> = _drafts.asStateFlow()

    private fun load(): List<Draft> {
        dir.mkdirs()
        return dir.listFiles { f -> f.isFile && f.name.endsWith(".json") }.orEmpty()
            .mapNotNull { f -> runCatching { json.decodeFromString(Draft.serializer(), f.readText()) }.getOrNull() }
            .sortedByDescending { it.updated }
    }

    operator fun get(id: String): Draft? = _drafts.value.firstOrNull { it.id == id }

    @Synchronized
    fun save(draft: Draft) {
        dir.mkdirs()
        val tmp = File(dir, "${draft.id}.json.tmp")
        tmp.writeText(json.encodeToString(Draft.serializer(), draft))
        val target = File(dir, "${draft.id}.json")
        if (!tmp.renameTo(target)) { target.delete(); tmp.renameTo(target) }
        val before = _drafts.value.firstOrNull { it.id == draft.id }
        _drafts.value = (listOf(draft) + _drafts.value.filter { it.id != draft.id }).sortedByDescending { it.updated }
        // Media the draft no longer uses (removed in the composer) goes with it.
        before?.let { old -> dropMedia(old.paths() - draft.paths()) }
    }

    /** Removes the draft and the media files only it used. */
    @Synchronized
    fun delete(id: String) {
        val old = get(id) ?: run { File(dir, "$id.json").delete(); return }
        File(dir, "$id.json").delete()
        _drafts.value = _drafts.value.filter { it.id != id }
        dropMedia(old.paths())
    }

    /**
     * A copy of [source] that the store owns, for a draft's media (the composer's own files sit in
     * the cache, which Android may clear). A file already in the store is used as is.
     */
    fun keep(source: File, ext: String): File {
        if (source.parentFile?.canonicalPath == mediaDir.canonicalPath) return source
        mediaDir.mkdirs()
        val out = File(mediaDir, "${UUID.randomUUID()}.$ext")
        source.copyTo(out, overwrite = true)
        return out
    }

    /** Like [keep], from a stream (a picked or shared photo or video). */
    fun keep(input: InputStream, ext: String): File {
        mediaDir.mkdirs()
        val out = File(mediaDir, "${UUID.randomUUID()}.$ext")
        out.outputStream().use { input.copyTo(it) }
        return out
    }

    fun owns(path: String): Boolean = File(path).parentFile?.canonicalPath == mediaDir.canonicalPath

    /**
     * [draft] with every media file copied into this store (a template made from a draft), so
     * the two never share files. Files that are gone are left out.
     */
    fun adopt(draft: Draft): Draft = draft.copy(
        segments = draft.segments.map { s ->
            s.copy(media = s.media.mapNotNull { m ->
                val f = File(m.path)
                when {
                    owns(m.path) -> m
                    f.exists() -> m.copy(path = keep(f, f.extension.ifEmpty { "bin" }).path)
                    else -> null
                }
            })
        },
    )

    /** Drafts left [Draft.sending] by an app that was closed mid-send become failed ones. */
    fun recoverInterrupted() {
        _drafts.value.filter { it.sending }.forEach { d ->
            save(d.copy(sending = false, schedule = null, failure = d.failure ?: DraftFailure("Interrupted before it finished sending")))
        }
    }

    private fun Draft.paths() = segments.flatMap { s -> s.media.map { it.path } }.toSet()

    private fun dropMedia(paths: Set<String>) {
        val stillUsed = _drafts.value.flatMap { it.paths() }.toSet()
        (paths - stillUsed).filter(::owns).forEach { File(it).delete() }
    }
}
