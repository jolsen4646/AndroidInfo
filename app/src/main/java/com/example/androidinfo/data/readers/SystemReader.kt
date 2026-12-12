package com.example.androidinfo.data.readers

import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import com.example.androidinfo.data.guarded

/** Runtime facts about the system that are not `Build` constants. */
data class SystemSnapshot(
    val formFactor: String?,
    /** Reported by the radio once it is up, so it can be null early after boot. */
    val baseband: String?,
    val kernelName: String?,
    val kernelVersion: String?,
    val architecture: String?,
    val vmName: String?,
    val vmVersion: String?,
)

object SystemReader {
    fun read(context: Context): SystemSnapshot = SystemSnapshot(
        formFactor = guarded { formFactor(context) },
        baseband = guarded { Build.getRadioVersion() },
        kernelName = System.getProperty("os.name"),
        kernelVersion = System.getProperty("os.version"),
        architecture = System.getProperty("os.arch"),
        vmName = System.getProperty("java.vm.name"),
        vmVersion = System.getProperty("java.vm.version"),
    )

    private fun formFactor(context: Context): String {
        val pm = context.packageManager
        return when {
            pm.hasSystemFeature(PackageManager.FEATURE_WATCH) -> "Watch"
            pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK) -> "TV"
            pm.hasSystemFeature(PackageManager.FEATURE_AUTOMOTIVE) -> "Automotive"
            pm.hasSystemFeature(PackageManager.FEATURE_PC) -> "PC"
            context.resources.configuration.smallestScreenWidthDp >= 600 -> "Tablet"
            context.resources.configuration.screenLayout and
                Configuration.SCREENLAYOUT_SIZE_MASK >= Configuration.SCREENLAYOUT_SIZE_LARGE -> "Tablet"
            else -> "Phone"
        }
    }
}
