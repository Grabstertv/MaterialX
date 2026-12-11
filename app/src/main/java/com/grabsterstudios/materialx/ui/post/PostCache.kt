package com.grabsterstudios.materialx.ui.post

import android.util.LruCache
import com.grabsterstudios.materialx.model.Post

/**
 * Posts recently drawn on screen, by id. Opening one shows it straight away from here while its
 * thread loads (TweetDetail can be slow or need a retry), instead of an empty page with a spinner.
 */
object PostCache {
    private val posts = LruCache<String, Post>(600)
    private val users = LruCache<String, com.grabsterstudios.materialx.model.User>(400)

    fun put(post: Post) {
        posts.put(post.id, post)
        putUser(post.author)
        countTags(post.text)
        post.quoted?.let { posts.put(it.id, it); putUser(it.author); countTags(it.text) }
    }

    // Hashtags seen in posts on screen, with how often: the composer suggests them (X no longer
    // answers hashtag typeahead). Case-insensitive; the spelling seen most recently is kept.
    private val tags = java.util.concurrent.ConcurrentHashMap<String, Pair<String, Int>>()
    private fun countTags(text: String) {
        if ('#' !in text) return
        com.grabsterstudios.materialx.ui.compose.ComposerText.entities(text)
            .filter { it.kind == com.grabsterstudios.materialx.ui.compose.EntityKind.Hashtag }
            .forEach { e ->
                val tag = text.substring(e.start, e.end)
                tags.merge(tag.lowercase(), tag to 1) { old, _ -> tag to old.second + 1 }
            }
        if (tags.size > 2000) tags.entries.sortedBy { it.value.second }.take(500).forEach { tags.remove(it.key) }
    }

    /** Seen hashtags starting with [prefix] (with its #), most frequent first. */
    fun hashtags(prefix: String, limit: Int = 10): List<String> {
        val p = prefix.lowercase()
        return tags.entries.filter { it.key.startsWith(p) && it.key != p }
            .sortedByDescending { it.value.second }.take(limit).map { it.value.first }
    }

    /** Accounts seen on screen whose handle or name starts with [prefix] (no @). */
    fun users(prefix: String, limit: Int = 8): List<com.grabsterstudios.materialx.model.User> {
        val p = prefix.lowercase()
        return users.snapshot().values.filter { it.handle.lowercase().startsWith(p) || it.name.lowercase().startsWith(p) }.take(limit)
    }

    operator fun get(id: String): Post? = posts.get(id)

    /** Accounts seen on screen, by handle: a profile opens with them at once while it loads. */
    fun putUser(user: com.grabsterstudios.materialx.model.User) { if (user.handle.isNotBlank()) users.put(user.handle.lowercase(), user) }

    fun user(handle: String): com.grabsterstudios.materialx.model.User? = users.get(handle.lowercase())
}
