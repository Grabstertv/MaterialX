package com.grabsterstudios.materialx.designsystem

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

/** The colours of a post's buttons (reply, repost, like…), which depend on the card they sit on (D89). */
@Immutable
data class ActionColors(
    /** A button at rest, and its icon and number. */
    val rest: Color, val onRest: Color,
    val repostOn: Color, val onRepostOn: Color,
    val likeOn: Color, val onLikeOn: Color,
    /** The card is itself in a container colour (the post open beside the feed). */
    val selected: Boolean = false,
) {
    /** On the way to [to], while a card is being picked or let go. */
    fun towards(to: ActionColors, t: Float) = ActionColors(
        lerp(rest, to.rest, t), lerp(onRest, to.onRest, t),
        lerp(repostOn, to.repostOn, t), lerp(onRepostOn, to.onRepostOn, t),
        lerp(likeOn, to.likeOn, t), lerp(onLikeOn, to.onLikeOn, t),
        selected = to.selected,
    )
}

/** On a feed card. [rest]: another resting tone, for cards that are a high surface themselves. */
fun ColorScheme.actionColors(rest: Color = surfaceContainerHighest) = ActionColors(
    rest, onSurfaceVariant, secondaryContainer, onSecondaryContainer, tertiaryContainer, onTertiaryContainer,
)

/**
 * On the highlighted card, which is a secondaryContainer: buttons at rest drop to the lowest
 * surface, and those that are on use the full colours, since the container ones are the same tone
 * as the card and vanished into it. The X and Twitter looks have brand greens and pinks that are
 * too light for a number on them: there the container pair is used the other way round.
 */
fun ColorScheme.actionColorsOnSelected(): ActionColors {
    val card = secondaryContainer
    fun strong(full: Color, onFull: Color, container: Color, onContainer: Color) =
        if (contrast(onFull, full) >= 4.5f && contrast(full, card) >= 3f) full to onFull else onContainer to container
    val (repost, onRepost) = strong(secondary, onSecondary, secondaryContainer, onSecondaryContainer)
    val (like, onLike) = strong(tertiary, onTertiary, tertiaryContainer, onTertiaryContainer)
    return ActionColors(surfaceContainerLowest, onSurfaceVariant, repost, onRepost, like, onLike, selected = true)
}

/** WCAG contrast between two solid colours, 1 to 21. */
internal fun contrast(a: Color, b: Color): Float {
    val x = a.luminance(); val y = b.luminance()
    return (maxOf(x, y) + 0.05f) / (minOf(x, y) + 0.05f)
}

/** What the post around it gives its buttons and badges; null = the feed card's. */
val LocalActionColors = compositionLocalOf<ActionColors?> { null }
