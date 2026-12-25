package com.example.androidinfo.data.cards

import com.example.androidinfo.data.Formatters
import com.example.androidinfo.data.InfoItem
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.group
import com.example.androidinfo.data.yesNo
import android.os.BatteryManager
import com.example.androidinfo.data.cards.ThermalCard.CELSIUS_RANGE
import com.example.androidinfo.data.cards.ThermalCard.celsius
import com.example.androidinfo.data.cards.ThermalCard.flagged
import com.example.androidinfo.data.readers.BatterySnapshot
import com.example.androidinfo.data.readers.PowerSnapshot
import java.util.Locale
import kotlin.math.abs

object BatteryCard {
    fun section(battery: BatterySnapshot, power: PowerSnapshot?): InfoSection = InfoSection(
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
                row("Temperature") { battery.temperature?.let { flagged(celsius(it / 10.0), it / 10.0 !in CELSIUS_RANGE) } }
                row("Voltage") { battery.voltageMv?.let { flagged(String.format(Locale.US, "%.3f V", it / 1000.0), it < MIN_MILLIVOLTS) } }
                row("Technology") { battery.technology }
                row("Current") { battery.currentMicroAmps?.let { flagged(milli(it, "A"), currentIsImprobable(it, battery)) } }
                row("Remaining charge") { battery.chargeCounterMicroAh?.let { flagged(milli(it, "Ah"), chargeIsImprobable(it, battery)) } }
                if (battery.cycleCountSupported) {
                    row("Charge cycles") { battery.cycleCount?.takeIf { it > 0 } ?: "Not reported" }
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

    /** Below one milli-unit the micro value is shown, so that a tiny reading does not look like a zero. */
    private fun milli(micro: Int, unit: String): String =
        if (abs(micro) < 1000) "$micro µ$unit" else String.format(Locale.US, "%.0f m$unit", micro / 1000.0)

    /**
     * Under 1 mA with the screen on, unless a nearly full battery is just being topped up. The LANDI
     * M20 reports 367 µA while charging, probably milliamps in the wrong unit.
     */
    private fun currentIsImprobable(microAmps: Int, battery: BatterySnapshot): Boolean = abs(microAmps) < 1000 &&
        when (battery.status) {
            BatteryManager.BATTERY_STATUS_DISCHARGING -> true
            BatteryManager.BATTERY_STATUS_CHARGING -> (battery.percent ?: 100) < NEARLY_FULL_PERCENT
            else -> false
        }

    /** Charge and level together imply a full capacity; no Android device has one this small. The LANDI M20 reports 1 µAh at 92%. */
    private fun chargeIsImprobable(microAh: Int, battery: BatterySnapshot): Boolean {
        val fraction = battery.fraction?.takeIf { it > 0f } ?: return false
        return microAh / fraction < MIN_CAPACITY_MICRO_AH
    }

    private const val MIN_MILLIVOLTS = 2_000
    private const val MIN_CAPACITY_MICRO_AH = 100_000f
    private const val NEARLY_FULL_PERCENT = 95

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
}
