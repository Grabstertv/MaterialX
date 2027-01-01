package com.grabsterstudios.materialx.ui.media

import com.grabsterstudios.materialx.designsystem.Space
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.grabsterstudios.materialx.designsystem.ValueSlider
import android.content.Intent
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.draw.drawBehind
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.foundation.clickable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.navigationevent.NavigationEvent
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventHandler
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import coil3.compose.AsyncImage
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.data.MediaDownloader
import com.grabsterstudios.materialx.model.Media
import com.grabsterstudios.materialx.model.MediaType
import com.grabsterstudios.materialx.ui.common.durationLabel
import com.grabsterstudios.materialx.ui.nav.MediaViewerState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.os.SystemClock
import android.util.Rational
import android.view.LayoutInflater
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.style.TextOverflow
import com.grabsterstudios.materialx.R
import com.grabsterstudios.materialx.ui.common.rememberGestureProgress

private val THUMB_CORNER = 20.dp
/** Stalls shorter than this pass without a loading indicator, so it never flickers. */
private const val SPINNER_DELAY_MS = 250L

/**
 * Full-screen media (D18). One animation drives the whole transition: the current item grows out
 * of its thumbnail's exact bounds (clip, corners, scale) and on close shrinks back into whichever
 * thumbnail matches the item showing, starting from wherever a drag or back gesture left it.
 * Swipe between items, pinch / double-tap zoom, drag to dismiss, tap to show or hide the controls.
 * Back (including predictive back) always closes the viewer, never the page underneath.
 */
