package com.example.androidinfo.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.androidinfo.data.PrintJob
import com.example.androidinfo.tests.NfcCardResult
import com.example.androidinfo.tests.NfcCardTest

/** [attempt] rises with every wait, so that "Read another" restarts the reader. */
data class NfcTestState(val attempt: Int, val phase: Phase, val card: NfcCardResult? = null) {
    enum class Phase { WAITING, READ, TIMED_OUT, SWITCHED_OFF }
}

data class PrintTestState(val printer: String, val job: PrintJob, val stage: Stage, val problem: String? = null, val noPaper: Boolean = false) {
    enum class Stage { CONNECTING, SENDING, SENT, FAILED }

    val finished: Boolean get() = stage == Stage.SENT || stage == Stage.FAILED
}

/** A card Android had already found when the test began may not be handed over (seen on a LANDI M20). */
private const val LIFT_FIRST = "If one is already there, lift it away and hold it there again."

/** The card reader is on only while this is open and the app is in front. */
@Composable
fun NfcTestDialog(state: NfcTestState, onCard: (NfcCardResult) -> Unit, onAgain: () -> Unit, onClose: () -> Unit) {
    val activity = LocalActivity.current
    val latest by rememberUpdatedState(state)
    if (state.phase != NfcTestState.Phase.SWITCHED_OFF && activity != null) {
        // A new attempt restarts the reader, which finds a card that is already there. After a
        // read it stays on, so that the card just read does not set off another app.
        LifecycleResumeEffect(state.attempt) {
            NfcCardTest.start(activity, onCard)
            onPauseOrDispose { NfcCardTest.stop(activity, forAnother = latest.attempt != state.attempt) }
        }
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("NFC reader test") },
        text = {
            when (state.phase) {
                NfcTestState.Phase.WAITING -> Busy("Hold a card to the NFC reader. $LIFT_FIRST")
                NfcTestState.Phase.TIMED_OUT -> Text("No card was found. $LIFT_FIRST")
                NfcTestState.Phase.SWITCHED_OFF -> Text("NFC is switched off. Switch it on in Settings, then try again.")
                NfcTestState.Phase.READ -> Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for ([label, value] in state.card?.rows.orEmpty()) {
                        Column {
                            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            Text(value, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Close") } },
        dismissButton = {
            when (state.phase) {
                NfcTestState.Phase.READ -> TextButton(onClick = onAgain) { Text("Read another") }
                NfcTestState.Phase.TIMED_OUT -> TextButton(onClick = onAgain) { Text("Try again") }
                else -> Unit
            }
        },
    )
}

@Composable
fun PrintTestDialog(state: PrintTestState, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(state.job.title) },
        text = {
            when (state.stage) {
                PrintTestState.Stage.CONNECTING -> Busy("Connecting to ${state.printer}")
                PrintTestState.Stage.SENDING -> Busy("Sending")
                // Printers rarely confirm anything, so this does not claim that it printed.
                PrintTestState.Stage.SENT -> Text(
                    when {
                        state.job == PrintJob.DRAWER ->
                            "Sent to ${state.printer}. A drawer connected to it should have opened; printers do not say whether there is one."
                        state.noPaper ->
                            "Sent to ${state.printer}, but it reports that it has no paper. A device without a printer can also answer this way."
                        else -> "Sent to ${state.printer}. Check the paper."
                    },
                )
                PrintTestState.Stage.FAILED -> Text(state.problem.orEmpty())
            }
        },
        confirmButton = { TextButton(onClick = onClose, enabled = state.finished) { Text("Close") } },
    )
}

@Composable
private fun Busy(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        CircularProgressIndicator(Modifier.size(24.dp))
        Text(text)
    }
}
