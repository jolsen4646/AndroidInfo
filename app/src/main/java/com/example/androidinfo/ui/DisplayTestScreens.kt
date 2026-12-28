package com.example.androidinfo.ui

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowInsetsCompat
import com.example.androidinfo.tests.IdentifyView
import com.example.androidinfo.tests.NoticeView
import com.example.androidinfo.tests.OverlayStyle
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
    val fonts = overlayFonts()
    for (display in connectedDisplays(activity)) {
        // The mode is in the panel's natural orientation, as in the Displays card.
        val mode = display.mode
        val details = String.format(Locale.US, "%d × %d px, %.0f Hz", mode.physicalWidth, mode.physicalHeight, display.refreshRate)
        val lines = listOf(details, "Touch any screen to close")
        key(display.displayId) {
            val make = { context: Context -> IdentifyView(context, "${display.displayId}", display.name, lines, fonts, onClose) }
            if (display.displayId == activity.displayId()) {
                OnMainScreen(make)
            } else {
                OnSecondScreen(activity, display, onBack = onClose, onRefused = {}, make = make)
            }
        }
    }
}

/** The fonts of the NFC antenna locator's captions, for Views that cannot read the theme. */
@Composable
private fun overlayFonts(): OverlayStyle.Fonts {
    fun font(style: TextStyle) = OverlayStyle.Font(
        size = style.fontSize.value,
        height = style.lineHeight.value,
        letterSpacing = style.letterSpacing.value,
        medium = style.fontWeight == FontWeight.Medium,
    )
    return OverlayStyle.Fonts(title = font(MaterialTheme.typography.titleMedium), body = font(MaterialTheme.typography.bodyMedium))
}

/**
 * One pattern after another, each on every display at once, so that the displays can also be
 * compared. A tap on any of them moves all of them on; the test closes after the last pattern.
 */
@Composable
fun PatternTest(onClose: () -> Unit) {
    val activity = LocalActivity.current ?: return
    var pattern by rememberSaveable { mutableStateOf(TestPattern.BLACK) }
    var refused by remember { mutableStateOf(setOf<Int>()) }
    var hint by remember { mutableStateOf(true) }
    fun next() {
        pattern = pattern.next() ?: return onClose()
    }
    BackHandler(onBack = onClose)
    HideSystemBars(activity)
    LaunchedEffect(pattern) {
        hint = true
        delay(HINT_MS)
        hint = false
    }
    val fonts = overlayFonts()
    val displays = connectedDisplays(activity)
    val lines = if (!hint) {
        emptyList()
    } else {
        listOf(
            "${pattern.title} (${pattern.ordinal + 1} of ${TestPattern.entries.size})",
            pattern.lookFor,
            "Tap ${if (displays.size > 1) "any display" else "the screen"} for the next pattern",
            "Back closes the test",
        ) + displays.filter { it.displayId in refused }.map { "Display ${it.displayId} does not take content from apps, so it is not tested" }
    }
    for (display in displays) {
        if (display.displayId == activity.displayId()) continue
        key(display.displayId) {
            var view by remember { mutableStateOf<PatternView?>(null) }
            OnSecondScreen(
                activity,
                display,
                onBack = onClose,
                onRefused = { refused += display.displayId },
                make = { context -> PatternView(context, fonts, ::next).also { view = it } },
            )
            LaunchedEffect(view, pattern, lines) {
                view?.pattern = pattern
                view?.hint = lines
            }
        }
    }
    OnMainScreen(make = { PatternView(it, fonts, ::next) }) {
        it.pattern = pattern
        it.hint = lines
    }
}

/**
 * The grid on the display under test, and a notice on every other one, where a touch closes the test.
 *
 * The notices also keep the result right: a display with nothing of its own mirrors the main one, and
 * Android then counts touches on it as touches on the main one. On a SUNMI D3 PRO, touching the
 * customer display so filled squares in the main display's test, which could hide a dead spot. A
 * window of ours there keeps its touches there.
 */
@Composable
fun TouchTest(displayId: Int, onClose: () -> Unit) {
    val activity = LocalActivity.current ?: return
    val fonts = overlayFonts()
    val displays = connectedDisplays(activity)
    var refused by remember { mutableStateOf(false) }
    val problem = if (displays.none { it.displayId == displayId }) GONE else if (refused) REFUSED else null
    if (problem != null) {
        AlertDialog(
            onDismissRequest = onClose,
            title = { Text("Touch test") },
            text = { Text(problem) },
            confirmButton = { TextButton(onClick = onClose) { Text("Close") } },
        )
        return
    }
    BackHandler(onBack = onClose)
    HideSystemBars(activity)
    LockRotation(activity)
    val notice = listOf(
        "Display $displayId is being tested",
        "If it does not react, it has no touch, or does not pass it on to apps",
        "Touch here to close",
    )
    for (display in displays) {
        val tested = display.displayId == displayId
        key(display.displayId) {
            val make = { context: Context ->
                if (tested) TouchView(context, fonts, displays.size > 1, onClose) else NoticeView(context, fonts, notice, onClose)
            }
            if (display.displayId == activity.displayId()) {
                OnMainScreen(make)
            } else {
                OnSecondScreen(activity, display, onBack = onClose, onRefused = { if (tested) refused = true }, make = make)
            }
        }
    }
}

/**
 * [make]'s View over the whole main screen. Compose also passes touches on an Android View to what
 * lies under it, so a swipe in the touch test would scroll the list; the Box's own input stops that.
 */
@Composable
private fun <T : View> OnMainScreen(make: (Context) -> T, update: (T) -> Unit = {}) {
    Box(Modifier.fillMaxSize().pointerInput(Unit) {}) {
        AndroidView(factory = make, update = update, modifier = Modifier.fillMaxSize())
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

/**
 * Reaching every edge of a handheld device easily turns the screen, which would start the touch test
 * over. From Android 16 the system ignores this on tablets and other large screens.
 */
@Composable
private fun LockRotation(activity: Activity) {
    DisposableEffect(activity) {
        activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LOCKED
        onDispose { activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
    }
}

/** They would cover part of a test, and an app cannot dim them. */
@Composable
private fun HideSystemBars(activity: Activity) {
    DisposableEffect(activity) {
        val controller = activity.window.hideSystemBars(activity.window.decorView)
        onDispose { controller.show(WindowInsetsCompat.Type.systemBars()) }
    }
}
