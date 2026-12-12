package com.example.androidinfo.data.readers

import android.content.Context
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import com.example.androidinfo.data.SysFs
import com.example.androidinfo.data.guarded

data class ThermalZoneSnapshot(val type: String, val milliCelsius: Long)

/** Thermal and power-management state. Null fields need a newer Android version or were not reported. */
data class PowerSnapshot(
    /** A `PowerManager.THERMAL_STATUS_*` value; null before API 29. */
    val thermalStatus: Int?,
    /** Forecast 10 s ahead, where 1.0 is the point of severe throttling; null before API 30. */
    val thermalHeadroom: Float?,
    /** Kernel temperature sensors, on the few devices that let an app read them. */
    val thermalZones: List<ThermalZoneSnapshot>,
    val powerSaveMode: Boolean?,
    val deviceIdle: Boolean?,
    val exemptFromBatteryOptimisation: Boolean?,
    /** Null before API 28, when not charging, or when Android cannot estimate it. */
    val chargeTimeRemainingMs: Long?,
)

object PowerReader {
    /**
     * Android rate-limits the headroom forecast (asking more than about once a second returns
     * NaN), and the sensors move slowly, so both are kept for [SLOW_INTERVAL_MS] between reads.
     */
    private const val SLOW_INTERVAL_MS = 10_000L
    private const val FORECAST_SECONDS = 10
    private var slowReadAt = 0L
    private var headroom: Float? = null
    private var zones: List<ThermalZoneSnapshot> = emptyList()

    @Synchronized
    fun read(context: Context): PowerSnapshot {
        val power = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val battery = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val now = SystemClock.elapsedRealtime()
        if (slowReadAt == 0L || now - slowReadAt >= SLOW_INTERVAL_MS) {
            slowReadAt = now
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                // Keep the previous value when this read is refused, so the row does not flicker.
                guarded { power.getThermalHeadroom(FORECAST_SECONDS) }?.takeUnless { it.isNaN() }?.let { headroom = it }
            }
            zones = thermalZones()
        }
        return PowerSnapshot(
            thermalStatus = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) guarded { power.currentThermalStatus } else null,
            thermalHeadroom = headroom,
            thermalZones = zones,
            powerSaveMode = guarded { power.isPowerSaveMode },
            deviceIdle = guarded { power.isDeviceIdleMode },
            exemptFromBatteryOptimisation = guarded { power.isIgnoringBatteryOptimizations(context.packageName) },
            chargeTimeRemainingMs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                guarded { battery.computeChargeTimeRemaining() }?.takeIf { it > 0 }
            } else {
                null
            },
        )
    }

    private fun thermalZones(): List<ThermalZoneSnapshot> =
        SysFs.listOrNull("/sys/class/thermal").orEmpty()
            .filter { it.startsWith("thermal_zone") }
            .sortedBy { it.removePrefix("thermal_zone").toIntOrNull() ?: Int.MAX_VALUE }
            .mapNotNull { zone ->
                val type = SysFs.readTextOrNull("/sys/class/thermal/$zone/type") ?: return@mapNotNull null
                val temperature = SysFs.readLongOrNull("/sys/class/thermal/$zone/temp") ?: return@mapNotNull null
                ThermalZoneSnapshot(type, temperature)
            }
}
