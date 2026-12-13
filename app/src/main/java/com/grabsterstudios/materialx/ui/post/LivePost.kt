package com.grabsterstudios.materialx.ui.post

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.data.withLive
import com.grabsterstudios.materialx.model.Post

/**
 * [post] with its live numbers: while it's on screen, X pushes its likes, reposts and views as
 * they change. Recomposes only when this post's own numbers do.
 */
@Composable
fun livePost(post: Post): Post {
    val live = LocalAppContainer.current.liveCounts
    DisposableEffect(post.id) {
        live.watch(post)
        onDispose { live.unwatch(post) }
    }
    val all = live.counts.collectAsStateWithLifecycle()
    val mine by remember(post.id) { derivedStateOf { all.value[post.id] } }
    return post.withLive(mine)
}
