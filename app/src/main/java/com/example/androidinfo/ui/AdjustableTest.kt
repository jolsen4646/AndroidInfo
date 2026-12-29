package com.example.androidinfo.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * Room between the edge of a grid and the outermost places of its marker. Without it, half of the
 * marker would be outside at an edge, where it cannot be touched, and a finger could hardly get there.
 */
private val GRID_MARGIN = 20.dp

/** The same for the ends of a slider. */
private val SLIDER_MARGIN = 12.dp

/** How far one action of a screen reader moves the marker. */
private const val STEP = 0.1f

/**
 * The page of a test that is adjusted while it runs. [controls] get all the space that is left, and
 * are beside the texts when the screen is wide. Without them the texts begin at the top.
 */
@Composable
fun AdjustableTestPage(
    introduction: @Composable () -> Unit,
    controls: (@Composable (Modifier) -> Unit)?,
    readout: @Composable () -> Unit,
    buttons: @Composable () -> Unit,
) {
    // With gesture navigation, a drag that begins at the edge of the screen counts as Back.
    val margins = WindowInsets.safeDrawing.union(WindowInsets.systemGestures.only(WindowInsetsSides.Horizontal))
    Surface(Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.windowInsetsPadding(margins).padding(16.dp)) {
            if (controls != null && maxWidth <= maxHeight) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    introduction()
                    controls(Modifier.weight(1f).fillMaxWidth())
                    readout()
                    buttons()
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    controls?.invoke(Modifier.weight(3f).fillMaxHeight())
                    Column(Modifier.weight(2f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            introduction()
                            readout()
                        }
                        buttons()
                    }
                }
            }
        }
    }
}

/** [onCenter] is null where there is nothing to center. */
@Composable
fun AdjustableTestButtons(running: Boolean, onStart: () -> Unit, onStop: () -> Unit, onCenter: (() -> Unit)?, onClose: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = if (running) onStop else onStart) { Text(if (running) "Stop" else "Start") }
        if (onCenter != null) OutlinedButton(onClick = onCenter) { Text("Center") }
        Spacer(Modifier.weight(1f))
        TextButton(onClick = onClose) { Text("Close") }
    }
}

/** Upright, which Material's own slider cannot be. [onChange] is given a level from 0 to [max]. */
@Composable
fun UprightSlider(title: String, description: String, level: Int, max: Int, reading: String, enabled: Boolean = true, onChange: (Int) -> Unit) {
    val fill = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    val track = MaterialTheme.colorScheme.surfaceVariant
    Column(Modifier.width(56.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.labelMedium)
        Canvas(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .semantics {
                    contentDescription = description
                    progressBarRangeInfo = ProgressBarRangeInfo(level.toFloat(), 0f..max.toFloat(), maxOf(0, max - 1))
                    if (enabled) setProgress { onChange(it.roundToInt().coerceIn(0, max)); true } else disabled()
                }
                .then(if (enabled) Modifier.onDrag(SLIDER_MARGIN) { [_, y] -> onChange((y * max).roundToInt()) } else Modifier),
        ) {
            val wide = 24.dp.toPx()
            val left = (size.width - wide) / 2
            val corner = CornerRadius(8.dp.toPx())
            val top = SLIDER_MARGIN.toPx()
            val high = size.height - 2 * top
            drawRoundRect(track, Offset(left, top), Size(wide, high), corner)
            val filled = high * level / maxOf(1, max)
            drawRoundRect(fill, Offset(left, top + high - filled), Size(wide, filled), corner)
        }
        Text(reading, style = MaterialTheme.typography.labelMedium)
    }
}

/**
 * A grid with a marker at [marker], from 0 to 1 from the left and from the bottom, which is filled
 * while the test is [running]. [lines] are the heights of the lines across it. [onStep] moves the
 * marker by a distance, for screen readers, which call the directions [left], [right], Higher and Lower.
 */
