package com.example.androidinfo.data.cards

import com.example.androidinfo.data.Api
import com.example.androidinfo.data.Gates
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.group
import com.example.androidinfo.data.readers.BuildInfo
import com.example.androidinfo.data.readers.IdentifiersSnapshot
import com.example.androidinfo.data.readers.VolumeSnapshot
import java.text.DateFormat
import java.util.Date

/**
 * Every identifier an app might look for, grouped by who else sees the same value: every app
 * on the device, every app until the next restart, or this app alone. Android has closed most
 * device-wide identifiers over the years; a closed one says since when.
 */
object IdentifiersCard {
    const val ID = "identifiers"
    const val TITLE = "Identifiers"

    private const val MINUTE_MS = 60_000L

    fun section(
        ids: IdentifiersSnapshot,
        volumes: List<VolumeSnapshot>?,
        gates: Gates,
        build: BuildInfo,
        uptimeMs: Long?,
        wallClockMs: Long?,
    ): InfoSection {
        val removable = volumes.orEmpty().filter { it.removable && !it.uuid.isNullOrEmpty() }
        return InfoSection(
            id = ID,
            title = TITLE,
            groups = listOf(
                group("Whole device (same for every app)") {
                    row("Device name") { ids.deviceName ?: "Not reported" }
                    row("Serial number") {
                        if (build.apiLevel < Api.O) ids.serial ?: "Not reported" else closedSince("8")
                    }
                    if (build.apiLevel < Api.Q) {
                        gatedRow("IMEI", gates.phone) { ids.imei ?: "Not reported" }
                        gatedRow("SIM serial (ICCID)", gates.phone) { ids.simSerial ?: "Not reported" }
                    } else {
                        row("IMEI") { closedSince("10") }
                        row("SIM serial (ICCID)") { closedSince("10") }
                    }
                    row("Wi-Fi MAC address") {
                        ids.wifiMac ?: if (build.apiLevel >= Api.R) closedSince("11") else "Not reported by this device"
                    }
                    row("Bluetooth MAC address") { closedSince("6") }
                    row("SoC serial number") { ids.socSerial ?: "Not exposed on this device" }
                    if (removable.isEmpty()) {
                        row("Removable storage ID") { "None present" }
                    } else {
                        for (volume in removable) row("Storage ID: ${volume.title}") { volume.uuid }
                    }
                },
                group("This boot only (same for every app until restart)") {
                    row("Boot ID") { ids.bootId ?: "Not exposed on this device" }
                    row("Boot count") {
                        if (build.apiLevel >= Api.N) ids.bootCount ?: "Not reported" else "Reported from Android 7 only"
                    }
                    row("Started at") { startedAt(uptimeMs, wallClockMs) }
                },
                group("This app only (different in every app)") {
                    row("Android ID") { ids.androidId ?: "Not reported" }
                    row("Widevine device ID") { ids.widevineId ?: "Not reported" }
                },
            ),
        )
    }

    private fun closedSince(android: String) = "Closed to apps since Android $android"

    /** Rounded to the minute, so the two clocks drifting by a moment does not change the row. */
    fun startedAt(uptimeMs: Long?, wallClockMs: Long?): String? {
        if (uptimeMs == null || wallClockMs == null) return null
        val started = (wallClockMs - uptimeMs + MINUTE_MS / 2) / MINUTE_MS * MINUTE_MS
        return DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(started))
    }
}
