package com.grabsterstudios.materialx.ui.nav

import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.navigation3.runtime.NavKey
import androidx.compose.ui.unit.dp
import com.grabsterstudios.materialx.model.Media
import com.grabsterstudios.materialx.ui.common.LinkHandler
import androidx.compose.ui.geometry.Rect
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow

/** Navigation actions available to every screen. */
interface Navigator : LinkHandler {
    fun open(key: NavKey)
    fun back()
    fun openDrawer()
    /** A snackbar; [action] adds a button (label to what it does). */
    fun showMessage(text: String, action: Pair<String, () -> Unit>? = null)

    override fun onMention(handle: String) = open(ProfileKey(handle))
    override fun onHashtag(tag: String) = open(SearchKey("#$tag"))
}

val LocalNavigator = staticCompositionLocalOf<Navigator> { error("No Navigator") }

/**
 * Full-screen media viewer state. Thumbnails report their window bounds by URL so the viewer can
 * grow out of the tapped one and shrink back into whichever item is showing when it closes (D18).
 */
@Stable
class MediaViewerState {
    var media by mutableStateOf<List<Media>>(emptyList())
        private set
    var index by mutableIntStateOf(0)
    var isOpen by mutableStateOf(false)
        private set

    /** True from opening until the closing animation has landed back on the thumbnail. */
    var showing by mutableStateOf(false)

    /** Unclipped window bounds of each thumbnail currently on screen, keyed by media URL. */
    val thumbBounds = mutableMapOf<String, Rect>()

    /** URL of the item currently shown full-screen; its thumbnail hides while the viewer is up. */
    val currentUrl: String? get() = if (showing) media.getOrNull(index)?.url else null

    // Shown from this very frame (the thumbnail hides as the viewer takes its place), so the
    // opening never waits a frame for an effect to flip it.
    fun open(items: List<Media>, start: Int) {
        media = items
        index = start
        isOpen = true
        showing = true
    }

    fun close() {
        isOpen = false
    }
}

val LocalMediaViewer = staticCompositionLocalOf { MediaViewerState() }
val LocalSharedTransition = compositionLocalOf<SharedTransitionScope?> { null }

/** Where a screen is drawn: alone (compact), or in the list / detail column of the two-pane layout. */
enum class PaneRole { Single, List, Detail }

val LocalPaneRole = compositionLocalOf { PaneRole.Single }

/** The post open in the detail column, highlighted in the list column (two-pane only). */
val LocalSelectedPostId = compositionLocalOf<String?> { null }

/**
 * Lets a screen ask the shell to hide its navigation chrome on the cover screen. Chat
 * conversations do, like a messaging app, so X's message box sits right at the bottom (D34).
 */
@Stable
class ChromeHost {
    var immersive by mutableStateOf(false)
    /** A web page's own sheet or dialog is open (XChat's new-message sheet...). */
    var dialog by mutableStateOf(false)
    val hidden get() = immersive || dialog
}

val LocalChromeHost = staticCompositionLocalOf { ChromeHost() }

/** Height of the floating bottom nav, added as bottom content padding so lists scroll under it. */
val LocalBottomInset = compositionLocalOf { 0.dp }

/** Emits a tab when the user taps the tab they're already on (scroll to top / refresh). */
val LocalTabReselect = staticCompositionLocalOf<SharedFlow<Tab>> { MutableSharedFlow() }
