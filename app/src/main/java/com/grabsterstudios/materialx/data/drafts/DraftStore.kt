package com.grabsterstudios.materialx.data.drafts

import com.grabsterstudios.materialx.model.TextStyleSpan
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

/** A photo, video or GIF kept with a draft: a file of the draft store's own (see [DraftStore.keep]). */
@Serializable
data class DraftMedia(val path: String, val mime: String, val alt: String = "")

/** One post of a draft (a thread has several). */
@Serializable
data class DraftSegment(
    val text: String = "",
    val styles: List<TextStyleSpan> = emptyList(),
    val media: List<DraftMedia> = emptyList(),
) {
    val isEmpty: Boolean get() = text.isBlank() && media.isEmpty()
}

/**
 * Why a draft didn't go out. [posted] parts of a thread did (the last one is [lastPostedId]):
 * sending it again picks up after them, replying to that post.
 */
@Serializable
data class DraftFailure(val message: String, val posted: Int = 0, val lastPostedId: String? = null)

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
) {
    /** The parts still to post: all of them, or those after a thread's posted ones. */
    val remaining: List<DraftSegment> get() = segments.filter { !it.isEmpty }.drop(failure?.posted ?: 0)
    val isEmpty: Boolean get() = segments.all { it.isEmpty }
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
    fun keep(input: java.io.InputStream, ext: String): File {
        mediaDir.mkdirs()
        val out = File(mediaDir, "${UUID.randomUUID()}.$ext")
        out.outputStream().use { input.copyTo(it) }
        return out
    }

    fun owns(path: String): Boolean = File(path).parentFile?.canonicalPath == mediaDir.canonicalPath

    /** Drafts left [Draft.sending] by an app that was closed mid-send become failed ones. */
    fun recoverInterrupted() {
        _drafts.value.filter { it.sending }.forEach { d ->
            save(d.copy(sending = false, failure = d.failure ?: DraftFailure("Interrupted before it finished sending")))
        }
    }

    private fun Draft.paths() = segments.flatMap { s -> s.media.map { it.path } }.toSet()

    private fun dropMedia(paths: Set<String>) {
        val stillUsed = _drafts.value.flatMap { it.paths() }.toSet()
        (paths - stillUsed).filter(::owns).forEach { File(it).delete() }
    }
}
