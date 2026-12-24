package com.example.androidinfo.ui

import android.app.Activity
import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowInsetsCompat
import com.example.androidinfo.tests.IdentifyView
import com.example.androidinfo.tests.PatternView
import com.example.androidinfo.tests.SecondScreen
import com.example.androidinfo.tests.TestPattern
import com.example.androidinfo.tests.TouchView
import com.example.androidinfo.tests.hideSystemBars
import kotlinx.coroutines.delay
import java.util.Locale

private const val REFUSED = "This display does not take content from apps, so it cannot be tested."
private const val GONE = "This display is no longer connected."
private const val HINT_MS = 3_000L

/** The number, name and resolution of every display, on each of them, until any one is touched. */
@Composable
fun IdentifyDisplays(onClose: () -> Unit) {
    val activity = LocalActivity.current ?: return
    BackHandler(onBack = onClose)
    HideSystemBars(activity)
    for (display in connectedDisplays(activity)) {
        // The mode is in the panel's natural orientation, as in the Displays card.
        val mode = display.mode
        val lines = listOf(
            display.name,
            String.format(Locale.US, "%d × %d px, %.0f Hz", mode.physicalWidth, mode.physicalHeight, display.refreshRate),
            "Touch any screen to close",
        )
        key(display.displayId) {
            val make = { context: Context -> IdentifyView(context, "${display.displayId}", lines, onClose) }
            if (display.displayId == activity.displayId()) {
                AndroidView(factory = make, modifier = Modifier.fillMaxSize())
            } else {
                OnSecondScreen(activity, display, onBack = onClose, onRefused = {}, make = make)
            }
        }
    }
}

/** One pattern after another on display [displayId]; closes after the last. */
@Composable
fun PatternTest(displayId: Int, onClose: () -> Unit) {
    val activity = LocalActivity.current ?: return
    var pattern by rememberSaveable { mutableStateOf(TestPattern.BLACK) }
    fun next() {
        pattern = pattern.next() ?: return onClose()
    }
    if (displayId == activity.displayId()) {
        BackHandler(onBack = onClose)
        HideSystemBars(activity)
        var hint by rememberSaveable { mutableStateOf(true) }
        LaunchedEffect(Unit) {
            delay(HINT_MS)
            hint = false
        }
        Box(Modifier.fillMaxSize()) {
            AndroidView(factory = { PatternView(it, ::next) }, update = { it.pattern = pattern }, modifier = Modifier.fillMaxSize())
            if (hint) {
                Text(
                    "Tap for the next pattern. Back closes the test.",
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .safeDrawingPadding()
                        .padding(24.dp)
                        .background(Color.Black)
                        .padding(8.dp),
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    } else {
        SecondScreenTest(
            activity,
            displayId,
            title = "Test patterns",
            text = "${pattern.title} (${pattern.ordinal + 1} of ${TestPattern.entries.size})\n\n${pattern.lookFor}.",
            onClose = onClose,
            onNext = ::next,
            make = { PatternView(it, ::next) },
            update = { it.pattern = pattern },
        )
    }
}

@Composable
fun TouchTest(displayId: Int, onClose: () -> Unit) {
    val activity = LocalActivity.current ?: return
    if (displayId == activity.displayId()) {
        BackHandler(onBack = onClose)
        HideSystemBars(activity)
        AndroidView(factory = { TouchView(it, "Touch every square", onChange = {}, onHold = onClose) }, modifier = Modifier.fillMaxSize())
    } else {
        var summary by remember { mutableStateOf("") }
        SecondScreenTest(
            activity,
            displayId,
            title = "Touch test",
            text = "Touch every square on the other display.\n\n$summary\n\n" +
                "If nothing happens there, it has no touch, or does not pass it on to apps.",
            onClose = onClose,
            onNext = null,
            make = { TouchView(it, "Touch every square", onChange = { text -> summary = text }, onHold = onClose) },
            update = {},
        )
    }
}

/** [make]'s View on another display, with the controls here, since that display may have no touch. */
@Composable
private fun <T : View> SecondScreenTest(
    activity: Activity,
    displayId: Int,
    title: String,
    text: String,
    onClose: () -> Unit,
    onNext: (() -> Unit)?,
    make: (Context) -> T,
    update: (T) -> Unit,
) {
    val display = connectedDisplays(activity).firstOrNull { it.displayId == displayId }
    var refused by remember { mutableStateOf(false) }
    var view by remember { mutableStateOf<T?>(null) }
    if (display != null && !refused) {
        OnSecondScreen(
            activity,
            display,
            onBack = onClose,
            onRefused = { refused = true },
            make = { context -> make(context).also { view = it } },
        )
    }
    LaunchedEffect(view, text) { view?.let(update) }
    val problem = if (display == null) GONE else if (refused) REFUSED else null
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(title) },
        text = { Text(problem ?: text) },
        confirmButton = { TextButton(onClick = onClose) { Text("Close") } },
        dismissButton = { if (onNext != null && problem == null) TextButton(onClick = onNext) { Text("Next") } },
    )
}

@Composable
private fun OnSecondScreen(activity: Activity, display: Display, onBack: () -> Unit, onRefused: () -> Unit, make: (Context) -> View) {
    DisposableEffect(display.displayId) {
        val screen = SecondScreen.show(activity, display, onBack, make)
        if (screen == null) onRefused()
        onDispose { screen?.dismiss() }
    }
}

/** Kept up to date while a test is open. */
@Composable
private fun connectedDisplays(activity: Activity): List<Display> {
    val manager = remember(activity) { activity.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager }
    var displays by remember(manager) { mutableStateOf(manager.displays.toList()) }
    DisposableEffect(manager) {
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) {
                displays = manager.displays.toList()
            }

            override fun onDisplayRemoved(displayId: Int) {
                displays = manager.displays.toList()
            }

            override fun onDisplayChanged(displayId: Int) = Unit
        }
        manager.registerDisplayListener(listener, Handler(Looper.getMainLooper()))
        onDispose { manager.unregisterDisplayListener(listener) }
    }
    return displays
}

@Suppress("DEPRECATION") // Activity.getDisplay needs API 30.
private fun Activity.displayId(): Int = windowManager.defaultDisplay.displayId

/** They would cover part of a test, and an app cannot dim them. */
@Composable
private fun HideSystemBars(activity: Activity) {
    DisposableEffect(activity) {
        val controller = activity.window.hideSystemBars(activity.window.decorView)
        onDispose { controller.show(WindowInsetsCompat.Type.systemBars()) }
    }
}
