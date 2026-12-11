package com.grabsterstudios.materialx.ui.settings

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import com.materialkolor.PaletteStyle
import com.grabsterstudios.materialx.designsystem.ColorSource
import com.grabsterstudios.materialx.designsystem.ConnectedChoiceGroup
import com.grabsterstudios.materialx.designsystem.DarkMode
import com.grabsterstudios.materialx.designsystem.ThemeSettings

/** Appearance settings: color source, seed color, palette style, dark mode, AMOLED, contrast, motion. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThemeSettingsScreen(
    settings: ThemeSettings,
    onChange: ((ThemeSettings) -> ThemeSettings) -> Unit,
    onBack: () -> Unit,
) {
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text("Appearance") },
                subtitle = { Text("Material You, your way") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                },
                scrollBehavior = scroll,
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Section("Palette") {
                val materialX = settings.source == ColorSource.Dynamic || settings.source == ColorSource.Seed
                val twitter = settings.source == ColorSource.Twitter || settings.source == ColorSource.ClassicTwitter
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PaletteCard(
                        "MaterialX", listOf(Color(0xFF6750A4), Color(0xFFE8DEF8), Color(0xFF7D5260)),
                        selected = materialX, modifier = Modifier.weight(1f),
                    ) { if (!materialX) onChange { it.copy(source = ColorSource.Dynamic) } }
                    PaletteCard(
                        "X", listOf(Color(0xFF1D9BF0), Color(0xFF0F1419), Color(0xFFF91880)),
                        selected = settings.source == ColorSource.X, modifier = Modifier.weight(1f),
                    ) { onChange { it.copy(source = ColorSource.X) } }
                    PaletteCard(
                        "Twitter", listOf(Color(0xFF1D9BF0), Color(0xFF15202B), Color(0xFF00BA7C)),
                        selected = twitter, modifier = Modifier.weight(1f),
                    ) { if (!twitter) onChange { it.copy(source = ColorSource.Twitter) } }
                }
                if (twitter) {
                    // The last Twitter look before the rebrand, or the classic one before that.
                    Spacer(Modifier.height(16.dp))
                    ConnectedChoiceGroup(
                        options = listOf(ColorSource.Twitter, ColorSource.ClassicTwitter),
                        selected = settings.source,
                        onSelect = { s -> onChange { it.copy(source = s) } },
                        label = { if (it == ColorSource.Twitter) "2021–23" else "Classic" },
                    )
                }
                if (materialX) {
                    Spacer(Modifier.height(16.dp))
                    ConnectedChoiceGroup(
                        options = listOf(ColorSource.Dynamic, ColorSource.Seed),
                        selected = settings.source,
                        onSelect = { s -> onChange { it.copy(source = s) } },
                        label = { if (it == ColorSource.Dynamic) "Wallpaper" else "Custom" },
                    )
                }
                if (settings.source == ColorSource.Seed) {
                    Spacer(Modifier.height(16.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ThemeSettings.presets.forEach { seed ->
                            SeedSwatch(Color(seed), selected = seed == settings.seed) { onChange { it.copy(seed = seed) } }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    HueSlider(settings.seed) { seed -> onChange { it.copy(seed = seed) } }
                    Spacer(Modifier.height(16.dp))
                    Text("Palette style", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(PaletteStyle.TonalSpot, PaletteStyle.Vibrant, PaletteStyle.Expressive, PaletteStyle.Fidelity, PaletteStyle.Neutral, PaletteStyle.Monochrome)
                            .forEach { style ->
                                androidx.compose.material3.FilterChip(
                                    selected = settings.style == style,
                                    onClick = { onChange { it.copy(style = style) } },
                                    label = { Text(style.name) },
                                )
                            }
                    }
                }
            }
            Section("Theme") {
                ConnectedChoiceGroup(
                    options = DarkMode.entries,
                    selected = settings.darkMode,
                    onSelect = { m -> onChange { it.copy(darkMode = m) } },
                    label = { it.name },
                )
                // X's dark is always Lights out (x.com dropped Dim), so it has no switch.
                if (settings.source != ColorSource.X) ListItem(
                    headlineContent = { Text(if (settings.source == ColorSource.Dynamic || settings.source == ColorSource.Seed) "Pure black" else "Lights out") },
                    supportingContent = {
                        Text(
                            if (settings.source == ColorSource.Dynamic || settings.source == ColorSource.Seed) "True black surfaces in dark theme (AMOLED)"
                            else "Black in dark theme. Off uses Dim (navy).",
                        )
                    },
                    trailingContent = { Switch(settings.amoled, { v -> onChange { it.copy(amoled = v) } }) },
                    colors = androidx.compose.material3.ListItemDefaults.colors(containerColor = Color.Transparent),
                )
                if (settings.source == ColorSource.Seed) {
                    Text("Contrast", style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = settings.contrast.toFloat(),
                        onValueChange = { v -> onChange { it.copy(contrast = v.toDouble()) } },
                        valueRange = 0f..1f,
                        steps = 1,
                    )
                }
            }
            Section("Font") {
                // A live sample in the chosen cut: Allo's roundness axis (D33).
                Text(
                    "Hello from MaterialX",
                    style = MaterialTheme.typography.headlineMediumEmphasized,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
                Text(
                    "Allo by Josh Puckett. Round is soft and friendly; Sharp is crisp and squared off.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 12.dp),
                )
                ConnectedChoiceGroup(
                    options = com.grabsterstudios.materialx.designsystem.FontShape.entries,
                    selected = settings.fontShape,
                    onSelect = { f -> onChange { it.copy(fontShape = f) } },
                    label = { it.name },
                )
            }
            Section("Text size") {
                // The sample follows the slider live; the app takes the size when the slider is let go.
                var scale by androidx.compose.runtime.remember(settings.textScale) { androidx.compose.runtime.mutableFloatStateOf(settings.textScale) }
                val density = androidx.compose.ui.platform.LocalDensity.current
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(
                        density.density, density.fontScale / settings.textScale * scale,
                    ),
                ) {
                    Column(Modifier.padding(bottom = 8.dp)) {
                        Text("MaterialX", style = MaterialTheme.typography.titleMediumEmphasized)
                        Text(
                            "Posts, names and buttons all follow this size, on top of your phone's own font size.",
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("A", style = MaterialTheme.typography.labelLarge)
                    androidx.compose.material3.Slider(
                        value = scale,
                        onValueChange = { scale = (Math.round(it * 20) / 20f) },
                        onValueChangeFinished = { onChange { t -> t.copy(textScale = scale) } },
                        valueRange = 0.8f..1.2f,
                        steps = 7,
                        modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                    )
                    Text("A", style = MaterialTheme.typography.titleLarge)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${Math.round(scale * 100)}%", style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f),
                    )
                    androidx.compose.material3.TextButton(
                        onClick = { scale = 1f; onChange { t -> t.copy(textScale = 1f) } },
                        enabled = scale != 1f,
                    ) { Text("Reset") }
                }
            }
            Section("Motion") {
                ListItem(
                    headlineContent = { Text("Expressive motion") },
                    supportingContent = { Text("Bouncy spring physics. Turn off for calmer, standard motion.") },
                    trailingContent = { Switch(settings.expressiveMotion, { v -> onChange { it.copy(expressiveMotion = v) } }) },
                    colors = androidx.compose.material3.ListItemDefaults.colors(containerColor = Color.Transparent),
                )
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = MaterialTheme.shapes.extraLarge,
        modifier = Modifier.fillMaxWidth().animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec()),
    ) {
        Column(Modifier.padding(20.dp)) {
            Text(title, style = MaterialTheme.typography.titleMediumEmphasized, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

/** A palette choice: three overlapping swatches and a name; the selected card fills and squares up. */
@Composable
private fun PaletteCard(name: String, swatches: List<Color>, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val corner by animateDpAsState(if (selected) 16.dp else 28.dp, MaterialTheme.motionScheme.fastSpatialSpec(), label = "corner")
    androidx.compose.material3.Surface(
        onClick = onClick,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(corner),
        color = if (selected) scheme.secondaryContainer else scheme.surfaceContainerHighest,
        contentColor = if (selected) scheme.onSecondaryContainer else scheme.onSurface,
        modifier = modifier.height(96.dp),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Row(horizontalArrangement = Arrangement.spacedBy((-10).dp)) {
                swatches.forEach { c ->
                    Box(Modifier.size(28.dp).clip(CircleShape).background(c).border(2.dp, if (selected) scheme.secondaryContainer else scheme.surfaceContainerHighest, CircleShape))
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (selected) Icon(Icons.Filled.Check, null, Modifier.size(18.dp).padding(end = 4.dp))
                Text(name, style = MaterialTheme.typography.titleSmallEmphasized, maxLines = 1)
            }
        }
    }
}

