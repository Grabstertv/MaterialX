package com.grabsterstudios.materialx.designsystem

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier

/**
 * A slider driven by a plain [value] the caller owns, on M3's [SliderState] API (the value-based
 * `Slider` overload is deprecated). Same behaviour: drags report through [onValueChange], the
 * caller stores the value, and the slider follows it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ValueSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: () -> Unit = {},
    colors: SliderColors = SliderDefaults.colors(),
) {
    val state = remember(steps, valueRange) { SliderState(value, steps, valueRange) }
    state.value = value
    Slider(state, onValueChange = onValueChange, modifier = modifier, onValueChangeFinished = onValueChangeFinished, colors = colors)
}
