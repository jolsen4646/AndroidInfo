package com.example.androidinfo.data.cards

import com.example.androidinfo.data.Api
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.group
import com.example.androidinfo.data.readers.BuildInfo
import com.example.androidinfo.data.readers.PowerSnapshot
import java.util.Locale

/**
 * How hot the device is and whether it is slowing down for it. The sensors keep the names their
 * maker gave them: those are not standard, so sorting them under CPU, GPU and so on would be a guess.
 */
object ThermalCard {
    const val ID = "thermal"
    const val TITLE = "Thermal"

    fun section(power: PowerSnapshot, build: BuildInfo): InfoSection = InfoSection(
        id = ID,
        title = TITLE,
        groups = listOf(
            group {
                if (build.apiLevel >= Api.Q) {
                    row("Thermal status") { power.thermalStatus?.let(::thermalStatus) }
                } else {
                    row("Thermal status") { "Reported from Android 10 only" }
                }
                if (build.apiLevel >= Api.R) {
                    row("Headroom") {
                        power.thermalHeadroom?.let { "${(it * 100).toInt()}% of the way to heavy throttling" }
                            ?: "Not reported by this device"
                    }
                }
                if (power.thermalZones.isEmpty()) row("Temperature sensors") { "None that apps can read" }
            },
            group("Temperature sensors") {
                val improbable = improbableZones(power.thermalZones.map { it.milliCelsius / 1000.0 })
                power.thermalZones.forEachIndexed { index, zone ->
                    row(zone.type) { flagged(celsius(zone.milliCelsius / 1000.0), improbable[index]) }
                }
            },
        ).filter { it.items.isNotEmpty() },
    )

    /**
     * A sensor that is not connected, or a "temperature" that is really something else, reads far
     * colder than the rest of the device. One far hotter may be real: a busy processor.
     */
    fun improbableZones(celsius: List<Double>): List<Boolean> {
        val median = celsius.sorted().getOrNull(celsius.size / 2)?.takeIf { celsius.size >= MIN_ZONES_TO_COMPARE }
        return celsius.map { it !in CELSIUS_RANGE || (median != null && it < median - MAX_BELOW_MEDIAN) }
    }

    /** What any sensor in a working device can read; the Battery card uses it too. */
    val CELSIUS_RANGE = -30.0..150.0
    private const val MAX_BELOW_MEDIAN = 25.0
    private const val MIN_ZONES_TO_COMPARE = 3

    fun celsius(degrees: Double): String = String.format(Locale.US, "%.1f °C", degrees)

    /** Shows what the device reported, whatever it is, and says so when it can hardly be true. */
    fun flagged(value: String, improbable: Boolean): String = if (improbable) "$value (improbable reading)" else value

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