@Composable
fun MediaViewer(state: MediaViewerState) {
    val progress = remember { Animatable(0f) }
    val dragY = remember { Animatable(0f) }
    // Predictive back, written straight from the gesture (no coroutine per event).
    val backGesture = rememberGestureProgress()
    // A fling that closed the viewer: its speed carries into the closing animation.
    val flingClose = remember { floatArrayOf(0f) }
    val chrome = remember { mutableStateOf(true) }
    var zoomed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(state.isOpen) {
        if (state.isOpen) {
            state.showing = true
            chrome.value = true
            zoomed = false
            dragY.snapTo(0f); backGesture.snap(0f)
            progress.snapTo(0f)
            progress.animateTo(1f, spatial)
        } else if (state.showing) {
            chrome.value = false
            val v = flingClose[0]; flingClose[0] = 0f
            progress.animateTo(0f, spatial, initialVelocity = v)
            state.showing = false
            dragY.snapTo(0f); backGesture.snap(0f)
        }
    }

    // Light status and navigation bar icons while the black backdrop is mostly up (D57); the
    // app's own icon colours come back as it closes.
    val lightIcons by remember(state) { derivedStateOf { state.showing && progress.value > 0.5f } }
    LaunchedEffect(lightIcons) { MediaWindow.lightIcons = lightIcons }
    DisposableEffect(Unit) { onDispose { MediaWindow.lightIcons = false } }

    ViewerBackHandler(
        enabled = state.isOpen,
        onProgress = backGesture::follow,
        onCancel = { backGesture.animateTo(0f, spatial) },
        onBack = { state.close() },
    )

    if (!state.showing || state.media.isEmpty()) return

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        val density = LocalDensity.current
        val thumbCorner = with(density) { THUMB_CORNER.toPx() }
        val current = state.media.getOrNull(state.index) ?: state.media.first()
        val fit = fitSize(current, w, h)
        val window = Rect(0f, 0f, w, h)
        val thumb = state.thumbBounds[current.url]?.takeIf { it.width > 0f && it.overlaps(window) }

        // Everything that changes per frame is worked out inside the draw and layer lambdas below,
        // so the morph and drags never recompose the viewer.
        fun p() = progress.value
        fun back() = backGesture.value
        fun dragFrac() = (abs(dragY.value) / h).coerceIn(0f, 1f)
        // Where the item rests while open: shrinks a little as it's dragged or a back swipe pulls it.
        fun holdScale() = 1f - dragFrac() * 0.45f - back() * 0.12f
        fun backdrop() = (p() * (1f - dragFrac() * 1.8f) * (1f - back() * 0.5f)).coerceIn(0f, 1f)

        val sThumb = thumb?.let { max(it.width / fit.width, it.height / fit.height) } ?: 0.85f
        fun scale() = lerp(sThumb, holdScale(), p())
        fun tx() = thumb?.let { lerp(it.center.x - w / 2, 0f, p()) } ?: 0f
        fun ty() = lerp(thumb?.let { it.center.y - h / 2 } ?: 0f, dragY.value, p())
        // Visible region in the layer's own (unscaled) space: the thumbnail's box at p=0, everything at p=1.
        fun clipW() = thumb?.let { lerp(it.width / sThumb, w, p()) } ?: w
        fun clipH() = thumb?.let { lerp(it.height / sThumb, h, p()) } ?: h
        fun corner() = thumb?.let { lerp(thumbCorner / sThumb, 0f, p()) } ?: 0f
        fun contentAlpha() = if (thumb == null) p() else 1f

        Box(Modifier.fillMaxSize().drawBehind { drawRect(Color.Black.copy(alpha = backdrop())) })

        val pager = rememberPagerState(initialPage = state.index) { state.media.size }
        LaunchedEffect(pager) { snapshotFlow { pager.currentPage }.collect { state.index = it; zoomed = false } }
        val threshold = with(density) { 120.dp.toPx() }
        val open by remember(state) { derivedStateOf { state.isOpen && progress.value > 0.98f } }

        Box(
            Modifier.fillMaxSize()
                .graphicsLayer {
                    val s = scale()
                    scaleX = s; scaleY = s
                    translationX = tx(); translationY = ty()
                    alpha = contentAlpha()
                }
                .drawWithContent {
                    val corner = corner()
                    if (p() >= 0.999f && corner == 0f) drawContent()
                    else {
                        val clipW = clipW(); val clipH = clipH()
                        val l = (w - clipW) / 2; val t = (h - clipH) / 2
                        val path = Path().apply { addRoundRect(RoundRect(Rect(l, t, l + clipW, t + clipH), CornerRadius(corner))) }
                        clipPath(path) { this@drawWithContent.drawContent() }
                    }
                }
                .draggable(
                    rememberDraggableState { d -> scope.launch { dragY.snapTo(dragY.value + d) } },
                    Orientation.Vertical,
                    enabled = open && !zoomed,
                    onDragStopped = { v ->
                        // The finger's speed carries on: into the close (as progress per second
                        // toward the thumbnail) or into the spring back to the middle.
                        if (abs(dragY.value) > threshold || abs(v) > 2500f) {
                            flingClose[0] = -(abs(v) / h).coerceAtMost(6f)
                            state.close()
                        } else dragY.animateTo(0f, spatial, initialVelocity = v)
                    },
                ),
        ) {
            HorizontalPager(
                pager,
                modifier = Modifier.fillMaxSize(),
                pageSpacing = 16.dp,
                beyondViewportPageCount = 1,
                userScrollEnabled = open && !zoomed,
                key = { state.media[it].url },
            ) { page ->
                val m = state.media[page]
                val active = page == pager.currentPage && state.isOpen
                when (m.type) {
                    MediaType.Photo -> ZoomableImage(m, onZoom = { if (page == pager.currentPage) zoomed = it }, onTap = { chrome.value = !chrome.value })
                    else -> VideoPage(m, active, chrome)
                }
            }
        }

        // Controls: a top bar (close, position) with the download button over it, and the alt text,
        // faded with the backdrop. A picture-in-picture window shows the picture only.
        val pip = MediaWindow.inPip
        val chromeShown = chrome.value && open && !pip
        AnimatedVisibility(
            chromeShown,
            enter = fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()) + slideInVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) { -it / 2 },
            exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) + slideOutVertically(MaterialTheme.motionScheme.fastSpatialSpec()) { -it / 2 },
        ) {
            TopBar(state, pager.currentPage)
        }
        if (!pip && state.isOpen) {
            DownloadButton(
                current, chromeShown, snackbar,
                Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(end = Space.m, top = Space.s),
            )
        }
        current.altText?.takeIf { it.isNotBlank() && current.type == MediaType.Photo }?.let { alt ->
            AnimatedVisibility(
                chromeShown,
                enter = fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()), exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                // Three lines over the photo; tap for the whole description.
                var sheet by remember(alt) { mutableStateOf(false) }
                Text(
                    alt, color = Color.White, style = MaterialTheme.typography.bodyMedium,
                    maxLines = 3, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f))))
                        .clickable(onClickLabel = "Read image description") { sheet = true }
                        .navigationBarsPadding().padding(start = Space.l, end = Space.l, top = Space.xl, bottom = Space.l),
                )
                if (sheet) AltTextSheet(alt) { sheet = false }
            }
        }
        if (!pip) SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = Space.xxxl + Space.xl)) { com.grabsterstudios.materialx.designsystem.SwipeableSnackbar(it) { Snackbar(it) } }
    }
}

