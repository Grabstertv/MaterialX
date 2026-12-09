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
        post.quoted?.let { posts.put(it.id, it); putUser(it.author) }
    }

    operator fun get(id: String): Post? = posts.get(id)

    /** Accounts seen on screen, by handle: a profile opens with them at once while it loads. */
    fun putUser(user: com.grabsterstudios.materialx.model.User) { if (user.handle.isNotBlank()) users.put(user.handle.lowercase(), user) }

    fun user(handle: String): com.grabsterstudios.materialx.model.User? = users.get(handle.lowercase())
}
