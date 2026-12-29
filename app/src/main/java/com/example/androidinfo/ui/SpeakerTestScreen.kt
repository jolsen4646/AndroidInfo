package com.example.androidinfo.ui

import android.media.AudioManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.androidinfo.data.cards.AudioCard
import com.example.androidinfo.data.readers.StreamVolumeSnapshot
import com.example.androidinfo.tests.SpeakerState
import com.example.androidinfo.tests.SpeakerTest
import com.example.androidinfo.tests.ToneSetting
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/** So that the volume keys are seen to work while the test is open. */
private const val VOLUME_CHECK_MS = 300L

/** How far one action of a screen reader moves the marker. */
private const val STEP = 0.1f

/** Lines across the grid, at the powers of ten. */
private val PITCH_LINES = listOf(100.0, 1_000.0, 10_000.0).map {
    (ln(it / ToneSetting.LOW_HZ) / ln(ToneSetting.HIGH_HZ / ToneSetting.LOW_HZ)).toFloat()
}

@Composable
fun SpeakerTestScreen(test: SpeakerTest, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    val state by test.state.collectAsStateWithLifecycle()
    LaunchedEffect(test) {
        while (true) {
            test.checkVolume()
            delay(VOLUME_CHECK_MS)
        }
    }
    // The volume keys are to change the media volume, which is what the tone uses.
    val activity = LocalActivity.current
    DisposableEffect(activity) {
        val stream = activity?.volumeControlStream
        activity?.volumeControlStream = AudioManager.STREAM_MUSIC
        onDispose { if (stream != null) activity.volumeControlStream = stream }
    }
    // With gesture navigation, a drag that begins at the edge of the screen counts as Back.
    val margins = WindowInsets.safeDrawing.union(WindowInsets.systemGestures.only(WindowInsetsSides.Horizontal))
    Surface(Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.windowInsetsPadding(margins).padding(16.dp)) {
            if (maxWidth > maxHeight) {
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    Controls(state, test, Modifier.weight(3f).fillMaxHeight())
                    Column(Modifier.weight(2f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Introduction()
                            Readout(state)
                        }
                        Buttons(state, test, onClose)
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Introduction()
                    Controls(state, test, Modifier.weight(1f).fillMaxWidth())
                    Readout(state)
                    Buttons(state, test, onClose)
                }
            }
        }
    }
}

@Composable
private fun Introduction() {
    Text("Speaker test", style = MaterialTheme.typography.titleLarge)
    Text(
        "Drag on the grid to change the sound. With a single speaker, left and right both come from it. " +
            "The volume goes back to what it was when the test closes.",
        style = MaterialTheme.typography.bodyMedium,
    )
}

@Composable
private fun Controls(state: SpeakerState, test: SpeakerTest, modifier: Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        state.volume?.let { VolumeSlider(it, enabled = !state.volumeFixed, onChange = test::setVolume) }
        ToneGrid(state.setting, state.playing, onMove = test::move, modifier = Modifier.weight(1f).fillMaxHeight())
    }
}

@Composable
private fun Readout(state: SpeakerState) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(state.setting.describe(), style = MaterialTheme.typography.titleMedium)
        state.output?.let { Text("Output used: ${AudioCard.deviceType(it)}") }
        when {
            state.failed -> Text("Android could not play the tone.")
            state.volumeFixed -> Text("This device has a fixed volume.")
            state.volumeRefused -> Text("Android did not allow changing the volume. Do Not Disturb may be on.")
            state.volume?.current == 0 -> Text("The volume is zero, so nothing can be heard.")
        }
    }
}

@Composable
private fun Buttons(state: SpeakerState, test: SpeakerTest, onClose: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = if (state.playing) test::stop else test::start) { Text(if (state.playing) "Stop" else "Start") }
        OutlinedButton(onClick = { test.move(ToneSetting.CENTER) }) { Text("Center") }
        Spacer(Modifier.weight(1f))
        TextButton(onClick = onClose) { Text("Close") }
    }
}

