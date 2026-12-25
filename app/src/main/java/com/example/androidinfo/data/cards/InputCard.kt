package com.example.androidinfo.data.cards

import android.annotation.SuppressLint
import android.content.pm.PackageManager
import com.example.androidinfo.data.Api
import com.example.androidinfo.data.Formatters
import com.example.androidinfo.data.InfoAction
import com.example.androidinfo.data.InfoItem
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.Names
import com.example.androidinfo.data.group
import com.example.androidinfo.data.readers.BuildInfo
import com.example.androidinfo.data.readers.FeaturesSnapshot
import com.example.androidinfo.data.readers.InputSnapshot
import com.example.androidinfo.data.yesNo

/** InlinedApi: newer feature names are plain strings, safe to look up on platforms that do not declare them. */
@SuppressLint("InlinedApi")
object InputCard {
    fun section(input: InputSnapshot, features: FeaturesSnapshot?, build: BuildInfo): InfoSection {
        val vibrator = input.vibrator
        val scanners = Names.barcodeScanners(features?.sortedNames.orEmpty())
        return InfoSection(
            id = "input",
            title = "Input and haptics",
            groups = listOf(
                group("Touch") {
                    row("Touchscreen") { features?.has(PackageManager.FEATURE_TOUCHSCREEN)?.let(::yesNo) }
                    row("Multi-touch") { features?.let(::multiTouch) }
                    row("Stylus") {
                        yesNo(input.devices.any { "Stylus" in Names.inputKinds(it.sources) || "Bluetooth stylus" in Names.inputKinds(it.sources) })
                    }
                },
                group("Input devices (${input.devices.size + scanners.size})") {
                    if (input.devices.isEmpty() && scanners.isEmpty()) row("Input devices") { "None reported" }
                    for (device in input.devices) {
                        val details = listOfNotNull(
                            Names.inputKinds(device.sources).joinToString(", ").ifEmpty { "Buttons" },
                            listOfNotNull(
                                device.external?.let { if (it) "External" else "Built-in" },
                                if (device.vendorId != 0 || device.productId != 0) {
                                    "ID ${Formatters.usbId(device.vendorId, device.productId)}"
                                } else {
                                    null
                                },
                            ).joinToString(" · ").ifEmpty { null },
                        )
                        item(InfoItem(device.name, details.joinToString("\n")))
                    }
                    for ([model, _] in scanners) item(InfoItem(model, "Barcode scanner"))
                    item(InfoItem("Key and scanner test", "Shows each key pressed and what a scanner types", action = InfoAction.TestKeys))
                },
                group("Vibration") {
                    row("Vibrator") { vibrator?.present?.let(::yesNo) }
                    if (vibrator?.present == true) {
                        if (build.apiLevel >= Api.S) row("Vibrators") { vibrator.count }
                        if (build.apiLevel >= Api.O) row("Amplitude control") { vibrator.amplitudeControl?.let(::yesNo) }
                        rowIfPresent("Resonant frequency") { vibrator.resonantFrequency?.let { "${Formatters.decimal(it.toDouble(), 1)} Hz" } }
                        if (build.apiLevel >= Api.R) {
                            row("Built-in effects") {
                                vibrator.effects?.let { effects ->
                                    val known = effects.filter { it.second != null }
                                    if (known.isEmpty()) "Not reported by this device"
                                    else known.filter { it.second == true }.joinToString(", ") { it.first }.ifEmpty { "None" }
                                }
                            }
                            row("Haptic primitives") {
                                vibrator.primitives?.filter { it.second }?.joinToString(", ") { it.first }?.ifEmpty { "None" }
                            }
                        }
                        item(InfoItem("Vibration test", "Vibrates for half a second", action = InfoAction.TestVibration))
                    }
                },
            ),
        )
    }

    private fun multiTouch(features: FeaturesSnapshot): String = when {
        features.has(PackageManager.FEATURE_TOUCHSCREEN_MULTITOUCH_JAZZHAND) -> "5 or more fingers"
        features.has(PackageManager.FEATURE_TOUCHSCREEN_MULTITOUCH_DISTINCT) -> "2 or more fingers, tracked separately"
        features.has(PackageManager.FEATURE_TOUCHSCREEN_MULTITOUCH) -> "Basic two-finger gestures"
        else -> "No"
    }
}
