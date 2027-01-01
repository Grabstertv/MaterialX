package com.grabsterstudios.materialx.ui.post

import com.grabsterstudios.materialx.designsystem.Space
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.carousel.HorizontalMultiBrowseCarousel
import androidx.compose.material3.carousel.CarouselState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import com.grabsterstudios.materialx.data.PhotoSizes
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.model.Media
import com.grabsterstudios.materialx.model.MediaSizing
import com.grabsterstudios.materialx.model.MediaType
import com.grabsterstudios.materialx.ui.common.durationLabel
import com.grabsterstudios.materialx.ui.nav.LocalMediaViewer
import kotlinx.coroutines.launch
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import com.grabsterstudios.materialx.ui.media.AltTextSheet
import com.grabsterstudios.materialx.ui.slop.SlopMediaChip

/** Posts with this many items or more use the symmetric carousel. */
internal const val SYMMETRIC_MIN = 3
private val CAROUSEL_HEIGHT = 240.dp
private val ITEM_SPACING = 6.dp
/** The 2-item hero keeps a narrow glimpse so the item in focus gets most of the width. */
private val GLIMPSE_MIN = 32.dp
private val GLIMPSE_MAX = 48.dp
private val HERO_WIDTH = 300.dp
/** Width of each side glimpse in the symmetric carousel; both sides always match. */
private val SIDE_GLIMPSE = 44.dp
/** How far the uncropped blurred fill spills past an item, to cover a wider carousel hero. */
private const val FILL_OVERHANG = 1.6f
/** Uncropped media is never taller than this share of the window. */
private const val MAX_HEIGHT_SHARE = 0.8f

/**
 * X's media layouts: 1 item at its own aspect ratio. Several, with the "Photo carousel" setting
 * (on by default): a carousel, the hero for 2 and the looping symmetric carousel for 3 or more. Without
 * it, X's grids: 2 side by side, 3 as one large plus two stacked, 4 as a 2×2 grid. With
 * "Uncropped media" single items and carousels show each item whole (D51). Thumbnails grow into
 * the full-screen viewer and back (D18).
 */
