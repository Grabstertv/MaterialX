package com.grabsterstudios.materialx.designsystem

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * A brand's colours for the few places it differs from Material's roles. x.com paints Follow
 * buttons and the selected tab's label in its text colour (ink), and its compose button in solid
 * blue while highlights stay soft. Null (every palette but X): use the Material roles as usual.
 */
data class BrandInk(
    val container: Color,
    val onContainer: Color,
    val selectedTab: Color,
    val fab: Color,
    val onFab: Color,
)

val LocalBrandInk = staticCompositionLocalOf<BrandInk?> { null }
