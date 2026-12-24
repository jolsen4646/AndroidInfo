package com.example.androidinfo.tests

import android.app.Activity
import android.app.Presentation
import android.content.Context
import android.os.Bundle
import android.view.Display
import android.view.View
import android.view.Window
import android.view.WindowManager
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.androidinfo.R
import com.example.androidinfo.data.AppLog

/** Shows one View on a second display, in Android's standard way. See-through where the View is. */
class SecondScreen private constructor(activity: Activity, display: Display, private val content: (Context) -> View) :
    Presentation(activity, display, R.style.Theme_AndroidInfo_SecondScreen) {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val view = content(context)
        setContentView(view)
        window?.let {
            it.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
            it.hideSystemBars(view) // Some second displays have bars of their own.
        }
    }

    companion object {
        /** Null when the display does not take content from apps. [onBack] is for Back pressed after a touch there. */
        fun show(activity: Activity, display: Display, onBack: () -> Unit, content: (Context) -> View): SecondScreen? = try {
            SecondScreen(activity, display, content).apply {
                // Unplugging the display cancels this too, but does not end the test.
                setOnCancelListener { if (display.isValid) onBack() }
                show()
            }
        } catch (e: WindowManager.InvalidDisplayException) {
            AppLog.info("Second screen refused the test: ${e.javaClass.simpleName}")
            null
        }
    }
}

/** Hides the status and navigation bars of the display this window is on; a swipe from the edge shows them for a moment. */
fun Window.hideSystemBars(view: View): WindowInsetsControllerCompat {
    WindowCompat.setDecorFitsSystemWindows(this, false)
    return WindowCompat.getInsetsController(this, view).apply {
        systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        hide(WindowInsetsCompat.Type.systemBars())
    }
}
