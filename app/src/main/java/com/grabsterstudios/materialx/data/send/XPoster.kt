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
    private val premium: () -> Boolean,
) : Poster {
    override suspend fun upload(media: DraftMedia, onProgress: (Float?) -> Unit): String {
        val (bytes, mime) = withContext(Dispatchers.IO) { MediaPrep.read(context, Uri.fromFile(File(media.path)), media.mime) }
        val id = repo.uploadMedia(bytes, mime, onProgress)
        if (media.alt.isNotBlank()) runCatching { repo.setAltText(id, media.alt.trim()) }
        return id
    }

    override suspend fun pollCard(poll: DraftPoll): String = repo.createPollCard(poll.filled, poll.minutes)

    override suspend fun create(
        text: String, styles: List<TextStyleSpan>, replyTo: String?, quoteUrl: String?, mediaIds: List<String>,
        cardUri: String?, replyControl: ReplyControl,
    ): Post? {
        val body = text.trim()
        return repo.createPost(
            body, replyTo, quoteUrl, mediaIds, weightedLength(body) > 280,
            styles = if (premium()) Formatting.forBody(styles, text) else emptyList(),
            cardUri = cardUri,
            // Replies follow the conversation's own setting; X ignores a limit on them.
            replyControl = if (replyTo == null) replyControl else ReplyControl.Everyone,
        )
    }

    override suspend fun schedule(text: String, mediaIds: List<String>, at: Long, replaces: String?): String =
        repo.scheduleTweet(text, mediaIds, at, replaces)
}
