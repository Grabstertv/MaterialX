package com.grabsterstudios.materialx.ui.lists

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.model.XList
import com.grabsterstudios.materialx.ui.common.compactCount
import com.grabsterstudios.materialx.ui.communities.Facepile
import com.grabsterstudios.materialx.ui.nav.ListKey
import com.grabsterstudios.materialx.ui.nav.LocalNavigator

/** "12 members · 3 followers" */
fun listCounts(l: XList): String = buildString {
    append("${compactCount(l.memberCount)} member${if (l.memberCount == 1L) "" else "s"}")
    if (l.subscriberCount > 0) append(" · ${compactCount(l.subscriberCount)} follower${if (l.subscriberCount == 1L) "" else "s"}")
}

/** A list's banner, or a tonal block with the list icon. */
@Composable
fun ListBanner(l: XList, modifier: Modifier = Modifier, shape: Shape) {
    Box(modifier.clip(shape).background(MaterialTheme.colorScheme.tertiaryContainer), contentAlignment = Alignment.Center) {
        if (l.bannerUrl != null) AsyncImage(l.bannerUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        else Icon(Icons.AutoMirrored.Filled.ListAlt, null, tint = MaterialTheme.colorScheme.onTertiaryContainer, modifier = Modifier.size(28.dp))
    }
}

/** Pin to / unpin from Home (X's own pins), a 48dp toggle that morphs its shape. */
@Composable
fun PinButton(l: XList, modifier: Modifier = Modifier) {
    val container = LocalAppContainer.current
    val nav = LocalNavigator.current
    val haptics = LocalHapticFeedback.current
    val pins by container.lists.pinned.collectAsStateWithLifecycle()
    val pinned = pins.any { it.id == l.id }
    IconToggleButton(
        checked = pinned,
        onCheckedChange = { pin ->
            haptics.performHapticFeedback(if (pin) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
            container.lists.setPinned(l, pin) { nav.showMessage(it) }
            nav.showMessage(if (pin) "Pinned to Home" else "Unpinned from Home")
        },
        shapes = IconButtonDefaults.toggleableShapes(),
        colors = IconButtonDefaults.filledTonalIconToggleButtonColors(),
        modifier = modifier,
    ) { Icon(if (pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin, if (pinned) "Unpin from Home" else "Pin to Home") }
}

/** A list in a column (Lists screen, search, "Add to list"): cookie banner, name, owner, counts. */
@Composable
fun ListRow(
    l: XList,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = { PinButton(l) },
) {
    val nav = LocalNavigator.current
    Surface(
        onClick = onClick ?: { nav.open(ListKey(l.id)) },
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.extraLarge,
        modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
    ) {
        Row(Modifier.padding(14.dp).heightIn(min = 64.dp), verticalAlignment = Alignment.CenterVertically) {
            ListBanner(l, Modifier.size(64.dp), MaterialShapes.Cookie9Sided.toShape())
            Column(Modifier.weight(1f).padding(start = 14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(l.name, style = MaterialTheme.typography.titleMediumEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (l.isPrivate) Icon(Icons.Outlined.Lock, "Private", Modifier.padding(start = 4.dp).size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                l.owner?.let {
                    Text("@${it.handle}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Facepile(l.facepile.take(3), Modifier.padding(end = 6.dp), size = 18.dp)
                    Text(listCounts(l), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                l.description?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            trailing?.invoke()
        }
    }
}

/** A pinned list in the strip at the top of the Lists screen. */
@Composable
fun PinnedListTile(l: XList, modifier: Modifier = Modifier) {
    val nav = LocalNavigator.current
    Surface(
        onClick = { nav.open(ListKey(l.id)) },
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shape = MaterialTheme.shapes.extraLarge,
        modifier = modifier,
    ) {
        Row(Modifier.padding(start = 6.dp, end = 16.dp, top = 6.dp, bottom = 6.dp).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            ListBanner(l, Modifier.size(44.dp), MaterialShapes.Cookie6Sided.toShape())
            Text(l.name, style = MaterialTheme.typography.titleSmallEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 10.dp))
        }
    }
}

/** True for lists the viewer owns. */
@Composable
fun isOwn(l: XList): Boolean {
    val me by LocalAppContainer.current.viewer.collectAsStateWithLifecycle()
    return me != null && l.owner?.id == me?.id
}

