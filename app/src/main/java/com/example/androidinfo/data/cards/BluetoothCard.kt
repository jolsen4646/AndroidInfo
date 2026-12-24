package com.example.androidinfo.data.cards

import android.content.pm.PackageManager
import com.example.androidinfo.data.Api
import com.example.androidinfo.data.Gates
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.group
import com.example.androidinfo.data.readers.BluetoothSnapshot
import com.example.androidinfo.data.readers.BuildInfo
import com.example.androidinfo.data.readers.FeaturesSnapshot
import com.example.androidinfo.data.readers.PairedDeviceSnapshot
import com.example.androidinfo.data.yesNo

object BluetoothCard {
    const val ID = "bluetooth"
    const val TITLE = "Bluetooth"

    fun section(bluetooth: BluetoothSnapshot?, gates: Gates, features: FeaturesSnapshot?, build: BuildInfo): InfoSection {
        if (bluetooth == null) {
            return InfoSection(ID, TITLE, listOf(group { row("Bluetooth") { "No Bluetooth adapter" } }))
        }
        val paired = bluetooth.pairedDevices
        return InfoSection(
            id = ID,
            title = TITLE,
            groups = listOfNotNull(
                group {
                    row("Bluetooth") { features?.has(PackageManager.FEATURE_BLUETOOTH)?.let(::yesNo) }
                    row("Low Energy") { features?.has(PackageManager.FEATURE_BLUETOOTH_LE)?.let(::yesNo) }
                    row("Switched on") { bluetooth.enabled?.let(::yesNo) }
                    gatedRow("Device name", gates.bluetooth) { bluetooth.name }
                    if (!gates.bluetooth.open || paired == null) {
                        gatedRow("Paired devices", gates.bluetooth) {
                            if (bluetooth.enabled == false) "Switch Bluetooth on to list them" else null
                        }
                    } else if (paired.isEmpty()) {
                        row("Paired devices") { if (bluetooth.enabled == false) "Switch Bluetooth on to list them" else "None" }
                    }
                },
                if (gates.bluetooth.open && !paired.isNullOrEmpty()) {
                    group("Paired devices (${paired.size})") {
                        for (device in paired) row(device.name?.ifBlank { null } ?: "Unnamed device") { describe(device) }
                    }
                } else {
                    null
                },
                if (build.apiLevel >= Api.O) {
                    group("Low Energy features") {
                        val leFeatures = bluetooth.leFeatures
                        if (leFeatures == null) row("Low Energy features") { null }
                        leFeatures?.forEach { [name, supported] -> row(name) { yesNo(supported) } }
                        if (build.apiLevel >= Api.T) {
                            row("LE Audio") { bluetooth.leAudio?.let(::yesNo) ?: "Not reported (Bluetooth may be off)" }
                        }
                    }
                } else {
                    null
                },
            ),
        )
    }

    /** Its kind and radio, e.g. "Imaging · Classic". */
    fun describe(device: PairedDeviceSnapshot): String = listOfNotNull(
        majorClass(device.majorClass),
        when (device.type) {
            1 -> "Classic" // BluetoothDevice.DEVICE_TYPE_CLASSIC
            2 -> "Low Energy"
            3 -> "Classic + Low Energy"
            else -> null
        },
    ).joinToString(" · ").ifEmpty { "Paired" }

    /** `BluetoothClass.Device.Major.*` values. */
    fun majorClass(major: Int?): String? = when (major) {
        null -> null
        0x0100 -> "Computer"
        0x0200 -> "Phone"
        0x0300 -> "Network"
        0x0400 -> "Audio / video"
        0x0500 -> "Keyboard, mouse or controller"
        0x0600 -> "Imaging"
        0x0700 -> "Wearable"
        0x0800 -> "Toy"
        0x0900 -> "Health"
        else -> null
    }
}