/** The video's shape for its PiP window, within what Android allows (2.39:1 either way). */
private fun pipRatio(m: Media): Rational {
    if (m.width <= 0 || m.height <= 0) return Rational(16, 9)
    val r = m.width.toFloat() / m.height
    return when {
        r > 2.39f -> Rational(239, 100)
        r < 1 / 2.39f -> Rational(100, 239)
        else -> Rational(m.width, m.height)
    }
}

/** The size an item takes when fitted (ContentScale.Fit) into the screen, centered. */
private fun fitSize(m: Media, w: Float, h: Float): Size {
    if (m.width <= 0 || m.height <= 0) return Size(w, h)
    val r = m.width.toFloat() / m.height
    return if (w / h > r) Size(h * r, h) else Size(w, w / r)
}

@Composable
private fun TopBar(state: MediaViewerState, page: Int) {
    val glass = IconButtonDefaults.filledIconButtonColors(containerColor = Color.Black.copy(alpha = 0.45f), contentColor = Color.White)
    Row(
        Modifier.fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent)))
            .statusBarsPadding().padding(horizontal = Space.m, vertical = Space.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilledIconButton(onClick = state::close, shapes = IconButtonDefaults.shapes(), colors = glass, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Filled.Close, "Close")
        }
        if (state.media.size > 1) {
            Surface(color = Color.Black.copy(alpha = 0.45f), contentColor = Color.White, shape = RoundedCornerShape(50), modifier = Modifier.padding(start = Space.s)) {
                Text("${page + 1} / ${state.media.size}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = Space.m, vertical = Space.s))
            }
        }
    }
}

private enum class SaveStep { Idle, Running, Saved }

/** How long the ✓ shows after a download lands. */
private const val SAVED_TICK_MS = 1500L
/** A download's ring while the controls are hidden: still there, but faint (D57). */
private const val FAINT_ALPHA = 0.35f

/**
 * Download (D50, D57): tap to save; while saving, a progress ring with a ✕ in the middle, and a tap
 * cancels. When it lands, a ✓ for a moment. With the controls hidden (full screen) the ring and the
 * ✓ stay up faintly instead of hiding, and don't take touches; otherwise it goes with the controls.
 */
