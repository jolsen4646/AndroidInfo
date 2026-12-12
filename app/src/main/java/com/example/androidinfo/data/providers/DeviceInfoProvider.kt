package com.example.androidinfo.data.providers

import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.SystemClock
import com.example.androidinfo.data.Formatters
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.group

object DeviceInfoProvider {
    fun load(context: Context): InfoSection = InfoSection(
        id = "device",
        title = "Device",
        groups = listOf(
            group {
                row("Manufacturer") { Build.MANUFACTURER }
                row("Brand") { Build.BRAND }
                row("Model") { Build.MODEL }
                row("Device (code name)") { Build.DEVICE }
                row("Product") { Build.PRODUCT }
                row("Board") { Build.BOARD }
                row("Hardware") { Build.HARDWARE }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    row("SoC manufacturer") { Build.SOC_MANUFACTURER }
                    row("SoC model") { Build.SOC_MODEL }
                    rowIfPresent("SKU") { Build.SKU.takeUnless { it == Build.UNKNOWN } }
                }
                row("Form factor") { formFactor(context) }
                row("Supported ABIs") { Build.SUPPORTED_ABIS.joinToString(", ") }
                row("Uptime") { Formatters.duration(SystemClock.elapsedRealtime()) }
            },
        ),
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
