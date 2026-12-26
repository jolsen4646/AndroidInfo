package com.example.androidinfo.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.androidinfo.tests.CameraPreviewView
import com.example.androidinfo.tests.Flashlight

@Composable
fun FlashlightTestDialog(cameraId: String, onClose: () -> Unit) {
    val context = LocalContext.current
    val light = remember(cameraId) { Flashlight(context, cameraId) }
    var on by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    // However the test ends, the light goes off.
    DisposableEffect(light) {
        onDispose { if (on) light.switch(false) }
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Flashlight test") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Switch(
                        checked = on,
                        onCheckedChange = { wanted ->
                            problem = light.switch(wanted)
                            if (problem == null) on = wanted
                        },
                    )
                    Text(if (on) "Light of camera $cameraId is on" else "Light of camera $cameraId is off")
                }
                problem?.let { Text(it) }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Close") } },
    )
}

@Composable
fun CameraPreviewScreen(cameraId: String, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    var message by remember { mutableStateOf<String?>("Starting camera $cameraId") }
    // The empty input keeps touches from reaching the list behind.
    Box(Modifier.fillMaxSize().background(Color.Black).pointerInput(Unit) {}) {
        AndroidView(
            factory = { CameraPreviewView(it, cameraId, onState = { state -> message = state }) },
            onRelease = CameraPreviewView::close,
            modifier = Modifier.fillMaxSize(),
        )
        Column(
            Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(message ?: "Camera $cameraId. Nothing is recorded.", color = Color.White, modifier = Modifier.background(Color.Black).padding(8.dp))
            FilledTonalButton(onClick = onClose) { Text("Close") }
        }
    }
}
