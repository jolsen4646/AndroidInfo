package com.example.androidinfo.data.providers

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import com.example.androidinfo.data.InfoItem
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.group
import com.example.androidinfo.data.guarded
import java.util.Locale

/** One reading of battery state. Null fields were not reported. */
data class BatterySnapshot(
    val level: Int?,
    val scale: Int?,
    val present: Boolean?,
    val status: Int?,
    val plugged: Int?,
    val health: Int?,
    /** Tenths of a degree Celsius. */
    val temperature: Int?,
    val voltageMv: Int?,
    val technology: String?,
    val currentMicroAmps: Int?,
    val chargeCounterMicroAh: Int?,
    /** False before API 34, where the cycle count is not available. */
    val cycleCountSupported: Boolean,
    val cycleCount: Int?,
) {
    val fraction: Float?
        get() = if (level != null && scale != null && scale > 0) level.toFloat() / scale else null
    val percent: Int?
        get() = if (level != null && scale != null && scale > 0) level * 100 / scale else null
}

/** Battery state from the sticky battery broadcast. Polled once a second. */
object BatteryInfoProvider {
    fun read(context: Context): BatterySnapshot {
        // A null receiver just returns the current sticky broadcast.
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val manager = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        fun extra(name: String): Int? = intent?.getIntExtra(name, -1)?.takeIf { it >= 0 }
        val cycleCountSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE

        return BatterySnapshot(
            level = extra(BatteryManager.EXTRA_LEVEL),
            scale = extra(BatteryManager.EXTRA_SCALE),
            present = intent?.getBooleanExtra(BatteryManager.EXTRA_PRESENT, true),
            status = extra(BatteryManager.EXTRA_STATUS),
            plugged = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1),
            health = extra(BatteryManager.EXTRA_HEALTH),
            temperature = extra(BatteryManager.EXTRA_TEMPERATURE),
            voltageMv = extra(BatteryManager.EXTRA_VOLTAGE),
            technology = intent?.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY),
            currentMicroAmps = guarded { manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) }
                ?.takeIf { it != Int.MIN_VALUE && it != 0 },
            chargeCounterMicroAh = guarded { manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER) }
                ?.takeIf { it > 0 },
            cycleCountSupported = cycleCountSupported,
            cycleCount = if (cycleCountSupported) extra(BatteryManager.EXTRA_CYCLE_COUNT) else null,
        )
    }

    fun section(battery: BatterySnapshot): InfoSection = InfoSection(
        id = "battery",
        title = "Battery",
        groups = listOf(
            group {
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
}
