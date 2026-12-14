package com.grabsterstudios.materialx.data.offline

import com.grabsterstudios.materialx.model.MediaType
import com.grabsterstudios.materialx.model.Post
import com.grabsterstudios.materialx.model.VideoVariant
import java.security.MessageDigest

/**
 * The pure rules behind "Keep offline" (D70): which files a post needs, how a URL maps to the
 * stored copy, what search sees, and how a typed search becomes an FTS query.
 */
object OfflineKeys {
    private val AVATAR_SIZE = Regex("""_(normal|bigger|mini|200x200|400x400)(\.\w+)$""")

    /**
     * One key for the same picture at any size: no scheme, no query (`?name=small` and
     * `?name=orig` are one photo) and avatars without their size suffix.
     */
    fun key(url: String): String {
        val bare = url.substringBefore('#').substringBefore('?').removePrefix("https://").removePrefix("http://")
        return AVATAR_SIZE.replace(bare) { it.groupValues[2] }
    }

    /** The key of a video's own file (its picture is keyed by [key] of the same URL). */
    fun videoKey(mediaUrl: String): String = "video:" + key(mediaUrl)

    /** A stable file name for [key]: hashed, with the extension when it has a short one. */
    fun fileName(key: String): String {
        val digest = MessageDigest.getInstance("SHA-1").digest(key.toByteArray())
            .joinToString("") { "%02x".format(it) }
        val ext = key.substringAfterLast('/').substringAfterLast('.', "").lowercase()
            .takeIf { it.length in 2..4 && it.all(Char::isLetterOrDigit) }
        return if (key.startsWith("video:")) "$digest.mp4" else if (ext != null) "$digest.$ext" else digest
    }

    /** One file to fetch: stored under [key], fetched from [download]. */
    data class Want(val key: String, val download: String, val video: Boolean = false)

    /** Every file [post] needs to show offline: avatars, pictures, link card images and videos. */
    fun wanted(post: Post, screenW: Int, screenH: Int): List<Want> {
        val out = LinkedHashMap<String, Want>()
        fun add(w: Want) { out.putIfAbsent(w.key, w) }
        fun picture(url: String?, large: Boolean) {
            if (url.isNullOrBlank()) return
            val base = url.substringBefore('?')
            val download = if (large && url.contains("pbs.twimg.com/media/") || url.contains("_video_thumb/") || url.contains("/amplify_video_thumb/")) "$base?name=large" else url
            add(Want(key(url), download))
        }
        fun of(p: Post) {
            p.author.avatarUrl?.let { add(Want(key(it), AVATAR_SIZE.replace(it) { m -> "_400x400" + m.groupValues[2] })) }
            p.media.forEach { m ->
                picture(m.previewUrl, large = true)
                if (m.type != MediaType.Photo) {
                    val file = VideoVariant.forScreen(m.variants, screenW, screenH)?.url ?: m.videoUrl?.takeUnless { it.contains(".m3u8") }
                    if (file != null) add(Want(videoKey(m.url), file, video = true))
                }
            }
            picture(p.card?.imageUrl, large = false)
        }
        listOfNotNull(post, post.repostOf, post.quoted, post.repostOf?.quoted).forEach(::of)
        return out.values.toList()
    }

    /** What search sees: the words, who wrote it, the quoted post, the link card and alt texts. */
    fun searchText(post: Post): String = buildList {
        fun of(p: Post) {
            add(p.text); add(p.author.name); add(p.author.handle)
            p.card?.let { c -> c.title?.let(::add); c.domain?.let(::add) }
            p.media.forEach { m -> m.altText?.let(::add) }
        }
        listOfNotNull(post.repostOf ?: post, (post.repostOf ?: post).quoted).forEach(::of)
    }.joinToString("\n")

    /**
     * A typed search as an FTS4 MATCH: every word must be there, as a prefix (`nas` finds NASA).
     * Anything that isn't a letter or digit splits words, so FTS syntax can't leak in. Null when
     * nothing searchable is left.
     */
    fun ftsQuery(typed: String): String? {
        val words = typed.split(Regex("""[^\p{L}\p{N}]+""")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return null
        // Lowercase: the index folds case anyway, and OR / AND / NOT / NEAR can't turn into operators.
        return words.joinToString(" ") { it.lowercase() + "*" }
    }
}
