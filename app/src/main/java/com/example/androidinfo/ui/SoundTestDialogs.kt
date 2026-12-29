package com.example.androidinfo.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.androidinfo.data.cards.AudioCard
import com.example.androidinfo.tests.MicrophoneTest
import com.example.androidinfo.tests.SoundLevel
import kotlin.math.roundToInt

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
