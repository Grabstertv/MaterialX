package com.grabsterstudios.materialx.ui.media

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * What the full-screen viewer needs from the window, and the window from it (D57):
 * - [inPip]: the activity is showing as a picture-in-picture window (set by MainActivity).
 * - [lightIcons]: a photo or video fills the screen, so the system bars want light icons over the
 *   black backdrop whatever the app's theme (MainActivity applies it).
 * - [toggle]: play / pause for the video showing, for the PiP window's button.
 */
object MediaWindow {
    const val ACTION_TOGGLE = "com.grabsterstudios.materialx.action.PIP_TOGGLE"

    var inPip by mutableStateOf(false)
    var lightIcons by mutableStateOf(false)
    @Volatile var toggle: (() -> Unit)? = null
}