@Composable
private fun DownloadButton(current: Media, chromeShown: Boolean, snackbar: SnackbarHostState, modifier: Modifier) {
    val container = LocalAppContainer.current
    if (!container.downloads.canSave(current)) return
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    // Not tied to the job: clearing it must not cut the snackbar or the tick short.
    val scope = rememberCoroutineScope()
    val motion = MaterialTheme.motionScheme
    val jobs by container.downloads.jobs.collectAsStateWithLifecycle()
    val job = jobs[current.url]
    var saved by remember(current.url) { mutableStateOf(false) }
    // Finished while this item is showing: say so here and let the job go.
    LaunchedEffect(job) {
        when (job) {
            is MediaDownloader.State.Done -> {
                container.downloads.clear(current.url)
                haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                saved = true
                scope.launch { delay(SAVED_TICK_MS); saved = false }
                scope.launch {
                    val r = snackbar.showSnackbar("Saved to ${job.saved.folder}", actionLabel = "Open", withDismissAction = true)
                    if (r == SnackbarResult.ActionPerformed) {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW).setDataAndType(job.saved.uri, job.saved.mime)
                                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }
                    }
                }
            }
            is MediaDownloader.State.Failed -> {
                container.downloads.clear(current.url)
                scope.launch { snackbar.showSnackbar(job.message) }
            }
            else -> Unit
        }
    }
    val running = job as? MediaDownloader.State.Running
    val step = when {
        saved -> SaveStep.Saved
        running != null -> SaveStep.Running
        else -> SaveStep.Idle
    }
    val shown = chromeShown || step != SaveStep.Idle
    val alpha by animateFloatAsState(
        when { !shown -> 0f; chromeShown -> 1f; else -> FAINT_ALPHA }, motion.defaultEffectsSpec(), label = "downloadAlpha",
    )
    if (alpha == 0f && !shown) return
    val glass = Color.Black.copy(alpha = 0.45f)
    val colors = IconButtonDefaults.filledIconButtonColors(
        containerColor = glass, contentColor = Color.White, disabledContainerColor = glass, disabledContentColor = Color.White,
    )
    val pct = running?.fraction?.let { (it * 100).toInt() }
    Box(contentAlignment = Alignment.Center, modifier = modifier.size(48.dp).graphicsLayer { this.alpha = alpha }) {
        FilledIconButton(
            onClick = {
                when (step) {
                    SaveStep.Idle -> container.downloads.start(current)
                    SaveStep.Running -> {
                        container.downloads.cancel(current.url)
                        haptics.performHapticFeedback(HapticFeedbackType.Reject)
                        scope.launch { snackbar.showSnackbar("Download cancelled") }
                    }
                    SaveStep.Saved -> Unit
                }
            },
            enabled = chromeShown,
            shapes = IconButtonDefaults.shapes(), colors = colors,
            modifier = Modifier.size(48.dp).semantics {
                contentDescription = when (step) {
                    SaveStep.Idle -> "Download"
                    SaveStep.Running -> if (pct == null) "Cancel download" else "Cancel download, $pct percent"
                    SaveStep.Saved -> "Saved"
                }
            },
        ) {
            AnimatedContent(
                step,
                transitionSpec = {
                    (fadeIn(motion.fastEffectsSpec()) + scaleIn(motion.fastSpatialSpec(), initialScale = 0.6f)) togetherWith
                        (fadeOut(motion.fastEffectsSpec()) + scaleOut(motion.fastSpatialSpec(), targetScale = 0.6f))
                },
                label = "downloadIcon",
            ) { s ->
                Icon(
                    when (s) {
                        SaveStep.Idle -> Icons.Outlined.Download
                        SaveStep.Running -> Icons.Filled.Close
                        SaveStep.Saved -> Icons.Filled.Check
                    },
                    null,
                )
            }
        }
        // A real progress ring around the button once the size is known; a wavy spinner only for
        // the moment before that; full when saved.
        if (step != SaveStep.Idle) {
            val f = if (step == SaveStep.Saved) 1f else running?.fraction
            if (f == null) CircularWavyProgressIndicator(Modifier.size(48.dp), color = Color.White, trackColor = Color.White.copy(alpha = 0.2f))
            else {
                val ring by animateFloatAsState(f, motion.defaultEffectsSpec(), label = "download")
                CircularWavyProgressIndicator(progress = { ring }, modifier = Modifier.size(48.dp), color = Color.White, trackColor = Color.White.copy(alpha = 0.2f))
            }
        }
    }
}

@Composable
private fun ZoomableImage(m: Media, onZoom: (Boolean) -> Unit, onTap: () -> Unit) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val onZoomNow by rememberUpdatedState(onZoom)
    val transform = rememberTransformableState { _, zoom, pan, _ ->
        scale = (scale * zoom).coerceIn(1f, 5f)
        offset = if (scale == 1f) Offset.Zero else offset + pan
        onZoomNow(scale > 1f)
    }
    AsyncImage(
        model = coil3.request.ImageRequest.Builder(LocalContext.current).data(m.url).placeholderMemoryCacheKey(com.grabsterstudios.materialx.data.PhotoSizes.loaded(m.previewUrl)).build(),
        contentDescription = m.altText,
        contentScale = ContentScale.Fit,
        modifier = Modifier.fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = {
                        scale = if (scale > 1f) 1f else 2.5f
                        if (scale == 1f) offset = Offset.Zero
                        onZoomNow(scale > 1f)
                    },
                )
            }
            .transformable(transform, canPan = { scale > 1f })
            .graphicsLayer { scaleX = scale; scaleY = scale; translationX = offset.x; translationY = offset.y },
    )
}

/**
 * Video: the picture fills the page and the controls sit at the bottom over a soft gradient, out
 * of the way. Tap shows or hides them (they hide themselves after 3 s while playing); double-tap
 * the left or right half to skip 10 s. GIFs loop silently with no controls.
 */
