package com.example.androidinfo.ui

import android.media.AudioManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import com.example.androidinfo.data.cards.AudioCard
import com.example.androidinfo.tests.MicrophoneTest
import com.example.androidinfo.tests.SoundLevel
import com.example.androidinfo.tests.SpeakerTest
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/** So that the volume keys are seen to work while the test is open. */
private const val VOLUME_CHECK_MS = 300L

@Composable
fun SpeakerTestDialog(onClose: () -> Unit) {
    val context = LocalContext.current
    var volume by remember { mutableStateOf(SpeakerTest.volume(context)) }
    // A tone cut off by rotating the screen is played again.
    var playing by rememberSaveable { mutableStateOf<SpeakerTest.Side?>(null) }
    var output by rememberSaveable { mutableStateOf<Int?>(null) }
    var failed by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            volume = SpeakerTest.volume(context)
            delay(VOLUME_CHECK_MS)
        }
    }
    LaunchedEffect(playing) {
        playing?.let {
            failed = !SpeakerTest.play(it, onOutput = { type -> output = type })
            playing = null
        }
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Speaker test") },
        text = {
            // The volume keys are to change the media volume, which is what the tone uses.
            val window = (LocalView.current.parent as? DialogWindowProvider)?.window
            SideEffect { window?.volumeControlStream = AudioManager.STREAM_MUSIC }
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Plays a tone for one second. With a single speaker, left and right both come from it.")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (side in SpeakerTest.Side.entries) {
                        FilledTonalButton(onClick = { playing = side }, enabled = playing == null) { Text(side.title) }
                    }
                }
                volume?.let {
                    Text(
                        if (it.current == 0) "The media volume is zero, so nothing can be heard. Turn it up first."
                        else "Media volume: ${it.current} of ${it.max}",
                    )
                }
                output?.let { Text("Output used: ${AudioCard.deviceType(it)}") }
                if (failed) Text("Android could not play the tone.")
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Close") } },
    )
}

@Composable
fun MicrophoneTestDialog(onClose: () -> Unit) {
    var state by remember { mutableStateOf<MicrophoneTest.State?>(null) }
    var peak by rememberSaveable { mutableStateOf<Float?>(null) }
    LaunchedEffect(Unit) {
        MicrophoneTest.levels().collect { new ->
            state = new
            val level = (new as? MicrophoneTest.State.Level)?.decibels
            if (level != null) peak = maxOf(level, peak ?: level)
        }
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Microphone test") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Speak or clap, and the bar should move. Nothing is recorded.")
                when (val now = state) {
                    null -> Text("Starting")
                    MicrophoneTest.State.Failed -> Text("Android could not listen to the microphone. Another app may be using it.")
                    is MicrophoneTest.State.Level -> {
                        LinearProgressIndicator(
                            progress = { now.decibels?.let(SoundLevel::fraction) ?: 0f },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            now.decibels?.let { "Level: ${it.roundToInt()} dB, where 0 dB is the loudest it can measure" }
                                ?: "Complete silence, which a working microphone does not report. It may be switched off, or in use by another app.",
                        )
                        peak?.let { Text("Loudest so far: ${it.roundToInt()} dB") }
                        now.input?.let { Text("Input used: ${AudioCard.deviceType(it)}") }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Close") } },
    )
}
