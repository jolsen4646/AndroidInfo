package com.example.androidinfo

import android.annotation.SuppressLint
import android.content.pm.ApplicationInfo
import android.os.Bundle
import android.util.Log
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.androidinfo.data.AppLog
import com.example.androidinfo.ui.InfoScreen
import com.example.androidinfo.ui.InfoViewModel
import com.example.androidinfo.ui.theme.AndroidInfoTheme

class MainActivity : ComponentActivity() {
    /** The same one InfoScreen uses. */
    private val viewModel: InfoViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        startLogging()
        enableEdgeToEdge()
        setContent {
            AndroidInfoTheme {
                InfoScreen(viewModel)
            }
        }
    }

    /** Before anything else sees them, so that a scanner's Enter cannot press a button. */
    @SuppressLint("RestrictedApi") // A public method of Activity; only androidx's own override of it is marked.
    override fun dispatchKeyEvent(event: KeyEvent): Boolean = viewModel.onKey(event) || super.dispatchKeyEvent(event)

    /** Sends the app's log to logcat under one tag. Read it with `adb logcat -s AndroidInfo`. */
    private fun startLogging() {
        AppLog.debugEnabled = applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
        AppLog.sink = AppLog.Sink { level, message, error ->
            when (level) {
                AppLog.Level.DEBUG -> Log.d(AppLog.TAG, message, error)
                AppLog.Level.INFO -> Log.i(AppLog.TAG, message, error)
                AppLog.Level.WARN -> Log.w(AppLog.TAG, message, error)
                AppLog.Level.ERROR -> Log.e(AppLog.TAG, message, error)
            }
        }
    }
}
