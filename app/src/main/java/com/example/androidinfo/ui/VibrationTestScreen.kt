package com.example.androidinfo.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.androidinfo.data.readers.FrequencyRange
import com.example.androidinfo.tests.VibrationPattern
import com.example.androidinfo.tests.VibrationSetting
import com.example.androidinfo.tests.VibrationState
import com.example.androidinfo.tests.VibrationTest
import kotlin.math.roundToInt

@Composable
fun VibrationTestScreen(test: VibrationTest, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    val state by test.state.collectAsStateWithLifecycle()
    val range = state.controls.range
    val adjustable = range != null || state.controls.strength
    AdjustableTestPage(
        introduction = { Introduction(state) },
        controls = if (!adjustable) null else { modifier ->
            Row(modifier, horizontalArrangement = Arrangement.Center) {
                if (range != null) VibrationGrid(state, range, test, Modifier.weight(1f).fillMaxHeight()) else StrengthSlider(state, test)
            }
        },
        readout = { Readout(state, test) },
        buttons = {
            AdjustableTestButtons(state.running, test::start, test::stop, onCenter = if (adjustable) test::center else null, onClose = onClose)
        },
    )
}

@Composable
private fun Introduction(state: VibrationState) {
    Text("Vibration test", style = MaterialTheme.typography.titleLarge)
    Text(
        when {
            state.controls.range != null -> "Drag on the grid to change the vibration. The strength is compared with the most this motor can do at each frequency. "
            state.controls.strength -> "Drag the slider to change the strength. "
            else -> "On this device, an app can only switch the vibration on and off. "
        } + "If you feel nothing, check the vibration settings: apps are not told when they are off.",
        style = MaterialTheme.typography.bodyMedium,
    )
}

@Composable
private fun Readout(state: VibrationState, test: VibrationTest) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        state.setting.describe(state.controls)?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (pattern in VibrationPattern.entries) {
                FilterChip(selected = pattern == state.pattern, onClick = { test.choose(pattern) }, label = { Text(pattern.title) })
            }
        }
        if (state.failed) Text("Android did not allow the vibration.")
    }
}

@Composable
private fun StrengthSlider(state: VibrationState, test: VibrationTest) {
    val percent = (state.setting.x * 100).roundToInt()
    UprightSlider("Strength", "Strength of the vibration", percent, 100, "$percent%") { test.move(VibrationSetting.at(it / 100f, state.setting.y)) }
}

/** Left to right makes it stronger, and up raises the frequency. */
@Composable
private fun VibrationGrid(state: VibrationState, range: FrequencyRange, test: VibrationTest, modifier: Modifier) {
    val natural = VibrationSetting.natural(range)
    MarkerGrid(
        marker = Offset(state.setting.x, state.setting.y),
        running = state.running,
        description = "Strength and frequency of the vibration",
        reading = state.setting.describe(state.controls).orEmpty(),
        lines = listOfNotNull(natural),
        left = "Weaker",
        right = "Stronger",
        onMove = { [x, y] -> test.move(VibrationSetting.at(x, y)) },
        onStep = { [x, y] -> test.move(state.setting.moved(x, y)) },
        modifier = modifier,
    ) {
        GridLabel("${range.high.roundToInt()} Hz", Alignment.TopCenter)
        GridLabel("${range.low.roundToInt()} Hz", Alignment.BottomCenter)
        // At the side, because the marker starts in the middle, and not where it would cover Weak.
        if (natural != null && natural in 0.15f..0.85f) {
            GridLabel("Natural: ${range.natural?.roundToInt()} Hz", BiasAlignment(-1f, 1 - 2 * natural))
        }
        GridLabel("Weak", Alignment.BottomStart)
        GridLabel("Strong", Alignment.BottomEnd)
    }
}
