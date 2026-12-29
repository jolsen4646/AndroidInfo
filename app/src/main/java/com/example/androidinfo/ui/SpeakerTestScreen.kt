package com.example.androidinfo.ui

import android.media.AudioManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.androidinfo.data.cards.AudioCard
import com.example.androidinfo.tests.SpeakerState
import com.example.androidinfo.tests.SpeakerTest
import com.example.androidinfo.tests.ToneSetting
import kotlin.math.ln
import kotlinx.coroutines.delay

/** So that the volume keys are seen to work while the test is open. */
private const val VOLUME_CHECK_MS = 300L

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
    AdjustableTestPage(
        introduction = { Introduction() },
        controls = { Controls(state, test, it) },
        readout = { Readout(state) },
        buttons = { AdjustableTestButtons(state.playing, test::start, test::stop, onCenter = { test.move(ToneSetting.CENTER) }, onClose = onClose) },
    )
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
        state.volume?.let {
            UprightSlider("Volume", "Media volume", it.current, it.max, "${it.current} of ${it.max}", enabled = !state.volumeFixed, onChange = test::setVolume)
        }
        // Left to right moves the sound between the speakers, and up raises the pitch.
        MarkerGrid(
            marker = Offset(state.setting.x, state.setting.y),
            running = state.playing,
            description = "Side and pitch of the tone",
            reading = state.setting.describe(),
            lines = PITCH_LINES,
            left = "Left",
            right = "Right",
            onMove = { [x, y] -> test.move(ToneSetting.at(x, y)) },
            onStep = { [x, y] -> test.move(state.setting.moved(x, y)) },
            modifier = Modifier.weight(1f).fillMaxHeight(),
        ) {
            GridLabel("20 kHz", Alignment.TopCenter)
            GridLabel("1 kHz", Alignment.Center)
            GridLabel("50 Hz", Alignment.BottomCenter)
            GridLabel("Left", Alignment.CenterStart)
            GridLabel("Right", Alignment.CenterEnd)
        }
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
