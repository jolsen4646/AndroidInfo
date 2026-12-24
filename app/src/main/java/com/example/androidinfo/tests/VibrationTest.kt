package com.example.androidinfo.tests

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import com.example.androidinfo.data.AppLog

/** One vibration, half a second long, at the device's usual strength. */
object VibrationTest {
    private const val LENGTH_MS = 500L

    /** False when Android refused. It does not say so when the user has vibration switched off. */
    fun run(context: Context): Boolean = try {
        @Suppress("DEPRECATION") // The replacement needs API 31, and gives the same vibrator.
        val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(LENGTH_MS, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION") // VibrationEffect needs API 26.
            vibrator.vibrate(LENGTH_MS)
        }
        AppLog.info("Vibration test: started")
        true
    } catch (e: Exception) {
        AppLog.info("Vibration test: failed, ${e.javaClass.simpleName}")
        false
    }
}