/** Upright, which Material's own slider cannot be. */
@Composable
private fun VolumeSlider(volume: StreamVolumeSnapshot, enabled: Boolean, onChange: (Int) -> Unit) {
    val max = volume.max
    val fill = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    val track = MaterialTheme.colorScheme.surfaceVariant
    Column(Modifier.width(56.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Volume", style = MaterialTheme.typography.labelMedium)
        Canvas(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .semantics {
                    contentDescription = "Media volume"
                    progressBarRangeInfo = ProgressBarRangeInfo(volume.current.toFloat(), 0f..max.toFloat(), maxOf(0, max - 1))
                    if (enabled) setProgress { onChange(it.roundToInt().coerceIn(0, max)); true } else disabled()
                }
                .then(if (enabled) Modifier.onDrag { [_, y] -> onChange((y * max).roundToInt()) } else Modifier),
        ) {
            val wide = 24.dp.toPx()
            val left = (size.width - wide) / 2
            val corner = CornerRadius(8.dp.toPx())
            drawRoundRect(track, Offset(left, 0f), Size(wide, size.height), corner)
            val filled = size.height * volume.current / maxOf(1, max)
            drawRoundRect(fill, Offset(left, size.height - filled), Size(wide, filled), corner)
        }
        Text("${volume.current} of $max", style = MaterialTheme.typography.labelMedium)
    }
}

/** Left to right moves the sound between the speakers, and up raises the pitch. */
@Composable
private fun ToneGrid(setting: ToneSetting, playing: Boolean, onMove: (ToneSetting) -> Unit, modifier: Modifier) {
    val now by rememberUpdatedState(setting)
    val colours = MaterialTheme.colorScheme
    fun action(label: String, right: Float = 0f, up: Float = 0f) = CustomAccessibilityAction(label) {
        onMove(now.moved(right, up))
        true
    }
    Box(
        modifier.background(colours.surfaceVariant).drawBehind {
            val line = 1.dp.toPx()
            for (y in PITCH_LINES) drawLine(colours.outlineVariant, Offset(0f, size.height * (1 - y)), Offset(size.width, size.height * (1 - y)), line)
            for (x in listOf(0.25f, 0.5f, 0.75f)) drawLine(colours.outlineVariant, Offset(size.width * x, 0f), Offset(size.width * x, size.height), line)
            drawRect(colours.outline, style = Stroke(line))
        },
    ) {
        Label("20 kHz", Alignment.TopCenter)
        Label("1 kHz", Alignment.Center)
        Label("50 Hz", Alignment.BottomCenter)
        Label("Left", Alignment.CenterStart)
        Label("Right", Alignment.CenterEnd)
        Canvas(
            Modifier
                .fillMaxSize()
                .semantics {
                    contentDescription = "Side and pitch of the tone"
                    stateDescription = setting.describe()
                    customActions = listOf(action("Left", right = -STEP), action("Right", right = STEP), action("Higher", up = STEP), action("Lower", up = -STEP))
                }
                .onDrag { [x, y] -> onMove(ToneSetting.at(x, y)) },
        ) {
            val line = 1.dp.toPx()
            val marker = Offset(size.width * setting.x, size.height * (1 - setting.y))
            drawLine(colours.primary, Offset(0f, marker.y), Offset(size.width, marker.y), line)
            drawLine(colours.primary, Offset(marker.x, 0f), Offset(marker.x, size.height), line)
            // Filled while the tone plays.
            drawCircle(if (playing) colours.primary else colours.surface, 14.dp.toPx(), marker)
            drawCircle(colours.primary, 14.dp.toPx(), marker, style = Stroke(3.dp.toPx()))
        }
    }
}

/** Its background hides the lines of the grid, which would run through the text. */
@Composable
private fun BoxScope.Label(text: String, place: Alignment) {
    Text(
        text,
        Modifier.align(place).padding(4.dp).background(MaterialTheme.colorScheme.surfaceVariant).padding(4.dp),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Calls [onMove] with the finger's place from 0 to 1, from the left and from the bottom, from the moment it touches. */
@Composable
private fun Modifier.onDrag(onMove: (Offset) -> Unit): Modifier {
    val current by rememberUpdatedState(onMove)
    return pointerInput(Unit) {
        fun at(place: Offset) = current(Offset((place.x / size.width).coerceIn(0f, 1f), (1 - place.y / size.height).coerceIn(0f, 1f)))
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
