package com.grabsterstudios.materialx.designsystem

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight

/** Allo's ROND axis: 100 is the round, friendly cut (default), 0 the sharp one. */
enum class FontShape(val rond: Float) { Round(100f), Sharp(0f) }

/**
 * Allo (Josh Puckett, OFL 1.1, D33): a variable font with weight, optical size and roundness axes.
 * One family per optical size: headlines use the display cut (opsz 32), everything else the text cut (opsz 14).
 */
private fun allo(shape: FontShape, opsz: Float): FontFamily = FontFamily(
    listOf(300, 400, 500, 600, 700, 800, 900).map { w ->
        Font(
            R.font.allo_variable,
            weight = FontWeight(w),
            style = FontStyle.Normal,
            variationSettings = FontVariation.Settings(
                FontVariation.weight(w),
                FontVariation.Setting("opsz", opsz),
                FontVariation.Setting("ROND", shape.rond),
            ),
        )
    },
)

private val cache = HashMap<FontShape, Typography>()

/** Material's type scale (sizes, weights, emphasized variants) set in Allo. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
fun alloTypography(shape: FontShape): Typography = cache.getOrPut(shape) {
    val display = allo(shape, 32f)
    val text = allo(shape, 14f)
    val b = Typography()
    fun TextStyle.d() = copy(fontFamily = display)
    fun TextStyle.t() = copy(fontFamily = text)
    Typography(
        displayLarge = b.displayLarge.d(), displayMedium = b.displayMedium.d(), displaySmall = b.displaySmall.d(),
        headlineLarge = b.headlineLarge.d(), headlineMedium = b.headlineMedium.d(), headlineSmall = b.headlineSmall.d(),
        titleLarge = b.titleLarge.t(), titleMedium = b.titleMedium.t(), titleSmall = b.titleSmall.t(),
        bodyLarge = b.bodyLarge.t(), bodyMedium = b.bodyMedium.t(), bodySmall = b.bodySmall.t(),
        labelLarge = b.labelLarge.t(), labelMedium = b.labelMedium.t(), labelSmall = b.labelSmall.t(),
        displayLargeEmphasized = b.displayLargeEmphasized.d(), displayMediumEmphasized = b.displayMediumEmphasized.d(),
        displaySmallEmphasized = b.displaySmallEmphasized.d(),
        headlineLargeEmphasized = b.headlineLargeEmphasized.d(), headlineMediumEmphasized = b.headlineMediumEmphasized.d(),
        headlineSmallEmphasized = b.headlineSmallEmphasized.d(),
        titleLargeEmphasized = b.titleLargeEmphasized.t(), titleMediumEmphasized = b.titleMediumEmphasized.t(),
        titleSmallEmphasized = b.titleSmallEmphasized.t(),
        bodyLargeEmphasized = b.bodyLargeEmphasized.t(), bodyMediumEmphasized = b.bodyMediumEmphasized.t(),
        bodySmallEmphasized = b.bodySmallEmphasized.t(),
        labelLargeEmphasized = b.labelLargeEmphasized.t(), labelMediumEmphasized = b.labelMediumEmphasized.t(),
        labelSmallEmphasized = b.labelSmallEmphasized.t(),
    )
}
