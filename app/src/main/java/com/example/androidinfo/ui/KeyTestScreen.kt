package com.example.androidinfo.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.androidinfo.tests.KeyLog
import com.example.androidinfo.tests.TextCatcherView

/** Over the whole screen, not in a dialog, because MainActivity passes on only its own window's keys. */
@Composable
fun KeyTestScreen(log: KeyLog, onText: (String) -> Unit, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AndroidView(factory = { TextCatcherView(it, onText) }, modifier = Modifier.size(1.dp))
            Text("Key and scanner test", style = MaterialTheme.typography.titleLarge)
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "Press the device's buttons, or scan a barcode. Android keeps Home and Power to itself, and Back closes the test. " +
                        "Only scanners that type like a keyboard can be seen here; some send codes another way.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Heading("Text received")
                if (log.typing.isEmpty() && log.lines.isEmpty()) Text("None yet") else for (line in listOf(log.typing) + log.lines) if (line.isNotEmpty()) Text(line)
                Heading("Keys, newest first")
                if (log.keys.isEmpty()) Text("None yet")
                for ([name, device] in log.keys) Text("$name · $device")
            }
            TextButton(onClick = onClose, modifier = Modifier.align(Alignment.End)) { Text("Close") }
        }
    }
}

@Composable
private fun Heading(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
}