@Composable
fun MarkerGrid(
    marker: Offset,
    running: Boolean,
    description: String,
    reading: String,
    lines: List<Float>,
    left: String,
    right: String,
    onMove: (Offset) -> Unit,
    onStep: (Offset) -> Unit,
    modifier: Modifier,
    labels: @Composable BoxScope.() -> Unit,
) {
    val step by rememberUpdatedState(onStep)
    val colours = MaterialTheme.colorScheme
    fun action(label: String, x: Float = 0f, y: Float = 0f) = CustomAccessibilityAction(label) {
        step(Offset(x, y))
        true
    }
    Box(
        modifier.background(colours.surfaceVariant).drawBehind {
            val line = 1.dp.toPx()
            // Not outlineVariant: in some dark color schemes that is the color of the background.
            val faint = colours.outline.copy(alpha = 0.45f)
            for (height in lines) onGrid(0f, height).y.let { drawLine(faint, Offset(0f, it), Offset(size.width, it), line) }
            for (side in listOf(0.25f, 0.5f, 0.75f)) onGrid(side, 0f).x.let { drawLine(faint, Offset(it, 0f), Offset(it, size.height), line) }
            drawRect(colours.outline, style = Stroke(line))
        },
    ) {
        labels()
        Canvas(
            Modifier
                .fillMaxSize()
                .semantics {
                    contentDescription = description
                    stateDescription = reading
                    customActions = listOf(action(left, x = -STEP), action(right, x = STEP), action("Higher", y = STEP), action("Lower", y = -STEP))
                }
                .onDrag(GRID_MARGIN, onMove),
        ) {
            val line = 1.dp.toPx()
            val place = onGrid(marker.x, marker.y)
            drawLine(colours.primary, Offset(0f, place.y), Offset(size.width, place.y), line)
            drawLine(colours.primary, Offset(place.x, 0f), Offset(place.x, size.height), line)
            drawCircle(if (running) colours.primary else colours.surface, 14.dp.toPx(), place)
            drawCircle(colours.primary, 14.dp.toPx(), place, style = Stroke(3.dp.toPx()))
        }
    }
}

/** Where a place from 0 to 1, from the left and from the bottom, is drawn. */
private fun DrawScope.onGrid(x: Float, y: Float): Offset {
    val margin = GRID_MARGIN.toPx()
    return Offset(margin + (size.width - 2 * margin) * x, margin + (size.height - 2 * margin) * (1 - y))
}

/** A [GridLabel] at the left, on the line at [height]. */
@Composable
fun BoxScope.GridLineLabel(text: String, height: Float) {
    Box(
        Modifier.fillMaxHeight().layout { measurable, limits ->
            val label = measurable.measure(limits.copy(minWidth = 0, minHeight = 0))
            val margin = GRID_MARGIN.toPx()
            val line = margin + (limits.maxHeight - 2 * margin) * (1 - height)
            layout(label.width, limits.maxHeight) { label.place(0, (line - label.height / 2f).roundToInt()) }
        },
    ) { GridLabel(text, Alignment.CenterStart) }
}

/** Text on a [MarkerGrid]. Its background hides the lines of the grid, which would run through it. */
@Composable
fun BoxScope.GridLabel(text: String, place: Alignment) {
    Text(
        text,
        Modifier.align(place).padding(4.dp).background(MaterialTheme.colorScheme.surfaceVariant).padding(4.dp),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/**
 * Calls [onMove] with the finger's place from 0 to 1, from the left and from the bottom, from the moment
 * it touches. Anywhere in the outer [margin] counts as the edge.
 */
@Composable
private fun Modifier.onDrag(margin: Dp, onMove: (Offset) -> Unit): Modifier {
    val current by rememberUpdatedState(onMove)
    return pointerInput(Unit) {
        val edge = margin.toPx()
        fun share(place: Float, length: Int) = ((place - edge) / (length - 2 * edge).coerceAtLeast(1f)).coerceIn(0f, 1f)
        fun at(place: Offset) = current(Offset(share(place.x, size.width), 1 - share(place.y, size.height)))
        awaitEachGesture {
            val down = awaitFirstDown()
            down.consume()
            at(down.position)
            drag(down.id) {
                at(it.position)
                it.consume()
            }
        }
    }
}
