package com.example.androidinfo.data.providers

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import com.example.androidinfo.data.InfoItem
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.group
import java.util.Locale

/** Battery state from the sticky battery broadcast. Polled once a second. */
object BatteryInfoProvider {
    fun load(context: Context): InfoSection {
        // A null receiver just returns the current sticky broadcast.
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val manager = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        fun extra(name: String): Int? = intent?.getIntExtra(name, -1)?.takeIf { it >= 0 }

        return InfoSection(
            id = "battery",
            title = "Battery",
            groups = listOf(
                group {
                    val level = extra(BatteryManager.EXTRA_LEVEL)
                    val scale = extra(BatteryManager.EXTRA_SCALE)
                    if (level != null && scale != null && scale > 0) {
                        item(InfoItem("Level", "${level * 100 / scale}%", level.toFloat() / scale))
                    } else {
                        row("Level") { null }
                    }
                    row("Present") { intent?.getBooleanExtra(BatteryManager.EXTRA_PRESENT, true)?.let { if (it) "Yes" else "No" } }
                    row("Status") { status(extra(BatteryManager.EXTRA_STATUS)) }
                    row("Power source") { plugged(intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1)) }
                    row("Health") { health(extra(BatteryManager.EXTRA_HEALTH)) }
                    row("Temperature") {
                        extra(BatteryManager.EXTRA_TEMPERATURE)?.let { String.format(Locale.US, "%.1f °C", it / 10.0) }
                    }
                    row("Voltage") {
                        extra(BatteryManager.EXTRA_VOLTAGE)?.let { String.format(Locale.US, "%.3f V", it / 1000.0) }
                    }
                    row("Technology") { intent?.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY) }
                    row("Current") {
                        manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
                            .takeIf { it != Int.MIN_VALUE && it != 0 }
                            ?.let { String.format(Locale.US, "%.0f mA", it / 1000.0) }
                    }
                    row("Remaining charge") {
                        manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)
                            .takeIf { it > 0 }?.let { "${it / 1000} mAh" }
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        row("Charge cycles") {
                            extra(BatteryManager.EXTRA_CYCLE_COUNT)?.takeIf { it > 0 } ?: "Not reported"
                        }
                    }
                },
            ),
        )
    }

    private fun status(status: Int?): String? = when (status) {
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