@Composable
fun MediaGrid(media: List<Media>, sensitive: Boolean, modifier: Modifier = Modifier, corner: Dp = 20.dp) {
    if (media.isEmpty()) return
    var revealed by rememberSaveable(media.first().url) { mutableStateOf(!sensitive) }
    val shape = RoundedCornerShape(corner)
    val gap = 4.dp
    val container = LocalAppContainer.current
    val actual by container.mediaActual.collectAsStateWithLifecycle()
    val carousel = media.size > 1 && container.mediaCarousel.collectAsStateWithLifecycle().value
    val density = LocalDensity.current
    val maxHeight = with(density) { (LocalWindowInfo.current.containerSize.height * MAX_HEIGHT_SHARE).toDp() }
    BoxWithConstraints(modifier.fillMaxWidth().clip(shape)) {
        val cells = Modifier.then(if (revealed) Modifier else Modifier.blur(40.dp))
        val ratios = media.map(MediaSizing::ratio)
        fun heightFor(itemWidth: Dp): Dp =
            if (!actual) CAROUSEL_HEIGHT
            else MediaSizing.height(itemWidth.value, ratios, maxHeight.value).dp
        if (carousel && media.size >= SYMMETRIC_MIN) {
            val pageWidth = maxWidth - (SIDE_GLIMPSE + ITEM_SPACING) * 2
            SymmetricCarousel(media, corner, actual, cells.fillMaxWidth().height(heightFor(pageWidth)))
        } else if (carousel) {
            val heroWidth = minOf(HERO_WIDTH, maxWidth - GLIMPSE_MAX - ITEM_SPACING)
            HeroCarousel(media, corner, actual, cells.fillMaxWidth().height(heightFor(heroWidth)))
        } else when (media.size) {
            1 -> {
                val m = media[0]
                if (actual) {
                    MediaCell(media, 0, cells.fillMaxWidth().height(heightFor(maxWidth)), fit = true)
                } else {
                    val ratio = MediaSizing.ratio(m)?.coerceIn(0.8f, 1.9f) ?: (16f / 9)
                    MediaCell(media, 0, cells.fillMaxWidth().aspectRatio(ratio))
                }
            }
            2 -> Row(cells.fillMaxWidth().aspectRatio(16f / 9), horizontalArrangement = Arrangement.spacedBy(gap)) {
                MediaCell(media, 0, Modifier.weight(1f).fillMaxSize())
                MediaCell(media, 1, Modifier.weight(1f).fillMaxSize())
            }
            3 -> Row(cells.fillMaxWidth().aspectRatio(16f / 9), horizontalArrangement = Arrangement.spacedBy(gap)) {
                MediaCell(media, 0, Modifier.weight(1f).fillMaxSize())
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(gap)) {
                    MediaCell(media, 1, Modifier.weight(1f).fillMaxWidth())
                    MediaCell(media, 2, Modifier.weight(1f).fillMaxWidth())
                }
            }
            else -> Column(cells.fillMaxWidth().aspectRatio(16f / 9), verticalArrangement = Arrangement.spacedBy(gap)) {
                for (row in 0..1) Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    MediaCell(media, row * 2, Modifier.weight(1f).fillMaxSize())
                    MediaCell(media, row * 2 + 1, Modifier.weight(1f).fillMaxSize())
                }
            }
        }
        if (!revealed) {
            Surface(
                onClick = { revealed = true },
                color = Color.Black.copy(alpha = 0.35f),
                modifier = Modifier.matchParentSize(),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Icon(Icons.Outlined.VisibilityOff, null, tint = Color.White)
                    Text("Content warning · tap to show", color = Color.White, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

/** Two items: the M3 hero, one large item with a narrow glimpse of the other. */
@Composable
private fun HeroCarousel(media: List<Media>, corner: Dp, fit: Boolean, modifier: Modifier) {
    val key = media.first().url
    // Starts on the item this post's carousel showed last, anywhere (the card and its page, D69).
    val state = remember(key) { CarouselState(currentItem = MediaPositions.of(key, media.size)) { media.size } }
    LaunchedEffect(state, key) { snapshotFlow { state.currentItem }.collect { MediaPositions.byKey[key] = it } }
    val viewer = LocalMediaViewer.current
    // While the viewer is up, keep the item it shows in focus, so closing lands on it.
    LaunchedEffect(viewer, media) {
        snapshotFlow { viewer.currentUrl }.collect { url ->
            val i = media.indexOfFirst { it.url == url }
            if (i >= 0 && i != state.currentItem) state.scrollToItem(i)
        }
    }
    HorizontalMultiBrowseCarousel(
        state = state,
        preferredItemWidth = HERO_WIDTH,
        itemSpacing = ITEM_SPACING,
        minSmallItemWidth = GLIMPSE_MIN,
        maxSmallItemWidth = GLIMPSE_MAX,
        modifier = modifier,
    ) { i ->
        MediaCell(media, i, Modifier.fillMaxSize().maskClip(RoundedCornerShape(corner)), fit = fit, mask = { carouselItemDrawInfo.maskRect })
    }
}

/**
 * Three or more items, in the M3 carousel style (D51): the first item starts at the left edge as
 * a large hero with a narrow glimpse of the next, and you scroll right. Items in the middle sit
 * centred with an equal rounded glimpse on each side; the last ends at the right edge. Tap a side
 * item to bring it in; tap the hero to open it. While the viewer is up the carousel follows it,
 * and the hero reports its visible window, so closing shrinks exactly into it.
 */
@Composable
private fun SymmetricCarousel(media: List<Media>, corner: Dp, fit: Boolean, modifier: Modifier) {
    val n = media.size
    val key = media.first().url
    // Starts on the page this post's carousel showed last, anywhere (the card and its page, D69).
    val pager = remember(key) { PagerState(currentPage = MediaPositions.of(key, n)) { n } }
    LaunchedEffect(pager, key) { snapshotFlow { pager.settledPage }.collect { MediaPositions.byKey[key] = it } }
    val viewer = LocalMediaViewer.current
    val scope = rememberCoroutineScope()
    val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    LaunchedEffect(viewer, media) {
        snapshotFlow { viewer.currentUrl }.collect { url ->
            val i = media.indexOfFirst { it.url == url }
            if (i >= 0 && i != pager.currentPage) pager.scrollToPage(i)
        }
    }
    HorizontalPager(
        state = pager,
        contentPadding = PaddingValues(horizontal = SIDE_GLIMPSE + ITEM_SPACING),
        pageSpacing = ITEM_SPACING,
        beyondViewportPageCount = 1,
        flingBehavior = PagerDefaults.flingBehavior(pager, snapAnimationSpec = MaterialTheme.motionScheme.defaultSpatialSpec()),
        modifier = modifier,
    ) { page ->
        val front = page == pager.currentPage
        val window = remember { CarouselWindow() }
        MediaCell(
            media, page,
            Modifier.fillMaxSize().carouselWindow(pager, page, n, fit, corner, window),
            fit = fit,
            registerBounds = front,
            mask = { window.rect },
            onClick = if (front) null else ({ scope.launch { pager.animateScrollToPage(page, animationSpec = spatial) } }),
        )
    }
}

/**
 * Which item each post's carousel is on, by its first media URL: a card and its page share it, so
 * the picture you swiped to is the one that grows into the page and shrinks back into the card.
 */
internal object MediaPositions {
    val byKey = androidx.compose.runtime.mutableStateMapOf<String, Int>()
    fun of(key: String, count: Int): Int = (byKey[key] ?: 0).coerceIn(0, (count - 1).coerceAtLeast(0))
}

/** The part of a carousel page that's on screen, in the page's own coordinates. */
private class CarouselWindow { var rect = Rect.Zero }

/**
 * Draws a pager page through its window, the M3 carousel way: the part of the page inside the
 * carousel, with rounded corners, the picture centred in it (so it slides less than the page).
 * Side pages show just their glimpse. The first page also takes the empty edge space to its left
 * (the last, to its right), so the carousel starts and ends flush with a larger hero; that space
 * eases away as you scroll. A window wider than the page zooms the picture to cover it; uncropped
 * media stays whole, over its blurred fill (which overhangs the page).
 */
private fun Modifier.carouselWindow(
    pager: PagerState, page: Int, count: Int, fit: Boolean, corner: Dp, out: CarouselWindow,
): Modifier = drawWithContent {
    val w = size.width
    val pad = (SIDE_GLIMPSE + ITEM_SPACING).toPx()
    val step = w + ITEM_SPACING.toPx()
    val pos = pager.currentPage + pager.currentPageOffsetFraction
    val viewport = w + 2 * pad
    val pageLeft = pad + (page - pos) * step
    var l = pageLeft
    var r = pageLeft + w
    if (page == 0) l -= pad * (1f - pos).coerceIn(0f, 1f)
    if (page == count - 1) r += pad * (pos - (count - 2)).coerceIn(0f, 1f)
    val vl = l.coerceAtLeast(0f)
    val vr = r.coerceAtMost(viewport)
    if (vr - vl < 1f) { out.rect = Rect.Zero; return@drawWithContent }
    val left = vl - pageLeft
    val width = vr - vl
    out.rect = Rect(left, 0f, left + width, size.height)
    val radius = corner.toPx().coerceAtMost(width / 2f)
    val window = Path().apply {
        addRoundRect(RoundRect(left, 0f, left + width, size.height, CornerRadius(radius)))
    }
    clipPath(window) {
        val dx = left + width / 2f - w / 2f
        val zoom = if (width > w && !fit) width / w else 1f
        translate(left = dx) {
            scale(zoom, zoom, pivot = Offset(w / 2f, size.height / 2f)) { this@drawWithContent.drawContent() }
        }
    }
}

@Composable
private fun MediaCell(
    media: List<Media>,
    index: Int,
    modifier: Modifier,
    fit: Boolean = false,
    registerBounds: Boolean = true,
    /** The visible part of the item inside a masked carousel, in its own coordinates. */
    mask: (() -> Rect)? = null,
    onClick: (() -> Unit)? = null,
) {
    val m = media.getOrNull(index) ?: return
    val viewer = LocalMediaViewer.current
    if (registerBounds) DisposableEffect(m.url) { onDispose { viewer.thumbBounds.remove(m.url) } }
    val origin = remember { floatArrayOf(0f, 0f) }
    // At the size of this cell, or small on mobile data (D78).
    val context = LocalContext.current
    val picture = remember(m.previewUrl) { PhotoSizes.request(context, m).build() }
    Box(
        modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .then(
                if (!registerBounds) Modifier else Modifier.onGloballyPositioned { c ->
                    val pos = c.positionInWindow()
                    origin[0] = pos.x; origin[1] = pos.y
                    viewer.thumbBounds[m.url] = mask?.invoke()?.takeUnless { it.isEmpty }?.translate(pos)
                        ?: Rect(pos, Size(c.size.width.toFloat(), c.size.height.toFloat()))
                },
            )
            // A carousel's mask changes while it scrolls without a new layout: follow it at draw.
            .then(
                if (mask == null || !registerBounds) Modifier
                else Modifier.drawBehind { mask().takeUnless { it.isEmpty }?.let { viewer.thumbBounds[m.url] = it.translate(Offset(origin[0], origin[1])) } },
            )
            // The item lifts out into the viewer, so its slot is empty while it's full-screen.
            .graphicsLayer { alpha = if (registerBounds && viewer.currentUrl == m.url) 0f else 1f }
            .clickable { if (onClick != null) onClick() else viewer.open(media, index) },
    ) {
        if (fit) {
            // Uncropped: the whole picture over a soft, blurred fill of itself. The fill reaches past
            // the sides, so a carousel hero wider than its page (first and last) stays covered.
            AsyncImage(
                model = m.previewUrl, contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().overhang(FILL_OVERHANG).blur(24.dp).drawWithContent { drawContent(); drawRect(Color.Black.copy(alpha = 0.25f)) },
            )
        }
        AsyncImage(
            model = picture,
            contentDescription = mediaLabel(media, index),
            contentScale = if (fit) ContentScale.Fit else ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        when (m.type) {
            MediaType.Video -> {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary, modifier = Modifier.align(Alignment.Center).size(48.dp)) {
                    Icon(Icons.Filled.PlayArrow, "Play", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.padding(Space.s))
                }
                durationLabel(m.durationMs)?.let { Badge(it, Modifier.align(Alignment.BottomStart)) }
            }
            MediaType.Gif -> {
                m.videoUrl?.let { InlineGif(it) }
                Badge("GIF", Modifier.align(Alignment.BottomStart))
            }
            MediaType.Photo -> if (!m.altText.isNullOrBlank()) AltChip(m.altText!!, Modifier.align(Alignment.BottomStart))
        }
        SlopMediaChip(m.previewUrl, Modifier.align(Alignment.TopStart))
    }
}

/** "ALT" on a photo: its own touch target (not the photo's), opening the full description. */
@Composable
private fun AltChip(alt: String, modifier: Modifier) {
    var open by rememberSaveable { mutableStateOf(false) }
    Box(
        modifier.size(48.dp)
            .clickable(onClickLabel = "Read image description") { open = true }
            .semantics { contentDescription = "Image description" },
        contentAlignment = Alignment.BottomStart,
    ) {
        Text(
            "ALT", color = Color.White, style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(8.dp).background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(4.dp)).padding(horizontal = Space.xs, vertical = Space.xxs),
        )
    }
    if (open) AltTextSheet(alt) { open = false }
}

@Composable
private fun Badge(text: String, modifier: Modifier) {
    Text(
        text, color = Color.White, style = MaterialTheme.typography.labelSmall,
        modifier = modifier.padding(8.dp).background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(4.dp)).padding(horizontal = Space.xs, vertical = Space.xxs),
    )
}

/** Lays the element out [factor] times as wide as its slot, centred, spilling over both sides. */
private fun Modifier.overhang(factor: Float): Modifier = layout { measurable, constraints ->
    val wide = (constraints.maxWidth * factor).toInt()
    val p = measurable.measure(constraints.copy(minWidth = wide, maxWidth = wide))
    layout(constraints.maxWidth, p.height) { p.place((constraints.maxWidth - wide) / 2, 0) }
}