@OptIn(UnstableApi::class)
@Composable
private fun VideoPage(m: Media, active: Boolean, chrome: MutableState<Boolean>) {
    val container = LocalAppContainer.current
    val window = LocalWindowInfo.current.containerSize
    val item = remember(m.url) { container.videos.item(m, window.width, window.height) }
        ?: return ZoomableImage(m, onZoom = {}, onTap = { chrome.value = !chrome.value })
    val gif = m.type == MediaType.Gif
    val startedAt = remember(m.url) { SystemClock.elapsedRealtime() }
    val player = remember(m.url) {
        container.videos.player().apply {
            setMediaItem(item)
            repeatMode = if (gif) Player.REPEAT_MODE_ALL else Player.REPEAT_MODE_OFF
            if (gif) volume = 0f
            prepare()
        }
    }
    DisposableEffect(player) {
        val l = container.videos.fallBack(player, m, window.width, window.height)
        player.addListener(l)
        onDispose { player.removeListener(l) }
    }
    var buffering by remember(player) { mutableStateOf(true) }
    DisposableEffect(player) {
        val l = object : Player.Listener {
            override fun onPlaybackStateChanged(s: Int) { buffering = s == Player.STATE_BUFFERING || s == Player.STATE_IDLE }
            override fun onRenderedFirstFrame() {
                container.api.note("video ttff ${SystemClock.elapsedRealtime() - startedAt} ms ${if (item.localConfiguration?.mimeType == MimeTypes.APPLICATION_M3U8) "hls" else "mp4"}")
            }
        }
        player.addListener(l)
        onDispose { player.removeListener(l) }
    }
    var playing by remember { mutableStateOf(false) }
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(m.durationMs ?: 0L) }
    var muted by remember { mutableStateOf(gif) }
    var speed by remember { mutableFloatStateOf(1f) }
    var scrubbing by remember { mutableStateOf<Float?>(null) }
    var seekPill by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(active) { player.playWhenReady = active }

    // Leaving the app pauses the video (D57), unless it carries on in picture-in-picture; coming
    // back resumes it only if it was playing when you left.
    val foreground by container.foreground.collectAsStateWithLifecycle()
    val inPip = MediaWindow.inPip
    var resume by remember(player) { mutableStateOf(false) }
    LaunchedEffect(foreground, inPip) {
        if (!foreground && !inPip) {
            resume = resume || player.playWhenReady
            player.playWhenReady = false
        } else if (resume) {
            resume = false
            if (active) player.playWhenReady = true
        }
    }

    // Picture-in-picture (setting, off by default): a playing video goes into a small window when
    // you leave the app, with a play / pause button there.
    val pipOn by container.videoPip.collectAsStateWithLifecycle()
    val activity = LocalActivity.current
    val bounds = remember { android.graphics.Rect() }
    DisposableEffect(player, active) {
        if (active) MediaWindow.toggle = { player.playWhenReady = !player.playWhenReady }
        onDispose { if (active) MediaWindow.toggle = null }
    }
    DisposableEffect(activity, pipOn, active, playing, inPip, gif) {
        val a = activity
        if (a == null || !pipOn || !active || gif) return@DisposableEffect onDispose {}
        val pi = PendingIntent.getBroadcast(
            a, 0, Intent(MediaWindow.ACTION_TOGGLE).setPackage(a.packageName),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val label = if (playing) "Pause" else "Play"
        val action = RemoteAction(
            android.graphics.drawable.Icon.createWithResource(a, if (playing) R.drawable.ic_pip_pause else R.drawable.ic_pip_play),
            label, label, pi,
        )
        val params = PictureInPictureParams.Builder()
            .setAutoEnterEnabled(playing || inPip)
            .setAspectRatio(pipRatio(m))
            .setActions(listOf(action))
            .apply { if (!bounds.isEmpty) setSourceRectHint(bounds) }
            .build()
        runCatching { a.setPictureInPictureParams(params) }
        onDispose { runCatching { a.setPictureInPictureParams(PictureInPictureParams.Builder().setAutoEnterEnabled(false).build()) } }
    }
    DisposableEffect(player) {
        val l = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) { playing = isPlaying }
            override fun onPlaybackStateChanged(s: Int) {
                if (player.duration > 0) duration = player.duration
                if (s == Player.STATE_ENDED) chrome.value = true
            }
        }
        player.addListener(l)
        onDispose { player.removeListener(l); player.release() }
    }
    LaunchedEffect(player) { while (true) { position = player.currentPosition; delay(200) } }
    LaunchedEffect(chrome.value, playing, scrubbing) {
        if (chrome.value && playing && scrubbing == null && !gif) { delay(3000); chrome.value = false }
    }
    LaunchedEffect(seekPill) { if (seekPill != null) { delay(700); seekPill = null } }

    // The screen stays on while a video plays here (not for silent GIF loops), and goes back to
    // the user's timeout as soon as it pauses, ends or the page changes.
    val view = LocalView.current
    DisposableEffect(view, active, playing, gif) {
        if (active && playing && !gif) {
            view.keepScreenOn = true
            onDispose { view.keepScreenOn = false }
        } else onDispose {}
    }

    // Buffering: an expressive loading indicator, only for stalls longer than a blink.
    var stalled by remember(player) { mutableStateOf(false) }
    LaunchedEffect(buffering, active) {
        if (buffering && active) { delay(SPINNER_DELAY_MS); stalled = true } else stalled = false
    }

    // The poster holds the picture until the first video frame lands, so the grow-from-thumbnail
    // animation always has something to show instead of an empty surface.
    var firstFrame by remember(player) { mutableStateOf(false) }
    DisposableEffect(player) {
        val l = object : Player.Listener { override fun onRenderedFirstFrame() { firstFrame = true } }
        player.addListener(l)
        onDispose { player.removeListener(l) }
    }

    Box(Modifier.fillMaxSize()) {
        if (!firstFrame) {
            coil3.compose.AsyncImage(
                model = LocalContext.current.let { c -> remember(m.previewUrl) { com.grabsterstudios.materialx.data.PhotoSizes.request(c, m).build() } }, contentDescription = null,
                contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize(),
            )
        }
        // A TextureView-backed PlayerView: a SurfaceView ignores graphicsLayer scale and clip, which
        // made videos fade in full-size instead of growing out of their thumbnail.
        AndroidView(
            factory = {
                (LayoutInflater.from(it).inflate(R.layout.texture_player_view, android.widget.FrameLayout(it), false) as PlayerView).apply {
                    layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    this.player = player
                }
            },
            // Where the picture sits on screen: the PiP window grows out of exactly that.
            modifier = Modifier.fillMaxSize().onGloballyPositioned { c ->
                val b = c.boundsInWindow()
                val f = fitSize(m, b.width, b.height)
                val l = b.left + (b.width - f.width) / 2
                val t = b.top + (b.height - f.height) / 2
                bounds.set(l.toInt(), t.toInt(), (l + f.width).toInt(), (t + f.height).toInt())
            },
        )
        // Gestures sit above the video surface (a View would swallow them).
        Box(
            Modifier.fillMaxSize().pointerInput(gif) {
                detectTapGestures(
                    // GIFs too: without it, buttons a video before it had hidden never came back.
                    onTap = { chrome.value = !chrome.value },
                    onDoubleTap = { o ->
                        if (gif) return@detectTapGestures
                        val forward = o.x > size.width / 2
                        val target = (player.currentPosition + if (forward) 10_000 else -10_000).coerceIn(0, max(0L, player.duration))
                        player.seekTo(target)
                        seekPill = if (forward) "+10 s" else "−10 s"
                    },
                )
            },
        )
        AnimatedVisibility(
            stalled,
            enter = fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()) + scaleIn(MaterialTheme.motionScheme.fastSpatialSpec(), initialScale = 0.6f),
            exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) + scaleOut(MaterialTheme.motionScheme.fastSpatialSpec(), targetScale = 0.6f),
            modifier = Modifier.align(Alignment.Center),
        ) {
            ContainedLoadingIndicator(
                Modifier.size(64.dp).semantics { contentDescription = "Loading video" },
            )
        }
        AnimatedVisibility(seekPill != null, enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()) + scaleIn(MaterialTheme.motionScheme.fastSpatialSpec(), initialScale = 0.8f), exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) + scaleOut(MaterialTheme.motionScheme.fastSpatialSpec(), targetScale = 0.8f), modifier = Modifier.align(Alignment.Center)) {
            Surface(color = Color.Black.copy(alpha = 0.55f), contentColor = Color.White, shape = RoundedCornerShape(50)) {
                Text(seekPill.orEmpty(), style = MaterialTheme.typography.titleMediumEmphasized, modifier = Modifier.padding(horizontal = Space.m, vertical = Space.s))
            }
        }
        if (!gif) {
            AnimatedVisibility(
                chrome.value && active && !inPip,
                enter = fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()) + slideInVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) { it / 2 },
                exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) + slideOutVertically(MaterialTheme.motionScheme.fastSpatialSpec()) { it / 2 },
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                Column(
                    Modifier.fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.7f))))
                        .navigationBarsPadding().padding(start = Space.s, end = Space.s, top = Space.xxl, bottom = Space.m),
                ) {
                    val total = max(duration, 1L).toFloat()
                    ValueSlider(
                        value = scrubbing ?: (position / total).coerceIn(0f, 1f),
                        onValueChange = { scrubbing = it },
                        onValueChangeFinished = { scrubbing?.let { player.seekTo((it * total).toLong()) }; scrubbing = null },
                        colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White, inactiveTrackColor = Color.White.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = Space.s),
                    )
                    Spacer(Modifier.height(Space.s))
                    // Time on the left, play / pause in the centre under the progress bar (where a
                    // thumb reaches it), speed and sound on the right. Play / pause morphs between a
                    // circle (paused) and a rounded square (playing).
                    Box(Modifier.fillMaxWidth().padding(horizontal = Space.m)) {
                        val shown = scrubbing?.let { (it * total).toLong() } ?: position
                        Text(
                            "${durationLabel(shown) ?: "0:00"} / ${durationLabel(duration) ?: "0:00"}",
                            color = Color.White, style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.align(Alignment.CenterStart),
                        )
                        FilledIconToggleButton(
                            checked = playing,
                            onCheckedChange = {
                                if (player.playbackState == Player.STATE_ENDED) player.seekTo(0)
                                player.playWhenReady = !playing
                            },
                            shapes = IconButtonDefaults.toggleableShapes(),
                            colors = IconButtonDefaults.filledIconToggleButtonColors(
                                containerColor = Color.White, contentColor = Color.Black,
                                checkedContainerColor = Color.White.copy(alpha = 0.22f), checkedContentColor = Color.White,
                            ),
                            modifier = Modifier.align(Alignment.Center).size(64.dp),
                        ) { Icon(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (playing) "Pause" else "Play", Modifier.size(32.dp)) }
                        Row(Modifier.align(Alignment.CenterEnd), verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = {
                                speed = when (speed) { 1f -> 1.5f; 1.5f -> 2f; 2f -> 0.5f; else -> 1f }
                                player.setPlaybackSpeed(speed)
                            }) { Text("${if (speed % 1f == 0f) speed.toInt() else speed}×", color = Color.White, style = MaterialTheme.typography.labelLarge) }
                            FilledIconToggleButton(
                                checked = muted,
                                onCheckedChange = { muted = it; player.volume = if (it) 0f else 1f },
                                colors = IconButtonDefaults.filledIconToggleButtonColors(
                                    containerColor = Color.White.copy(alpha = 0.22f), contentColor = Color.White,
                                    checkedContainerColor = Color.White, checkedContentColor = Color.Black,
                                ),
                                modifier = Modifier.size(48.dp),
                            ) { Icon(if (muted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp, if (muted) "Unmute" else "Mute") }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Back handling at overlay priority on the same dispatcher NavDisplay uses, so while the viewer is
 * up a back gesture drives it ([onProgress]) and closes it, and never pops the page underneath.
 */
@Composable
private fun ViewerBackHandler(enabled: Boolean, onProgress: (Float) -> Unit, onCancel: () -> Unit, onBack: () -> Unit) {
    val owner = LocalNavigationEventDispatcherOwner.current ?: return
    val progress by rememberUpdatedState(onProgress)
    val cancel by rememberUpdatedState(onCancel)
    val complete by rememberUpdatedState(onBack)
    val handler = remember {
        object : NavigationEventHandler<NavigationEventInfo>(NavigationEventInfo.None, false) {
            override fun onBackStarted(event: NavigationEvent) = progress(0f)
            override fun onBackProgressed(event: NavigationEvent) = progress(min(event.progress, 1f))
            override fun onBackCancelled() = cancel()
            override fun onBackCompleted() = complete()
        }
    }
    LaunchedEffect(enabled) { handler.isBackEnabled = enabled }
    DisposableEffect(owner) {
        owner.navigationEventDispatcher.addHandler(handler, NavigationEventDispatcher.PRIORITY_OVERLAY)
        onDispose { handler.remove() }
    }
}
