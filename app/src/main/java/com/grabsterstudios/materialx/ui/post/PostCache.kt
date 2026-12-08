package com.grabsterstudios.materialx.ui.post

import android.util.LruCache
import com.grabsterstudios.materialx.model.Post

/**
 * Posts recently drawn on screen, by id. Opening one shows it straight away from here while its
 * thread loads (TweetDetail can be slow or need a retry), instead of an empty page with a spinner.
 */
object PostCache {
    private val posts = LruCache<String, Post>(600)

    fun put(post: Post) {
        posts.put(post.id, post)
        post.quoted?.let { posts.put(it.id, it) }
    }

    operator fun get(id: String): Post? = posts.get(id)
}
