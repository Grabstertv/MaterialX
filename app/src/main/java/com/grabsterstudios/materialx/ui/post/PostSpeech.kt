package com.grabsterstudios.materialx.ui.post

import com.grabsterstudios.materialx.data.PostInteractions.PostState
import com.grabsterstudios.materialx.model.Media
import com.grabsterstudios.materialx.model.MediaType
import com.grabsterstudios.materialx.model.Post
import com.grabsterstudios.materialx.model.User
import com.grabsterstudios.materialx.model.Verification
import com.grabsterstudios.materialx.ui.common.compactCount
import com.grabsterstudios.materialx.ui.common.parseXDate
import java.time.Duration
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** What a screen reader says for a photo or video that has no description of its own. */
internal fun mediaLabel(media: List<Media>, index: Int): String {
    val m = media[index]
    val kind = when (m.type) { MediaType.Photo -> "Photo"; MediaType.Video -> "Video"; MediaType.Gif -> "GIF" }
    val place = if (media.size > 1) "$kind ${index + 1} of ${media.size}" else kind
    return if (m.altText.isNullOrBlank()) place else "$place: ${m.altText}"
}

/** "5 minutes ago", where the screen says "5m". */
internal fun spokenTime(raw: String?, now: ZonedDateTime = ZonedDateTime.now()): String {
    val t = parseXDate(raw) ?: return ""
    val d = Duration.between(t, now)
    return when {
        d.seconds < 60 -> "just now"
        d.toMinutes() < 60 -> count(d.toMinutes(), "minute") + " ago"
        d.toHours() < 24 -> count(d.toHours(), "hour") + " ago"
        else -> t.format(DateTimeFormatter.ofPattern(if (t.year == now.year) "MMMM d" else "MMMM d, yyyy", Locale.getDefault()))
    }
}

private fun count(n: Long, one: String) = if (n == 1L) "1 $one" else "${compactCount(n)} ${if (one == "reply") "replies" else one + "s"}"

/**
 * A whole post as one sentence list (D79): who, when, what, and its numbers. [text] is what's on
 * screen (the translation, when that's showing). With [hidden] (Zero Slop's reason) only who and why.
 */
internal fun postSpeech(
    post: Post, state: PostState, text: String = post.text, repostedBy: User? = null, context: String? = null,
    hidden: String? = null, now: ZonedDateTime = ZonedDateTime.now(),
): String = buildList {
    repostedBy?.let { add("${it.name} reposted") }
    context?.let { add(it) }
    add(post.author.name + if (post.author.verification != Verification.None) ", verified" else "")
    add("@${post.author.handle}")
    add(spokenTime(post.createdAt, now))
    if (hidden != null) { add("Hidden: $hidden"); return@buildList }
    post.inReplyToHandle?.let { add("Replying to @$it") }
    add(text.trim())
    if (post.media.isNotEmpty() && post.sensitive) add("Sensitive media")
    else post.media.indices.forEach { add(mediaLabel(post.media, it)) }
    post.poll?.let { p -> add("Poll: " + p.options.joinToString { it.label }) }
    if (post.spaceId != null) add("Space")
    if (post.media.isEmpty() && post.quoted == null) post.card?.let { c -> add("Link: " + (c.title ?: c.domain ?: c.url)) }
    post.quoted?.let { q -> add("Quoting ${q.author.name}: ${q.text.trim()}".trimEnd(' ', ':')) }
    post.communityNote?.let { add("Readers added context: ${it.trim()}") }
    if (post.replyCount > 0) add(count(post.replyCount, "reply"))
    if (state.repostCount > 0) add(count(state.repostCount, "repost"))
    if (state.likeCount > 0) add(count(state.likeCount, "like"))
    if (state.reposted) add("Reposted by you")
    if (state.liked) add("Liked by you")
    if (state.bookmarked) add("Bookmarked")
}.filter { it.isNotBlank() }.joinToString(". ")
