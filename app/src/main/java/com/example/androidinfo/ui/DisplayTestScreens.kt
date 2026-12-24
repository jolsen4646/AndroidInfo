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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowInsetsCompat
import com.example.androidinfo.tests.IdentifyView
import com.example.androidinfo.tests.SecondScreen
import com.example.androidinfo.tests.hideSystemBars
import java.util.Locale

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
