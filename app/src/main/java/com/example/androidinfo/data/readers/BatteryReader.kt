package com.example.androidinfo.data.readers

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import com.example.androidinfo.data.guarded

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

/** Reads battery state from the sticky battery broadcast. Polled with the live readings. */
object BatteryReader {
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
}
