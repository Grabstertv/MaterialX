package com.grabsterstudios.materialx.ui.post

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import com.grabsterstudios.materialx.designsystem.LocalBrandInk
import com.grabsterstudios.materialx.model.Post
import com.grabsterstudios.materialx.ui.compose.ComposeRequest
import com.grabsterstudios.materialx.ui.compose.ComposeSource
import com.grabsterstudios.materialx.ui.compose.LocalCompose

/**
 * The floating button (D90): Reply while [replyTo] is the open post, else Post. It changes in
 * place, and the composer grows out of it either way. [expanded]: with its label (Reply only).
 */
@Composable
fun PostOrReplyButton(
    replyTo: Post?, expanded: Boolean, onPost: () -> Unit, modifier: Modifier = Modifier,
    /** The app's main compose button: where the composer opens from when nothing else was tapped. */
    main: Boolean = false,
) {
    val compose = LocalCompose.current
    val at = remember { arrayOfNulls<Rect>(1) }
    val shot = rememberGraphicsLayer()
    val motion = MaterialTheme.motionScheme
    val container = LocalBrandInk.current?.fab ?: MaterialTheme.colorScheme.primaryContainer
    val content = LocalBrandInk.current?.onFab ?: MaterialTheme.colorScheme.onPrimaryContainer
    ExtendedFloatingActionButton(
        onClick = {
            if (replyTo == null) onPost() else compose.open(
                ComposeRequest(replyTo = replyTo),
                // An exact copy of the button, label and all, turns into the composer.
                at[0]?.let { b -> ComposeSource(b, container, content, Icons.Outlined.ChatBubbleOutline, snapshot = shot, snapshotBounds = b, live = { at[0] }) },
            )
        },
        expanded = expanded && replyTo != null,
        icon = {
            AnimatedContent(
                replyTo != null, label = "post or reply",
                transitionSpec = {
                    (scaleIn(motion.fastSpatialSpec(), initialScale = 0.4f) + fadeIn(motion.fastEffectsSpec())) togetherWith
                        (scaleOut(motion.fastSpatialSpec(), targetScale = 0.4f) + fadeOut(motion.fastEffectsSpec()))
                },
            ) { reply -> if (reply) Icon(Icons.Outlined.ChatBubbleOutline, "Reply") else Icon(Icons.Filled.Edit, "Post") }
        },
        text = { Text("Reply") },
        containerColor = container, contentColor = content,
        modifier = modifier
            .onGloballyPositioned { at[0] = it.boundsInWindow(); if (main) compose.fabBounds = at[0] }
            .recordInto(shot),
    )
}
