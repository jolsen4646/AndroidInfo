package com.example.androidinfo.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.androidinfo.data.InfoAction
import com.example.androidinfo.data.InfoItem

/** One label/value row. Long-press copies the value; action rows are tappable instead. */
@Composable
fun InfoRow(item: InfoItem, onAction: (InfoAction) -> Unit) {
    val context = LocalContext.current
    val action = item.action
    // A permission prompt sits where the value will be, under the row's ordinary label; other actions are buttons.
    val prompt = action?.permission == true
    val button = action != null && !prompt
    val interaction = if (action != null) {
        Modifier.clickable { onAction(action) }
    } else {
        Modifier.pointerInput(item.label, item.value) {
            detectTapGestures(onLongPress = { copy(context, item) })
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(interaction)
            .padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        Row(Modifier.fillMaxWidth()) {
            Text(
                text = item.label,
                modifier = Modifier.weight(if (item.value.isEmpty()) 1f else 0.42f),
                style = MaterialTheme.typography.bodyMedium,
                color = if (button) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = if (button) FontWeight.SemiBold else null,
            )
            if (item.value.isNotEmpty()) {
                Spacer(Modifier.width(12.dp))
                Text(
                    text = item.value,
                    modifier = Modifier.weight(0.58f),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (prompt) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    fontWeight = if (prompt) FontWeight.SemiBold else null,
                )
            }
        }
        item.fraction?.let { fraction ->
            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                drawStopIndicator = {},
            )
        }
    }
}

private fun copy(context: Context, item: InfoItem) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val text = item.value.ifEmpty { item.label }
    clipboard.setPrimaryClip(ClipData.newPlainText(item.label, text))
    // Android 13+ shows its own confirmation when the clipboard changes.
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
    }
}
