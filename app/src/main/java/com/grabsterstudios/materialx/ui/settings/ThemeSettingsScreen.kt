package com.grabsterstudios.materialx.ui.settings

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.grabsterstudios.materialx.designsystem.ValueSlider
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import com.materialkolor.PaletteStyle
import com.grabsterstudios.materialx.designsystem.ColorSource
import com.grabsterstudios.materialx.designsystem.ConnectedChoiceGroup
import com.grabsterstudios.materialx.designsystem.DarkMode
import com.grabsterstudios.materialx.designsystem.ThemeSettings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.unit.Density
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.designsystem.FontShape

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
                                FilterChip(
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
                    supportingContent = {
                        Text(
                            if (settings.source == ColorSource.Dynamic || settings.source == ColorSource.Seed) "True black surfaces in dark theme (AMOLED)"
                            else "Black in dark theme. Off uses Dim (navy).",
                        )
                    },
                    trailingContent = { Switch(settings.amoled, { v -> onChange { it.copy(amoled = v) } }) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                ) { Text(if (settings.source == ColorSource.Dynamic || settings.source == ColorSource.Seed) "Pure black" else "Lights out") }
                if (settings.source == ColorSource.Seed) {
                    Text("Contrast", style = MaterialTheme.typography.labelLarge)
                    ValueSlider(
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
                    options = FontShape.entries,
                    selected = settings.fontShape,
                    onSelect = { f -> onChange { it.copy(fontShape = f) } },
                    label = { it.name },
                )
            }
            Section("Text size") {
                // The sample follows the slider live; the app takes the size when the slider is let go.
                var scale by remember(settings.textScale) { mutableFloatStateOf(settings.textScale) }
                val density = LocalDensity.current
                CompositionLocalProvider(
                    LocalDensity provides Density(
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
                    ValueSlider(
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
                    TextButton(
                        onClick = { scale = 1f; onChange { t -> t.copy(textScale = 1f) } },
                        enabled = scale != 1f,
                    ) { Text("Reset") }
                }
            }
            Section("Motion") {
                ListItem(
                    supportingContent = { Text("Bouncy spring physics. Turn off for calmer, standard motion.") },
                    trailingContent = { Switch(settings.expressiveMotion, { v -> onChange { it.copy(expressiveMotion = v) } }) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                ) { Text("Expressive motion") }
                // Stored apart from the theme (it only affects scrolling lists), so it reads the container.
                val container = LocalAppContainer.current
                val blur by container.motionBlur.collectAsStateWithLifecycle()
                val scope = rememberCoroutineScope()
                ListItem(
                    supportingContent = { Text("Adds motion blur when you fast scroll. May cost small amounts of performance") },
                    trailingContent = { Switch(blur, { v -> scope.launch { container.settings.setMotionBlur(v) } }) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                ) { Text("Motion blur") }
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
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(corner),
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

/**
 * Free hue picker: any colour round the colour wheel, at a fixed saturation and brightness. The
 * thumb follows the finger only; the theme takes the colour when the slider is let go. Rebuilding
 * every colour of the app on each step of a drag lagged, and those late theme updates pulled the
 * thumb back to where it had been (D58).
 */
@Composable
private fun HueSlider(seed: Long, onSeed: (Long) -> Unit) {
    val seedHsv = remember(seed) { FloatArray(3).also { android.graphics.Color.colorToHSV(seed.toInt(), it) } }
    val saturation = 0.75f.coerceAtLeast(seedHsv[1])
    fun colorAt(h: Float) = Color(android.graphics.Color.HSVToColor(floatArrayOf(h, saturation, 0.85f)))
    var hue by remember { mutableFloatStateOf(seedHsv[0]) }
    var dragging by remember { mutableStateOf(false) }
    val commitTo by rememberUpdatedState(onSeed)
    fun commit() = commitTo(colorAt(hue).toArgb().toLong() and 0xFFFFFFFFL)
    // A seed from elsewhere (a preset tapped) moves the thumb. Our own colour comes back as the same
    // hue, measured round the circle: 360° reads back as 0°, so the thumb stays at the far end.
    LaunchedEffect(seed) {
        val apart = kotlin.math.abs(seedHsv[0] - hue) % 360f
        if (!dragging && minOf(apart, 360f - apart) > 1f) hue = seedHsv[0]
    }
    val rainbow = remember(saturation) { (0..6).map { colorAt(it * 60f) } }
    val ring = MaterialTheme.colorScheme.surfaceContainerHighest
    val haptics = LocalHapticFeedback.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Hue", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(end = 12.dp))
        val thumbRadius = 16.dp
        Canvas(
            Modifier.weight(1f).height(48.dp)
                // The thumb's centre runs from one track end to the other, inset by its radius.
                .pointerInput(Unit) {
                    val inset = thumbRadius.toPx()
                    fun hueAt(x: Float) = ((x - inset) / (size.width - 2 * inset)).coerceIn(0f, 1f) * 360f
                    detectTapGestures { hue = hueAt(it.x); commit() }
                }
                .pointerInput(Unit) {
                    val inset = thumbRadius.toPx()
                    fun hueAt(x: Float) = ((x - inset) / (size.width - 2 * inset)).coerceIn(0f, 1f) * 360f
                    // Horizontal only, after touch slop: a vertical swipe still scrolls the page.
                    detectHorizontalDragGestures(
                        onDragStart = { dragging = true; hue = hueAt(it.x) },
                        onDragEnd = { dragging = false; commit(); haptics.performHapticFeedback(HapticFeedbackType.SegmentTick) },
                        onDragCancel = { dragging = false; commit() },
                    ) { change, _ -> change.consume(); hue = hueAt(change.position.x) }
                }
                .semantics {
                    contentDescription = "Hue"
                    stateDescription = "${hue.roundToInt()} degrees"
                    progressBarRangeInfo = ProgressBarRangeInfo(hue, 0f..360f)
                    setProgress { v -> hue = v.coerceIn(0f, 360f); commit(); true }
                },
        ) {
            val inset = thumbRadius.toPx()
            val trackHeight = 16.dp.toPx()
            drawRoundRect(
                brush = Brush.horizontalGradient(rainbow, startX = inset, endX = size.width - inset),
                topLeft = Offset(0f, (size.height - trackHeight) / 2),
                size = Size(size.width, trackHeight),
                cornerRadius = CornerRadius(trackHeight / 2),
            )
            // The colour you'll get, on a ring that keeps it visible over the rainbow.
            val centre = Offset(inset + hue / 360f * (size.width - 2 * inset), size.height / 2)
            drawCircle(Color.Black.copy(alpha = 0.25f), inset + 1.dp.toPx(), centre + Offset(0f, 1.dp.toPx()))
            drawCircle(ring, inset, centre)
            drawCircle(colorAt(hue), inset - 4.dp.toPx(), centre)
        }
    }
}
