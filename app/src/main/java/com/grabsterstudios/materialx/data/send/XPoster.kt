package com.grabsterstudios.materialx.data.send

import android.content.Context
import android.net.Uri
import com.grabsterstudios.materialx.data.drafts.DraftMedia
import com.grabsterstudios.materialx.data.drafts.DraftPoll
import com.grabsterstudios.materialx.model.Post
import com.grabsterstudios.materialx.model.ReplyControl
import com.grabsterstudios.materialx.model.TextStyleSpan
import com.grabsterstudios.materialx.network.XRepository
import com.grabsterstudios.materialx.ui.compose.MediaPrep
import com.grabsterstudios.materialx.ui.compose.weightedLength
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import com.grabsterstudios.materialx.ui.compose.Formatting

/** [Poster] over X: media read and shrunk to X's limits, then uploaded; posts created as the composer did. */
class XPoster(
    private val context: Context,
    private val repo: XRepository,
    /** Premium accounts only: X refuses formatting from others. */
    private val premium: suspend () -> Boolean,
) : Poster {
    override suspend fun upload(media: DraftMedia, onProgress: (Float?) -> Unit): String {
        // Faster than 60 fps (slow motion, 90/120 fps modes): X refuses it, so convert it first.
        var source = File(media.path)
        var converted: File? = null
        val fps = if (media.mime.startsWith("video")) withContext(Dispatchers.IO) { VideoFit.frameRate(source) } else null
        if (fps != null) android.util.Log.d("XPoster", "video ${source.name}: $fps fps")
        if (VideoFit.tooFast(fps)) {
            onProgress(null)
            converted = File(context.cacheDir, "fit-${System.nanoTime()}.mp4")
            VideoFit.to60(context, source, converted)
            android.util.Log.d("XPoster", "converted to 60 fps: ${converted.length()} bytes, now ${VideoFit.frameRate(converted)} fps")
            source = converted
        }
        val (bytes, mime) = try {
            withContext(Dispatchers.IO) { MediaPrep.read(context, Uri.fromFile(source), if (converted != null) "video/mp4" else media.mime) }
        } finally { converted?.delete() }
        val id = repo.uploadMedia(bytes, mime, onProgress)
        if (media.alt.isNotBlank()) runCatching { repo.setAltText(id, media.alt.trim()) }
        return id
    }

    override suspend fun pollCard(poll: DraftPoll): String = repo.createPollCard(poll.filled, poll.minutes)

    override suspend fun create(
        text: String, styles: List<TextStyleSpan>, replyTo: String?, quoteUrl: String?, mediaIds: List<String>,
        cardUri: String?, replyControl: ReplyControl, editOf: String?,
    ): Post? {
        val body = text.trim()
        return repo.createPost(
            body, replyTo, quoteUrl, mediaIds, weightedLength(body) > 280,
            styles = if (styles.isNotEmpty() && premium()) Formatting.forBody(styles, text) else emptyList(),
            cardUri = cardUri,
            // Replies follow the conversation's own setting; X ignores a limit on them.
            replyControl = if (replyTo == null) replyControl else ReplyControl.Everyone,
            editOf = editOf,
        )
    }

    override suspend fun schedule(text: String, mediaIds: List<String>, at: Long, replaces: String?): String =
        repo.scheduleTweet(text, mediaIds, at, replaces)
}
