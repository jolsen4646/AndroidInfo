package com.example.androidinfo.data.providers

import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.SystemClock
import com.example.androidinfo.data.Formatters
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.group

object DeviceInfoProvider {
    fun load(context: Context, build: BuildInfo): InfoSection = InfoSection(
        id = "device",
        title = "Device",
        groups = listOf(
            group {
                row("Manufacturer") { build.manufacturer }
                row("Brand") { build.brand }
                row("Model") { build.model }
                row("Device (code name)") { build.device }
                row("Product") { build.product }
                row("Board") { build.board }
                row("Hardware") { build.hardware }
                if (build.apiLevel >= 31) {
                    row("SoC manufacturer") { build.socManufacturer ?: "unknown" }
                    row("SoC model") { build.socModel ?: "unknown" }
                    rowIfPresent("SKU") { build.sku }
                }
                row("Form factor") { formFactor(context) }
                row("Supported ABIs") { build.supportedAbis.joinToString(", ") }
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
