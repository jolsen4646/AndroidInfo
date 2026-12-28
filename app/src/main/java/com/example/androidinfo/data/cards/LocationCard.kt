package com.example.androidinfo.data.cards

import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.location.LocationManager
import com.example.androidinfo.data.Api
import com.example.androidinfo.data.Formatters
import com.example.androidinfo.data.Gates
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.Names
import com.example.androidinfo.data.group
import com.example.androidinfo.data.readers.BuildInfo
import com.example.androidinfo.data.readers.FeaturesSnapshot
import com.example.androidinfo.data.readers.LocationProviderSnapshot
import com.example.androidinfo.data.readers.LocationSnapshot
import com.example.androidinfo.data.readers.PositionSnapshot
import com.example.androidinfo.data.readers.GnssSatelliteSnapshot
import com.example.androidinfo.data.readers.SkySnapshot
import com.example.androidinfo.data.yesNo
import java.util.Locale

/** InlinedApi: newer feature names are plain strings, safe to look up on platforms that do not declare them. */
@SuppressLint("InlinedApi")
object LocationCard {
    private const val SWITCHED_OFF = "Location is switched off"

    /** [nowMs] is the wall-clock time of the reading, used only for the age of the last fix. */
    fun section(
        location: LocationSnapshot,
        sky: SkySnapshot?,
        gates: Gates,
        features: FeaturesSnapshot?,
        build: BuildInfo,
        nowMs: Long?,
    ): InfoSection {
        val bands = bands(location)
        val noReceiver = features?.has(PackageManager.FEATURE_LOCATION_GPS) == false &&
            location.providers.none { it.name == LocationManager.GPS_PROVIDER }
        return InfoSection(
            id = "location",
            title = "Location",
            groups = listOfNotNull(
                group {
                    row("GPS / GNSS receiver") { features?.has(PackageManager.FEATURE_LOCATION_GPS)?.let(::yesNo) }
                    row("Network location") { features?.has(PackageManager.FEATURE_LOCATION_NETWORK)?.let(::yesNo) }
                    row("Location switched on") { location.locationEnabled?.let(::yesNo) }
                    gatedRow("Position", gates.location) {
                        (sky?.position ?: location.lastPosition)?.let { describe(it, nowMs) }
                            ?: if (location.locationEnabled == false) SWITCHED_OFF else "No fix yet"
                    }
                },
                group("Satellites") {
                    val satellites = sky?.satellites
                    when {
                        // Nothing a permission could unlock, so no prompt either.
                        noReceiver -> row("Satellites in view") { "No GPS receiver" }
                        build.apiLevel < Api.N -> row("Satellites in view") { "Reported from Android 7 only" }
                        !gates.preciseLocation.open || satellites == null -> gatedRow("Satellites in view", gates.preciseLocation) {
                            when {
                                location.locationEnabled == false -> SWITCHED_OFF
                                else -> "Searching…"
                            }
                        }
                        else -> {
                            row("In view") { satellites.size }
                            row("Used in fix") { satellites.count { it.usedInFix } }
                            for ([constellation, group] in satellites.groupBy { Names.gnssConstellation(it.constellation) }.toSortedMap()) {
                                row(constellation) { describe(group) }
                            }
                        }
                    }
                },
                group("GNSS hardware") {
                    if (build.apiLevel >= Api.P) {
                        row("Chip") { location.gnssModel ?: "Not reported" }
                        row("Hardware year") { location.gnssYear ?: "Not reported" }
                    } else {
                        row("Chip") { "Reported from Android 9 only" }
                    }
                    if (build.apiLevel >= Api.S) {
                        row("Frequency bands") { bands.ifEmpty { null }?.joinToString(", ") ?: "Not reported" }
                        if (bands.isNotEmpty()) {
                            row("Dual-frequency") { yesNo(bands.size > 1) }
                        }
                    }
                    rowIfPresent("Signals") {
                        location.signals?.takeIf { it.isNotEmpty() }
                            ?.groupBy { Names.gnssConstellation(it.constellation) }
                            ?.map { [constellation, signals] ->
                                "$constellation: " + signals.map { signal ->
                                    Names.gnssBand(signal.frequencyMhz) ?: "${Formatters.decimal(signal.frequencyMhz)} MHz"
                                }.distinct().joinToString(", ")
                            }
                            ?.joinToString("\n")
                    }
                },
                location.capabilities?.takeIf { it.isNotEmpty() }?.let { capabilities ->
                    group("GNSS capabilities") {
                        for ([name, supported] in capabilities) row(name) { yesNo(supported) }
                    }
                },
                group("Providers") {
                    if (location.providers.isEmpty()) row("Providers") { "None reported" }
                    for (provider in location.providers) row(provider.name) { describe(provider) }
                },
            ),
        )
    }

    /** Band names from the listed signals, or failing that from the antenna characterization. */
    private fun bands(location: LocationSnapshot): List<String> {
        val frequencies = location.signals?.map { it.frequencyMhz }?.takeIf { it.isNotEmpty() }
            ?: location.antennaFrequenciesMhz.orEmpty()
        return frequencies.sorted().reversed()
            .map { Names.gnssBand(it) ?: "${Formatters.decimal(it)} MHz" }
            .distinct()
    }

    private fun describe(provider: LocationProviderSnapshot): String {
        val needs = listOfNotNull(
            "satellites".takeIf { provider.needsSatellite == true },
            "network".takeIf { provider.needsNetwork == true },
            "cell".takeIf { provider.needsCell == true },
        )
        return listOfNotNull(
            provider.enabled?.let { if (it) "Enabled" else "Disabled" },
            when (provider.accuracy) {
                1 -> "fine accuracy" // ProviderProperties.ACCURACY_FINE
                2 -> "coarse accuracy" // ACCURACY_COARSE
                else -> null
            },
            when (provider.powerUsage) {
                1 -> "low power" // ProviderProperties.POWER_USAGE_LOW
                2 -> "medium power"
                3 -> "high power"
                else -> null
            },
            needs.takeIf { it.isNotEmpty() }?.let { "needs ${it.joinToString(" + ")}" },
        ).joinToString(" · ")
    }

    private fun describe(position: PositionSnapshot, nowMs: Long?): String = listOfNotNull(
        String.format(Locale.US, "%.5f, %.5f", position.latitude, position.longitude),
        listOfNotNull(
            position.accuracyMetres?.let { "± ${it.toInt()} m" },
            position.altitudeMetres?.let { "altitude ${it.toInt()} m" },
        ).joinToString(" · ").ifEmpty { null },
        listOfNotNull(
            position.provider,
            nowMs?.let { now -> (now - position.timeMs).takeIf { it >= 0 }?.let { "${Formatters.duration(it)} ago" } },
        ).joinToString(" · ").ifEmpty { null },
    ).joinToString("\n")

    private fun describe(satellites: List<GnssSatelliteSnapshot>): String {
        val heard = satellites.filter { it.signalDbHz > 0f }
        val strength = if (heard.isEmpty()) "" else " · avg ${heard.map { it.signalDbHz }.average().toInt()} dB-Hz"
        return "${satellites.size} in view, ${satellites.count { it.usedInFix }} used$strength"
    }
}
