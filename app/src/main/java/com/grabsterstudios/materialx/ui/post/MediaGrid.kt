package com.grabsterstudios.materialx.ui.post

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.grabsterstudios.materialx.model.Media
import com.grabsterstudios.materialx.model.MediaType
import com.grabsterstudios.materialx.ui.common.durationLabel
import com.grabsterstudios.materialx.ui.nav.LocalMediaViewer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.graphics.graphicsLayer

/** Posts with this many photos or more use the centred hero carousel. */
internal const val CENTERED_HERO_MIN = 3
private val CAROUSEL_HEIGHT = 240.dp
/** The side glimpses stay narrow so the photo in focus gets most of the width. */
private val GLIMPSE_MIN = 32.dp
private val GLIMPSE_MAX = 48.dp

/**
 * X's media layouts: 1 item at its own aspect ratio (clamped). Several, with the "Photo carousel"
 * setting (on by default): a carousel, the hero for 2 and the centred hero for 3 or more. Without
 * it, X's grids: 2 side by side, 3 as one large plus two stacked, 4 as a 2×2 grid. Thumbnails grow
 * into the full-screen viewer and back (D18).
 */
@Composable
fun MediaGrid(media: List<Media>, sensitive: Boolean, modifier: Modifier = Modifier, corner: Dp = 20.dp) {
    if (media.isEmpty()) return
    var revealed by rememberSaveable(media.first().url) { mutableStateOf(!sensitive) }
    val shape = RoundedCornerShape(corner)
    val gap = 4.dp
    Box(
        modifier.fillMaxWidth().clip(shape),
    ) {
        val cells = Modifier.then(if (revealed) Modifier else Modifier.blur(40.dp))
        val carousel = media.size > 1 && com.grabsterstudios.materialx.LocalAppContainer.current.mediaCarousel.collectAsState().value
        if (carousel) {
            // Several photos: an M3 carousel, so the one in focus gets real space and the others
            // grow as they're swiped in. Two: the hero with a narrow glimpse of the other. Three or
            // more: the centred hero, one large item between two narrow ones.
            val state = androidx.compose.material3.carousel.rememberCarouselState { media.size }
            val item: @Composable androidx.compose.material3.carousel.CarouselItemScope.(Int) -> Unit = { i ->
                MediaCell(media, i, Modifier.fillMaxSize().maskClip(RoundedCornerShape(corner)))
            }
            if (media.size >= CENTERED_HERO_MIN) {
                androidx.compose.material3.carousel.HorizontalCenteredHeroCarousel(
                    state = state,
                    itemSpacing = 6.dp,
                    minSmallItemWidth = GLIMPSE_MIN,
                    maxSmallItemWidth = GLIMPSE_MAX,
                    modifier = cells.fillMaxWidth().height(CAROUSEL_HEIGHT),
                    content = item,
                )
            } else {
                androidx.compose.material3.carousel.HorizontalMultiBrowseCarousel(
                    state = state,
                    preferredItemWidth = 300.dp,
                    itemSpacing = 6.dp,
                    minSmallItemWidth = GLIMPSE_MIN,
                    maxSmallItemWidth = GLIMPSE_MAX,
                    modifier = cells.fillMaxWidth().height(CAROUSEL_HEIGHT),
                    content = item,
                )
            }
        } else when (media.size) {
            1 -> {
                val m = media[0]
                val ratio = if (m.width > 0 && m.height > 0) (m.width.toFloat() / m.height).coerceIn(0.8f, 1.9f) else 16f / 9
                MediaCell(media, 0, cells.fillMaxWidth().aspectRatio(ratio))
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

@Composable
private fun MediaCell(media: List<Media>, index: Int, modifier: Modifier) {
    val m = media.getOrNull(index) ?: return
    val viewer = LocalMediaViewer.current
    androidx.compose.runtime.DisposableEffect(m.url) { onDispose { viewer.thumbBounds.remove(m.url) } }
    Box(
        modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .onGloballyPositioned { c ->
                val pos = c.positionInWindow()
                viewer.thumbBounds[m.url] = androidx.compose.ui.geometry.Rect(pos, androidx.compose.ui.geometry.Size(c.size.width.toFloat(), c.size.height.toFloat()))
            }
            // The item lifts out into the viewer, so its slot is empty while it's full-screen.
            .graphicsLayer { alpha = if (viewer.currentUrl == m.url) 0f else 1f }
            .clickable { viewer.open(media, index) },
    ) {
        AsyncImage(
            model = m.previewUrl,
            contentDescription = m.altText,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        when (m.type) {
            MediaType.Video -> {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary, modifier = Modifier.align(Alignment.Center).size(48.dp)) {
                    Icon(Icons.Filled.PlayArrow, "Play", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.padding(10.dp))
                }
                durationLabel(m.durationMs)?.let { Badge(it, Modifier.align(Alignment.BottomStart)) }
            }
            MediaType.Gif -> {
                m.videoUrl?.let { InlineGif(it) }
                Badge("GIF", Modifier.align(Alignment.BottomStart))
            }
            MediaType.Photo -> if (!m.altText.isNullOrBlank()) AltChip(m.altText!!, Modifier.align(Alignment.BottomStart))
        }
        com.grabsterstudios.materialx.ui.slop.SlopMediaChip(m.previewUrl, Modifier.align(Alignment.TopStart))
    }
}

/** "ALT" on a photo: its own touch target (not the photo's), opening the full description. */
@Composable
private fun AltChip(alt: String, modifier: Modifier) {
    var open by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    Box(
        modifier.size(48.dp)
            .clickable(onClickLabel = "Read image description") { open = true }
            .semantics { contentDescription = "Image description" },
        contentAlignment = Alignment.BottomStart,
    ) {
        Text(
            "ALT", color = Color.White, style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(8.dp).background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(4.dp)).padding(horizontal = 4.dp, vertical = 1.dp),
        )
    }
    if (open) com.grabsterstudios.materialx.ui.media.AltTextSheet(alt) { open = false }
}

@Composable
private fun Badge(text: String, modifier: Modifier) {
    Text(
        text, color = Color.White, style = MaterialTheme.typography.labelSmall,
        modifier = modifier.padding(8.dp).background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(4.dp)).padding(horizontal = 4.dp, vertical = 1.dp),
    )
}
