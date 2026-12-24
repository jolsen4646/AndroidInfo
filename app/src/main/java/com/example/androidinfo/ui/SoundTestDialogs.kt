package com.example.androidinfo.ui

import android.media.AudioManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import com.example.androidinfo.data.cards.AudioCard
import com.example.androidinfo.tests.SpeakerTest
import kotlinx.coroutines.delay

/** So that the volume keys are seen to work while the test is open. */
private const val VOLUME_CHECK_MS = 300L

@Composable
fun SpeakerTestDialog(onClose: () -> Unit) {
    val context = LocalContext.current
    var volume by remember { mutableStateOf(SpeakerTest.volume(context)) }
    var playing by remember { mutableStateOf<SpeakerTest.Side?>(null) }
    var output by remember { mutableStateOf<Int?>(null) }
    var failed by remember { mutableStateOf(false) }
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
