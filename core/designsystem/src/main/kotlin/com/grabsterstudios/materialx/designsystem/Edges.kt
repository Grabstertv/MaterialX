package com.grabsterstudios.materialx.designsystem

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/**
 * Fades a horizontally scrolling row out at whichever edge has more to show, so chips running off
 * screen read as "there's more". Each fade eases in and out with the scroll position.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun Modifier.fadingEdges(state: ScrollableState, width: Dp = 28.dp): Modifier {
    val spec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    val start by animateFloatAsState(if (state.canScrollBackward) 1f else 0f, spec, label = "fadeStart")
    val end by animateFloatAsState(if (state.canScrollForward) 1f else 0f, spec, label = "fadeEnd")
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    return this
        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            val w = width.toPx().coerceAtMost(size.width / 3)
            val left = if (rtl) end else start
            val right = if (rtl) start else end
            if (left > 0f) drawRect(
                Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 1f - left), Color.Black), startX = 0f, endX = w),
                topLeft = Offset.Zero, size = size.copy(width = w), blendMode = BlendMode.DstIn,
            )
            if (right > 0f) drawRect(
                Brush.horizontalGradient(listOf(Color.Black, Color.Black.copy(alpha = 1f - right)), startX = size.width - w, endX = size.width),
                topLeft = Offset(size.width - w, 0f), size = size.copy(width = w), blendMode = BlendMode.DstIn,
            )
        }
}

/** A snackbar you can swipe away sideways (either way). */
@Composable
fun SwipeableSnackbar(data: SnackbarData, content: @Composable () -> Unit) {
    key(data) {
        val state = rememberSwipeToDismissBoxState()
        LaunchedEffect(state.currentValue) {
            if (state.currentValue != SwipeToDismissBoxValue.Settled) data.dismiss()
        }
        SwipeToDismissBox(state, backgroundContent = {}) { content() }
    }
}
