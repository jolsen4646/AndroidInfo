package com.example.androidinfo

import android.content.pm.ApplicationInfo
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.androidinfo.data.AppLog
import com.example.androidinfo.ui.InfoScreen
import com.example.androidinfo.ui.theme.AndroidInfoTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        startLogging()
        enableEdgeToEdge()
        setContent {
            AndroidInfoTheme {
                InfoScreen()
            }
        }
    }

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
