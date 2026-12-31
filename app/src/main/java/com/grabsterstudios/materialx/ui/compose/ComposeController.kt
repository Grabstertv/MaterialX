package com.grabsterstudios.materialx.ui.compose

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Rect
import com.grabsterstudios.materialx.model.Post
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import com.grabsterstudios.materialx.data.drafts.Draft
import com.grabsterstudios.materialx.model.ScheduledTweet

/**
 * What the composer is for: a new post, a reply to [replyTo], or a quote of [quote]; [draft]: a
 * saved draft being picked up again (its reply and quote come with it when the posts can't be shown).
 */
data class ComposeRequest(
    val replyTo: Post? = null,
    val quote: Post? = null,
    val draft: Draft? = null,
    /** A post scheduled on X being changed (its text, time and media; D62). */
    val scheduled: ScheduledTweet? = null,
    /** The viewer's own post being changed on X (Premium, D82). */
    val edit: Post? = null,
)

/**
 * The button the composer opens from, as it looks: the window [bounds] of what you see of it,
 * [color] / [contentColor] (null = the compose button's own), its [icon] and corner radius
 * ([cornerPx], null = 16dp). The panel starts as an exact copy of it, so the tap visibly turns
 * into the composer. [snapshot]: the button as drawn (recorded live, over [snapshotBounds], its
 * whole node incl. touch padding), shown instead of the bare icon: count and all.
 */
data class ComposeSource(
    val bounds: Rect,
    val color: Color? = null,
    val contentColor: Color? = null,
    val icon: ImageVector = Icons.Filled.Edit,
    val cornerPx: Float? = null,
    val snapshot: GraphicsLayer? = null,
    val snapshotBounds: Rect? = null,
    /** The button's current [bounds], read every frame while the composer opens and closes. */
    val live: (() -> Rect?)? = null,
)

@Stable
class ComposeController {
    var request by mutableStateOf<ComposeRequest?>(null)
        private set

    /** The button the composer grows out of (and shrinks back into); null = low centre. */
    var source: ComposeSource? = null
        private set

    /** Opens out of [source], the button that was tapped (its bounds, colours and icon). */
    fun open(request: ComposeRequest = ComposeRequest(), source: ComposeSource? = null) {
        this.source = source
        this.request = request
    }

    /** Opens from the compose button's [bounds], so it morphs out of that shape. */
    fun openFrom(bounds: Rect?, request: ComposeRequest = ComposeRequest()) =
        open(request, bounds?.let { ComposeSource(it) })

    /** Switches what's being written (a draft picked from the list) without closing. */
    fun replace(request: ComposeRequest) { this.request = request }

    fun close() { request = null }

    /** The posts whose pages are open, as those pages know them: the floating button replies to the one on top. */
    val openPosts = androidx.compose.runtime.mutableStateMapOf<String, Post>()

    /** Where the compose button is; the FAB and rail report it as they lay out. */
    var fabBounds: Rect? = null
}

val LocalCompose = staticCompositionLocalOf { ComposeController() }
