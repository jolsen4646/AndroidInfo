package com.example.androidinfo.ui

import android.content.ClipboardManager
import android.content.Context
import android.os.SystemClock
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.androidinfo.data.guarded
import com.example.androidinfo.tests.KeyLog
import com.example.androidinfo.tests.TextCatcherView

/** One copy can be reported twice (seen on the LANDI M20). Nobody scans the same code again this fast. */
private const val SAME_COPY_MS = 500L

/** Over the whole screen, not in a dialog, because MainActivity passes on only its own window's keys. */
@Composable
fun KeyTestScreen(log: KeyLog, onText: (String) -> Unit, onCopied: (String) -> Unit, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    val context = LocalContext.current
    // Android has no standard way for a built-in scanner to hand over a code. Some type it, which
    // MainActivity or TextCatcherView receives. Others copy it to the clipboard: the LANDI M20's
    // scanner service does, and then sends a Paste key. Android 13 and later show their own preview
    // of anything copied, with a share button, over whichever app is open; an app cannot prevent that.
    // Only what is copied while the test is open is read.
    DisposableEffect(context) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        var last: String? = null
        var lastAt = 0L
        val listener = ClipboardManager.OnPrimaryClipChangedListener {
            val text = guarded { clipboard.primaryClip?.getItemAt(0)?.text }?.toString()
            val now = SystemClock.elapsedRealtime()
            if (text != null && (text != last || now - lastAt > SAME_COPY_MS)) onCopied(text)
            last = text
            lastAt = now
        }
        clipboard.addPrimaryClipChangedListener(listener)
        onDispose { clipboard.removePrimaryClipChangedListener(listener) }
    }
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
                        "Only scanners that type the code or copy it to the clipboard can be seen here; some send it another way.",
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
