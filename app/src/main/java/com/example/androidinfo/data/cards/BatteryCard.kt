package com.example.androidinfo.data.cards

import com.example.androidinfo.data.Formatters
import com.example.androidinfo.data.InfoItem
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.group
import com.example.androidinfo.data.yesNo
import android.os.BatteryManager
import com.example.androidinfo.data.readers.BatterySnapshot
import com.example.androidinfo.data.readers.BuildInfo
import com.example.androidinfo.data.readers.PowerSnapshot
import com.example.androidinfo.data.Api
import java.util.Locale

object BatteryCard {
    fun section(battery: BatterySnapshot, power: PowerSnapshot?, build: BuildInfo): InfoSection = InfoSection(
        id = "battery",
        title = "Battery",
        groups = listOf(
            // Without a battery (a mains-powered terminal) Android still fills in a level, voltage and
            // so on, but they are placeholders.
            if (battery.present == false) group { row("Present") { "No" } } else group {
                val percent = battery.percent
                if (percent != null) {
                    item(InfoItem("Level", "$percent%", battery.fraction))
                } else {
                    row("Level") { null }
                }
                row("Present") { battery.present?.let { if (it) "Yes" else "No" } }
                row("Status") { statusName(battery.status) }
                row("Power source") { plugged(battery.plugged) }
                row("Health") { health(battery.health) }
                row("Temperature") { battery.temperature?.let { String.format(Locale.US, "%.1f °C", it / 10.0) } }
                row("Voltage") { battery.voltageMv?.let { String.format(Locale.US, "%.3f V", it / 1000.0) } }
                row("Technology") { battery.technology }
                row("Current") { battery.currentMicroAmps?.let { String.format(Locale.US, "%.0f mA", it / 1000.0) } }
                row("Remaining charge") { battery.chargeCounterMicroAh?.let { "${it / 1000} mAh" } }
                if (battery.cycleCountSupported) {
                    row("Charge cycles") { battery.cycleCount?.takeIf { it > 0 } ?: "Not reported" }
                }
            },
            group("Thermal") {
                if (build.apiLevel >= Api.Q) {
                    row("Thermal status") { power?.thermalStatus?.let(::thermalStatus) }
                } else {
                    row("Thermal status") { "Reported from Android 10 only" }
                }
                if (build.apiLevel >= Api.R) {
                    row("Headroom") {
                        power?.let { p ->
                            p.thermalHeadroom?.let { "${(it * 100).toInt()}% of the way to heavy throttling" }
                                ?: "Not reported by this device"
                        }
                    }
                }
                for (zone in power?.thermalZones.orEmpty()) {
                    row(zone.type) { String.format(Locale.US, "%.1f °C", zone.milliCelsius / 1000.0) }
                }
            },
            group("Power management") {
                row("Battery saver") { power?.powerSaveMode?.let { if (it) "On" else "Off" } }
                row("Doze (device idle)") { power?.deviceIdle?.let { if (it) "Active" else "Not active" } }
                row("This app exempt from battery optimisation") { power?.exemptFromBatteryOptimisation?.let(::yesNo) }
                rowIfPresent("Time until full") { power?.chargeTimeRemainingMs?.let(Formatters::duration) }
            },
        ),
    )

    fun statusName(status: Int?): String? = when (status) {
        null -> null
        BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
        BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"
        BatteryManager.BATTERY_STATUS_FULL -> "Full"
        BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Not charging"
        else -> "Unknown"
    }

    private fun plugged(plugged: Int?): String? = when (plugged) {
        null, -1 -> null
        0 -> "Battery"
        BatteryManager.BATTERY_PLUGGED_AC -> "AC charger"
        BatteryManager.BATTERY_PLUGGED_USB -> "USB"
        BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless charger"
        BatteryManager.BATTERY_PLUGGED_DOCK -> "Dock"
        else -> "Other"
    }

    private fun health(health: Int?): String? = when (health) {
        null -> null
        BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
        BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheated"
        BatteryManager.BATTERY_HEALTH_DEAD -> "Dead"
        BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over voltage"
        BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
        BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> "Failure"
        else -> "Unknown"
    }

    /** `PowerManager.THERMAL_STATUS_*` values. */
    private fun thermalStatus(status: Int): String = when (status) {
        0 -> "Normal"
        1 -> "Light throttling"
        2 -> "Moderate throttling"
        3 -> "Severe throttling"
        4 -> "Critical"
        5 -> "Emergency"
        6 -> "Shutting down"
        else -> "Unknown"
    }
}
