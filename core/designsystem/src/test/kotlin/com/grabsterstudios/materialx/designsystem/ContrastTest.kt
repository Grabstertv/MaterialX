package com.grabsterstudios.materialx.designsystem

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamicColorScheme
import org.junit.Assert.assertTrue
import org.junit.Test

/** WCAG AA (D79): text 4.5:1 on what it's drawn on, icons and controls 3:1. */
class ContrastTest {
    private fun ratio(a: Color, b: Color): Float {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + 0.05f) / (lo + 0.05f)
    }

    private fun ColorScheme.surfaces() = mapOf(
        "surface" to surface, "low" to surfaceContainerLow, "container" to surfaceContainer,
        "high" to surfaceContainerHigh, "highest" to surfaceContainerHighest,
    )

    /** Post text and the quiet grey text, on every surface posts, menus and pills use. */
    private fun ColorScheme.bodyText(name: String) = surfaces().flatMap { (on, bg) ->
        listOf("onSurface" to onSurface, "onSurfaceVariant" to onSurfaceVariant).mapNotNull { (what, c) ->
            ratio(c, bg).takeIf { it < 4.5f }?.let { "$name: $what on $on is ${"%.2f".format(it)}" }
        }
    }

    private fun check(failures: List<String>) = assertTrue(failures.joinToString("\n"), failures.isEmpty())

    @Test fun `every preset, light and dark`() = check(buildList {
        for (seed in ThemeSettings.presets) for (dark in listOf(false, true)) for (amoled in listOf(false, true)) for (contrast in listOf(0.0, 0.5, 1.0)) {
            val s = dynamicColorScheme(seedColor = Color(seed), isDark = dark, isAmoled = amoled, style = PaletteStyle.TonalSpot, contrastLevel = contrast)
            val name = "${seed.toString(16)} dark=$dark amoled=$amoled contrast=$contrast"
            addAll(s.bodyText(name))
            listOf(
                Triple("primary button", s.onPrimary, s.primary), Triple("primaryContainer", s.onPrimaryContainer, s.primaryContainer),
                Triple("secondaryContainer", s.onSecondaryContainer, s.secondaryContainer), Triple("tertiaryContainer", s.onTertiaryContainer, s.tertiaryContainer),
                Triple("links", s.primary, s.surfaceContainer),
            ).forEach { (what, a, b) -> if (ratio(a, b) < 4.5f) add("$name: $what is ${"%.2f".format(ratio(a, b))}") }
            if (ratio(s.outline, s.surface) < 3f) add("$name: outline is ${"%.2f".format(ratio(s.outline, s.surface))}")
        }
    })

    /** The post open beside the feed: its text and links keep their colours on the tinted card. */
    @Test fun `the open post's card`() = check(buildList {
        for (seed in ThemeSettings.presets) for (style in listOf(PaletteStyle.TonalSpot, PaletteStyle.Monochrome)) for (dark in listOf(false, true)) {
            val s = dynamicColorScheme(seedColor = Color(seed), isDark = dark, isAmoled = false, style = style)
            listOf("text" to s.onSurface, "grey text" to s.onSurfaceVariant, "links" to s.primary).forEach { (what, c) ->
                val r = ratio(c, s.secondaryContainer)
                if (r < 4.5f) add("${seed.toString(16)} $style dark=$dark: $what is ${"%.2f".format(r)}")
            }
        }
    })

    /** The brand looks keep their own button blues; everything you read still has to be readable. */
    @Test fun `text in the brand looks`() = check(buildList {
        for (dark in listOf(false, true)) {
            addAll(BrandSchemes.x(dark).bodyText("X dark=$dark"))
            for (amoled in listOf(false, true)) {
                addAll(BrandSchemes.twitter(dark, amoled).bodyText("Twitter dark=$dark amoled=$amoled"))
                addAll(BrandSchemes.classicTwitter(dark, amoled).bodyText("Classic dark=$dark amoled=$amoled"))
            }
        }
    })
}
