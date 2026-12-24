package com.grabsterstudios.materialx.ui.post

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.grabsterstudios.materialx.LocalAppContainer
import kotlin.math.abs
import android.view.LayoutInflater
import androidx.compose.ui.platform.LocalDensity
import com.grabsterstudios.materialx.R
import com.grabsterstudios.materialx.ui.nav.LocalMediaViewer

/** How long a GIF must hold focus before it starts, so a fling past GIFs starts none of them. */
private const val SETTLE_MS = 150L

/**
 * A GIF playing in place in a list (muted, looping) over its poster. Only one plays (D57): the
 * one nearest the middle of the screen with most of it (60 %) showing, while the "Autoplay GIFs"
 * setting is on, the app is in the foreground and no full-screen photo or video covers it. Its
 * player is released the moment any of that stops, so scrolling past costs nothing.
 */
@OptIn(UnstableApi::class)
@Composable
fun InlineGif(videoUrl: String, modifier: Modifier = Modifier) {
    val container = LocalAppContainer.current
    val autoplay by container.autoplayGifs.collectAsStateWithLifecycle()
    val enabled = autoplay && !com.grabsterstudios.materialx.designsystem.LocalReducedMotion.current
    val foreground by container.foreground.collectAsStateWithLifecycle()
    val viewer = LocalMediaViewer.current
    val window = LocalWindowInfo.current.containerSize
    val hysteresis = with(LocalDensity.current) { 48.dp.toPx() }
    val owner = remember { Any() }
    DisposableEffect(owner) { onDispose { GifFocus.leave(owner, hysteresis) } }
    val wants = enabled && foreground && !viewer.showing && GifFocus.focused === owner
    var playing by remember { mutableStateOf(false) }
    LaunchedEffect(wants) {
        if (wants) { kotlinx.coroutines.delay(SETTLE_MS); playing = true } else playing = false
    }

    Box(
        modifier.fillMaxSize().onGloballyPositioned { c ->
            val b = c.boundsInWindow()
            val h = c.size.height.toFloat()
            val w = c.size.width.toFloat()
            val shownH = (minOf(b.bottom, window.height.toFloat()) - maxOf(b.top, 0f)).coerceAtLeast(0f)
            val shownW = (minOf(b.right, window.width.toFloat()) - maxOf(b.left, 0f)).coerceAtLeast(0f)
            val visible = h > 0 && w > 0 && shownH / h >= 0.6f && shownW / w >= 0.6f
            GifFocus.report(owner, if (visible) abs((b.top + h / 2) - window.height / 2f) else null, hysteresis)
        },
    ) {
        if (playing) GifPlayer(videoUrl)
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun GifPlayer(url: String) {
    val videos = LocalAppContainer.current.videos
    var firstFrame by remember(url) { mutableStateOf(false) }
    val player = remember(url) {
        videos.player().apply {
            setMediaItem(MediaItem.fromUri(url))
            repeatMode = Player.REPEAT_MODE_ALL
            volume = 0f
            playWhenReady = true
            prepare()
        }
    }
    DisposableEffect(player) {
        val l = object : Player.Listener { override fun onRenderedFirstFrame() { firstFrame = true } }
        player.addListener(l)
        onDispose { player.removeListener(l); player.release() }
    }
    // TextureView (not SurfaceView) so it clips to the card's rounded corners. The poster stays
    // visible underneath until the first frame lands.
    AndroidView(
        factory = {
            (LayoutInflater.from(it).inflate(R.layout.texture_player_view, android.widget.FrameLayout(it), false) as PlayerView).apply {
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                useController = false
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                this.player = player
            }
        },
        modifier = Modifier.fillMaxSize().graphicsLayer { alpha = if (firstFrame) 1f else 0f },
    )
}
