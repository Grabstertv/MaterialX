package com.grabsterstudios.materialx.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import com.materialkolor.PaletteStyle
import com.materialkolor.rememberDynamicColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

/**
 * Dynamic and Seed are the MaterialX palettes; X and the two Twitters are the brands' own looks.
 * New values go at the end: the name is what's saved.
 */
enum class ColorSource { Dynamic, Seed, X, Twitter, ClassicTwitter }
enum class DarkMode { System, Light, Dark }

/** User-chosen theme. Persisted by :app (DataStore). */
@Immutable
data class ThemeSettings(
    val source: ColorSource = ColorSource.Dynamic,
    val seed: Long = X_BLUE,
    val darkMode: DarkMode = DarkMode.System,
    val amoled: Boolean = false,
    val style: PaletteStyle = PaletteStyle.TonalSpot,
    /** -1.0 (reduced) … 0 (standard) … 0.5 (medium) … 1.0 (high). */
    val contrast: Double = 0.0,
    val expressiveMotion: Boolean = true,
    /** Allo's roundness (D33). */
    val fontShape: FontShape = FontShape.Round,
    /** App text size on top of the phone's own font size: 0.8 … 1.2. */
    val textScale: Float = 1f,
) {
    companion object {
        const val X_BLUE = 0xFF1D9BF0

        /** Seed presets shown in the color picker (the first one matches X's brand blue). */
        val presets: List<Long> = listOf(
            X_BLUE, 0xFF6750A4, 0xFF006A6A, 0xFF386A20, 0xFFB3261E, 0xFFE8710A,
            0xFFF9AB00, 0xFFD81B60, 0xFF8E24AA, 0xFF3949AB, 0xFF00897B, 0xFF5D4037,
        )
    }
}

@Composable
fun ThemeSettings.isDark(): Boolean = when (darkMode) {
    DarkMode.System -> isSystemInDarkTheme()
    DarkMode.Light -> false
    DarkMode.Dark -> true
}

/**
 * Root theme: Material 3 Expressive with expressive spring motion, a dynamic (wallpaper) or
 * seed-generated color scheme, optional pure-black surfaces, and animated color transitions.
 */
@Composable
fun MaterialXTheme(settings: ThemeSettings = ThemeSettings(), content: @Composable () -> Unit) {
    val dark = settings.isDark()
    val target = when (settings.source) {
        ColorSource.Dynamic -> {
            val ctx = LocalContext.current
            val base = if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
            if (dark && settings.amoled) base.amoled() else base
        }
        ColorSource.X -> BrandSchemes.x(dark)
        ColorSource.Twitter -> BrandSchemes.twitter(dark, settings.amoled)
        ColorSource.ClassicTwitter -> BrandSchemes.classicTwitter(dark, settings.amoled)
        ColorSource.Seed -> rememberDynamicColorScheme(
            seedColor = Color(settings.seed),
            isDark = dark,
            isAmoled = settings.amoled,
            style = settings.style,
            contrastLevel = settings.contrast,
        )
    }
    val reduced = rememberReducedMotion().value
    val screenReader = rememberScreenReader().value
    val motion = if (settings.expressiveMotion && !reduced) MotionScheme.expressive() else MotionScheme.standard()
    MaterialExpressiveTheme(
        colorScheme = animateColorScheme(target, motion.slowEffectsSpec()),
        motionScheme = motion,
        typography = alloTypography(settings.fontShape),
    ) {
        // Text size: scales on top of the system font scale, everywhere in the app.
        val density = LocalDensity.current
        val scaled = Density(density.density, density.fontScale * settings.textScale.coerceIn(0.8f, 1.2f))
        CompositionLocalProvider(
            LocalDensity provides scaled,
            LocalReducedMotion provides reduced,
            LocalScreenReader provides screenReader,
            LocalBrandInk provides (if (settings.source == ColorSource.X) BrandSchemes.xInk(dark) else null),
            content = content,
        )
    }
}

/**
 * What dims the page behind something in front of it (the composer, the open sidebar, sheets).
 * Darker than Material's 32 %, which on dark pages left the two hardly apart.
 */
@Composable
fun scrimColor(): Color {
    val scheme = MaterialTheme.colorScheme
    return scheme.scrim.copy(alpha = if (scheme.surface.luminance() < 0.5f) 0.65f else 0.5f)
}

private fun ColorScheme.amoled() = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0A0A0A),
    surfaceDim = Color.Black,
)

/** Animates every role so theme changes cross-fade with an effects spring instead of snapping. */
@Composable
private fun animateColorScheme(target: ColorScheme, spec: AnimationSpec<Color>): ColorScheme {
    @Composable fun a(c: Color): Color {
        val v by animateColorAsState(c, spec, label = "scheme")
        return v
    }
    return target.copy(
        primary = a(target.primary),
        onPrimary = a(target.onPrimary),
        primaryContainer = a(target.primaryContainer),
        onPrimaryContainer = a(target.onPrimaryContainer),
        inversePrimary = a(target.inversePrimary),
        secondary = a(target.secondary),
        onSecondary = a(target.onSecondary),
        secondaryContainer = a(target.secondaryContainer),
        onSecondaryContainer = a(target.onSecondaryContainer),
        tertiary = a(target.tertiary),
        onTertiary = a(target.onTertiary),
        tertiaryContainer = a(target.tertiaryContainer),
        onTertiaryContainer = a(target.onTertiaryContainer),
        background = a(target.background),
        onBackground = a(target.onBackground),
        surface = a(target.surface),
        onSurface = a(target.onSurface),
        surfaceVariant = a(target.surfaceVariant),
        onSurfaceVariant = a(target.onSurfaceVariant),
        surfaceTint = a(target.surfaceTint),
        inverseSurface = a(target.inverseSurface),
        inverseOnSurface = a(target.inverseOnSurface),
        error = a(target.error),
        onError = a(target.onError),
        errorContainer = a(target.errorContainer),
        onErrorContainer = a(target.onErrorContainer),
        outline = a(target.outline),
        outlineVariant = a(target.outlineVariant),
        scrim = a(target.scrim),
        surfaceBright = a(target.surfaceBright),
        surfaceDim = a(target.surfaceDim),
        surfaceContainer = a(target.surfaceContainer),
        surfaceContainerHigh = a(target.surfaceContainerHigh),
        surfaceContainerHighest = a(target.surfaceContainerHighest),
        surfaceContainerLow = a(target.surfaceContainerLow),
        surfaceContainerLowest = a(target.surfaceContainerLowest),
    )
}
