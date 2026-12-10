package com.grabsterstudios.materialx.ui.nav

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.navigation3.ui.LocalNavAnimatedContentScope

/**
 * Where the last profile was opened from, so the profile can expand out of that spot (and shrink
 * back into it) instead of sliding in like an ordinary page. An avatar tap also links that avatar
 * to the profile header with a shared element; other ways in (names, mentions) expand from the
 * centre.
 */
object ProfileOrigin {
    /** Pivot for the expand, as a fraction of the window. */
    var pivot by mutableStateOf(TransformOrigin.Center)
        private set

    /** Identity of the avatar that was tapped (null: opened some other way). */
    var avatarId by mutableStateOf<Any?>(null)
        private set

    private var armed = false

    fun fromAvatar(id: Any, pivotX: Float, pivotY: Float) {
        pivot = TransformOrigin(pivotX.coerceIn(0f, 1f), pivotY.coerceIn(0f, 1f))
        avatarId = id
        armed = true
    }

    /** Called by the navigator for every profile push: forgets the origin unless an avatar just set it. */
    fun consume() {
        if (!armed) { pivot = TransformOrigin.Center; avatarId = null }
        armed = false
    }
}

/** Shared element between the tapped avatar and the profile header (single-pane only). */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedProfileAvatar(handle: String, active: Boolean): Modifier {
    if (!active || LocalPaneRole.current != PaneRole.Single) return this
    if (com.grabsterstudios.materialx.ui.common.LocalBackGestureCommitted.current) return this
    val shared = LocalSharedTransition.current ?: return this
    val scope = LocalNavAnimatedContentScope.current
    // Opening only: on the way back the profile shrinks toward the avatar and fades as a whole
    // (with the avatar flying separately the page was hidden almost at once).
    if (scope.transition.targetState == androidx.compose.animation.EnterExitState.PostExit) return this
    return with(shared) {
        this@sharedProfileAvatar.sharedElement(rememberSharedContentState("profile-avatar:$handle"), animatedVisibilityScope = scope)
    }
}
