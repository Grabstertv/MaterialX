package com.grabsterstudios.materialx.designsystem

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * Hand-built schemes for people who prefer the original looks: today's X (white, or "Lights out"
 * black, with X blue), late Twitter (2021–23) and classic Twitter (2015–20). They map the brands'
 * own tokens onto Material roles so every component still reads correctly.
 */
internal object BrandSchemes {
    private val XBlue = Color(0xFF1D9BF0)
    private val TwitterBlue = Color(0xFF1DA1F2)

    /**
     * Today's x.com (colours read from the site, December 2026). Default is white with ink text
     * and X blue for the compose button, Post, links, the tab underline and switches; Follow
     * buttons are ink ([BrandInk]). Dark is always "Lights out": x.com has dropped Dim.
     */
    fun x(dark: Boolean): ColorScheme = if (!dark) lightColorScheme(
        primary = XBlue, onPrimary = Color.White,
        // A soft blue for highlights (open post, drawer header); the compose button stays solid
        // blue through [BrandInk.fab].
        primaryContainer = Color(0xFFE8F5FD), onPrimaryContainer = Color(0xFF0F1419),
        inversePrimary = Color(0xFF8ECDF8),
        secondary = Color(0xFF0F1419), onSecondary = Color.White,
        secondaryContainer = Color(0xFFEFF3F4), onSecondaryContainer = Color(0xFF0F1419),
        tertiary = Color(0xFFF91880), onTertiary = Color.White,
        tertiaryContainer = Color(0xFFFCE4EF), onTertiaryContainer = Color(0xFF8C0E48),
        background = Color.White, onBackground = Color(0xFF0F1419),
        surface = Color.White, onSurface = Color(0xFF0F1419),
        surfaceVariant = Color(0xFFEFF3F4), onSurfaceVariant = Color(0xFF536471),
        surfaceTint = XBlue,
        inverseSurface = Color(0xFF0F1419), inverseOnSurface = Color(0xFFE7E9EA),
        error = Color(0xFFF4212E), onError = Color.White,
        errorContainer = Color(0xFFFDE3E4), onErrorContainer = Color(0xFF8A0F17),
        outline = Color(0xFFCFD9DE), outlineVariant = Color(0xFFEFF3F4),
        surfaceBright = Color.White, surfaceDim = Color(0xFFEFF3F4),
        surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF7F9F9),
        surfaceContainer = Color(0xFFF7F9F9), surfaceContainerHigh = Color(0xFFEFF3F4),
        surfaceContainerHighest = Color(0xFFE7ECF0),
    ) else darkColorScheme(
        primary = XBlue, onPrimary = Color.White,
        primaryContainer = Color(0xFF0B2A3F), onPrimaryContainer = Color(0xFFE7E9EA),
        inversePrimary = Color(0xFF0C7ABF),
        secondary = Color(0xFFEFF3F4), onSecondary = Color(0xFF0F1419),
        secondaryContainer = Color(0xFF2F3336), onSecondaryContainer = Color(0xFFE7E9EA),
        tertiary = Color(0xFFF91880), onTertiary = Color.White,
        tertiaryContainer = Color(0xFF4A0D29), onTertiaryContainer = Color(0xFFFFB1D2),
        background = Color.Black, onBackground = Color(0xFFE7E9EA),
        surface = Color.Black, onSurface = Color(0xFFE7E9EA),
        surfaceVariant = Color(0xFF202327), onSurfaceVariant = Color(0xFF71767B),
        surfaceTint = XBlue,
        inverseSurface = Color(0xFFE7E9EA), inverseOnSurface = Color(0xFF0F1419),
        error = Color(0xFFF4212E), onError = Color.White,
        errorContainer = Color(0xFF5C0B10), onErrorContainer = Color(0xFFFFB3B6),
        outline = Color(0xFF536471), outlineVariant = Color(0xFF2F3336),
        surfaceBright = Color(0xFF202327), surfaceDim = Color.Black,
        surfaceContainerLowest = Color.Black, surfaceContainerLow = Color(0xFF080808),
        surfaceContainer = Color(0xFF16181C), surfaceContainerHigh = Color(0xFF1D1F23),
        surfaceContainerHighest = Color(0xFF26292D),
    )

    /** x.com's ink (Follow buttons, the selected tab's label) and its solid blue compose button. */
    fun xInk(dark: Boolean) = if (dark) BrandInk(Color(0xFFEFF3F4), Color(0xFF0F1419), Color(0xFFE7E9EA), XBlue, Color.White)
        else BrandInk(Color(0xFF0F1419), Color.White, Color(0xFF0F1419), XBlue, Color.White)

    /** Late Twitter (2021–23): white, X-blue buttons, Chirp-era greys; Dim navy or Lights out black. */
    fun twitter(dark: Boolean, amoled: Boolean): ColorScheme = if (!dark) lightColorScheme(
        primary = XBlue, onPrimary = Color.White,
        primaryContainer = XBlue, onPrimaryContainer = Color.White,
        inversePrimary = Color(0xFF8ECDF8),
        secondary = Color(0xFF0F1419), onSecondary = Color.White,
        secondaryContainer = Color(0xFFE1E8ED), onSecondaryContainer = Color(0xFF0F1419),
        tertiary = Color(0xFFF91880), onTertiary = Color.White,
        tertiaryContainer = Color(0xFFFCE4EF), onTertiaryContainer = Color(0xFF8C0E48),
        background = Color.White, onBackground = Color(0xFF0F1419),
        surface = Color.White, onSurface = Color(0xFF0F1419),
        surfaceVariant = Color(0xFFEFF3F4), onSurfaceVariant = Color(0xFF536471),
        surfaceTint = XBlue,
        inverseSurface = Color(0xFF0F1419), inverseOnSurface = Color(0xFFE7E9EA),
        error = Color(0xFFF4212E), onError = Color.White,
        errorContainer = Color(0xFFFDE3E4), onErrorContainer = Color(0xFF8A0F17),
        outline = Color(0xFFCFD9DE), outlineVariant = Color(0xFFEFF3F4),
        surfaceBright = Color.White, surfaceDim = Color(0xFFE7ECF0),
        surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF7F9F9),
        surfaceContainer = Color(0xFFF7F9F9), surfaceContainerHigh = Color(0xFFEFF3F4),
        surfaceContainerHighest = Color(0xFFE7ECF0),
    ) else {
        // "Lights out" is X's default dark; "Pure black" off gives X's Dim instead.
        if (amoled) darkColorScheme(
            primary = XBlue, onPrimary = Color.White,
            primaryContainer = XBlue, onPrimaryContainer = Color.White,
            inversePrimary = Color(0xFF0C7ABF),
            secondary = Color(0xFFEFF3F4), onSecondary = Color(0xFF0F1419),
            secondaryContainer = Color(0xFF2F3336), onSecondaryContainer = Color(0xFFE7E9EA),
            tertiary = Color(0xFFF91880), onTertiary = Color.White,
            tertiaryContainer = Color(0xFF4A0D29), onTertiaryContainer = Color(0xFFFFB1D2),
            background = Color.Black, onBackground = Color(0xFFE7E9EA),
            surface = Color.Black, onSurface = Color(0xFFE7E9EA),
            surfaceVariant = Color(0xFF202327), onSurfaceVariant = Color(0xFF71767B),
            surfaceTint = XBlue,
            inverseSurface = Color(0xFFE7E9EA), inverseOnSurface = Color(0xFF0F1419),
            error = Color(0xFFF4212E), onError = Color.White,
            errorContainer = Color(0xFF5C0B10), onErrorContainer = Color(0xFFFFB3B6),
            outline = Color(0xFF536471), outlineVariant = Color(0xFF2F3336),
            surfaceBright = Color(0xFF202327), surfaceDim = Color.Black,
            surfaceContainerLowest = Color.Black, surfaceContainerLow = Color(0xFF080808),
            surfaceContainer = Color(0xFF16181C), surfaceContainerHigh = Color(0xFF1D1F23),
            surfaceContainerHighest = Color(0xFF26292D),
        ) else dim(XBlue)
    }

    /** Classic Twitter (2015–20): Twitter blue, retweet green, like red, Dim navy in dark. */
    fun classicTwitter(dark: Boolean, amoled: Boolean): ColorScheme = if (!dark) lightColorScheme(
        primary = TwitterBlue, onPrimary = Color.White,
        primaryContainer = TwitterBlue, onPrimaryContainer = Color.White,
        inversePrimary = Color(0xFF8ED0FA),
        // Classic Twitter's retweet green and like red.
        secondary = Color(0xFF17BF63), onSecondary = Color.White,
        secondaryContainer = Color(0xFFD9F5E5), onSecondaryContainer = Color(0xFF0A5C2F),
        tertiary = Color(0xFFE0245E), onTertiary = Color.White,
        tertiaryContainer = Color(0xFFFBDDE6), onTertiaryContainer = Color(0xFF7A0F30),
        background = Color.White, onBackground = Color(0xFF14171A),
        surface = Color.White, onSurface = Color(0xFF14171A),
        surfaceVariant = Color(0xFFE6ECF0), onSurfaceVariant = Color(0xFF657786),
        surfaceTint = TwitterBlue,
        inverseSurface = Color(0xFF14171A), inverseOnSurface = Color(0xFFF5F8FA),
        error = Color(0xFFE0245E), onError = Color.White,
        errorContainer = Color(0xFFFBDDE6), onErrorContainer = Color(0xFF7A0F30),
        outline = Color(0xFFAAB8C2), outlineVariant = Color(0xFFE1E8ED),
        surfaceBright = Color.White, surfaceDim = Color(0xFFE1E8ED),
        surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF5F8FA),
        surfaceContainer = Color(0xFFF5F8FA), surfaceContainerHigh = Color(0xFFE6ECF0),
        surfaceContainerHighest = Color(0xFFE1E8ED),
    ) else if (amoled) twitter(dark = true, amoled = true).copy(
        primary = TwitterBlue, primaryContainer = TwitterBlue, surfaceTint = TwitterBlue,
        secondary = Color(0xFF17BF63), onSecondary = Color.White,
        tertiary = Color(0xFFE0245E), tertiaryContainer = Color(0xFF4A0D20),
    ) else dim(TwitterBlue).copy(
        secondary = Color(0xFF17BF63), onSecondary = Color.White,
        secondaryContainer = Color(0xFF1C4A33), onSecondaryContainer = Color(0xFFB9F0D1),
        tertiary = Color(0xFFE0245E), tertiaryContainer = Color(0xFF4F1527), onTertiaryContainer = Color(0xFFFFB3C8),
    )

    /** Twitter's "Dim": deep navy surfaces. */
    private fun dim(blue: Color) = darkColorScheme(
        primary = blue, onPrimary = Color.White,
        primaryContainer = blue, onPrimaryContainer = Color.White,
        inversePrimary = Color(0xFF0C7ABF),
        secondary = Color(0xFFF7F9F9), onSecondary = Color(0xFF15202B),
        secondaryContainer = Color(0xFF38444D), onSecondaryContainer = Color(0xFFF7F9F9),
        tertiary = Color(0xFFF91880), onTertiary = Color.White,
        tertiaryContainer = Color(0xFF4F1530), onTertiaryContainer = Color(0xFFFFB1D2),
        background = Color(0xFF15202B), onBackground = Color(0xFFF7F9F9),
        surface = Color(0xFF15202B), onSurface = Color(0xFFF7F9F9),
        surfaceVariant = Color(0xFF22303C), onSurfaceVariant = Color(0xFF8B98A5),
        surfaceTint = blue,
        inverseSurface = Color(0xFFF7F9F9), inverseOnSurface = Color(0xFF15202B),
        error = Color(0xFFF4212E), onError = Color.White,
        errorContainer = Color(0xFF5C1A22), onErrorContainer = Color(0xFFFFB3B6),
        outline = Color(0xFF536471), outlineVariant = Color(0xFF38444D),
        surfaceBright = Color(0xFF2C3640), surfaceDim = Color(0xFF10171E),
        surfaceContainerLowest = Color(0xFF10171E), surfaceContainerLow = Color(0xFF192734),
        surfaceContainer = Color(0xFF1E2732), surfaceContainerHigh = Color(0xFF22303C),
        surfaceContainerHighest = Color(0xFF2C3640),
    )
}
