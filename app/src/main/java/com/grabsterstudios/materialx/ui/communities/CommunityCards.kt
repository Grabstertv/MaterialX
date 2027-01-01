package com.grabsterstudios.materialx.ui.communities

import com.grabsterstudios.materialx.ui.common.CardRow
import com.grabsterstudios.materialx.designsystem.Space
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.grabsterstudios.materialx.model.Community
import com.grabsterstudios.materialx.ui.common.compactCount
import com.grabsterstudios.materialx.ui.nav.CommunityKey
import com.grabsterstudios.materialx.ui.nav.LocalNavigator

/** "12.3K members · Topic" */
fun memberLine(c: Community): String = buildString {
    append(if (c.memberCount > 0) "${compactCount(c.memberCount)} member${if (c.memberCount == 1L) "" else "s"}" else "Community")
    c.topic?.let { append(" · ").append(it) }
}

/** A community's banner, or a tonal block with the groups icon when it has none. */
@Composable
fun CommunityBanner(c: Community, modifier: Modifier = Modifier, shape: Shape) {
    Box(modifier.clip(shape).background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
        if (c.bannerUrl != null) {
            AsyncImage(c.bannerUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else Icon(Icons.Filled.Groups, null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(32.dp))
    }
}

/** Overlapping member avatars. */
@Composable
fun Facepile(urls: List<String>, modifier: Modifier = Modifier, size: Dp = 28.dp) {
    if (urls.isEmpty()) return
    Box(modifier.width(size + (size * 0.65f) * (urls.size - 1))) {
        urls.forEachIndexed { i, url ->
            AsyncImage(
                url, null, contentScale = ContentScale.Crop,
                modifier = Modifier.offset(x = size * 0.65f * i).size(size).clip(CircleShape)
                    .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            )
        }
    }
}

/** A community in a list (Explore, search results): cookie-shaped banner, name, members, purpose. */
@Composable
fun CommunityRow(c: Community, modifier: Modifier = Modifier) {
    val nav = LocalNavigator.current
    CardRow(
        { nav.open(CommunityKey(c.id)) }, modifier,
        leading = { CommunityBanner(c, Modifier.size(56.dp), MaterialShapes.Cookie9Sided.toShape()) },
        trailing = if (!c.isMember) null else ({
            Surface(color = MaterialTheme.colorScheme.tertiaryContainer, contentColor = MaterialTheme.colorScheme.onTertiaryContainer, shape = CircleShape, modifier = Modifier.padding(end = Space.s)) {
                Text("Joined", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = Space.s, vertical = Space.xs))
            }
        }),
    ) {
        Text(c.name, style = MaterialTheme.typography.titleMediumEmphasized, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Facepile(c.facepile.take(3), Modifier.padding(end = Space.s), size = 20.dp)
            Text(memberLine(c), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        c.description?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** A compact tile for the "Your communities" strip. */
@Composable
fun CommunityTile(c: Community, modifier: Modifier = Modifier) {
    val nav = LocalNavigator.current
    Surface(
        onClick = { nav.open(CommunityKey(c.id)) },
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.extraLarge,
        modifier = modifier.width(168.dp),
    ) {
        Column {
            CommunityBanner(c, Modifier.fillMaxWidth().aspectRatio(2f).padding(Space.s), MaterialTheme.shapes.large)
            Text(
                c.name, style = MaterialTheme.typography.titleSmallEmphasized, maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = Space.m),
            )
            Text(
                memberLine(c), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = Space.m, end = Space.m, top = Space.xxs, bottom = Space.m),
            )
        }
    }
}