/** A color dot; the selected one morphs into a cookie shape with a check. */
@Composable
private fun SeedSwatch(color: Color, selected: Boolean, onClick: () -> Unit) {
    val size by animateDpAsState(if (selected) 52.dp else 44.dp, MaterialTheme.motionScheme.fastSpatialSpec(), label = "swatch")
    val shape = if (selected) MaterialShapes.Cookie9Sided.toShape() else CircleShape
    Box(
        Modifier.size(52.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(size).clip(shape).background(color)
                .border(if (selected) 3.dp else 0.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f), shape)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) Icon(Icons.Filled.Check, null, tint = Color.White)
        }
    }
}

/** Free hue picker: any color via a hue slider at fixed saturation/value. */
@Composable
private fun HueSlider(seed: Long, onSeed: (Long) -> Unit) {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(seed.toInt(), hsv)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Hue", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(end = 12.dp))
        Slider(
            value = hsv[0],
            onValueChange = { h ->
                val argb = android.graphics.Color.HSVToColor(floatArrayOf(h, 0.75f.coerceAtLeast(hsv[1]), 0.85f))
                onSeed(argb.toLong() and 0xFFFFFFFFL)
            },
            valueRange = 0f..360f,
            modifier = Modifier.weight(1f),
        )
    }
}
