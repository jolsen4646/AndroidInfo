package com.example.androidinfo.data.cards

import android.annotation.SuppressLint
import android.content.pm.PackageManager
import com.example.androidinfo.data.Api
import com.example.androidinfo.data.Formatters
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.Names
import com.example.androidinfo.data.group
import com.example.androidinfo.data.readers.BuildInfo
import com.example.androidinfo.data.readers.FeaturesSnapshot
import com.example.androidinfo.data.readers.LocationProviderSnapshot
import com.example.androidinfo.data.readers.LocationSnapshot
import com.example.androidinfo.data.yesNo

/** InlinedApi: newer feature names are plain strings, safe to look up on platforms that do not declare them. */
@SuppressLint("InlinedApi")
object LocationCard {
    fun section(location: LocationSnapshot, features: FeaturesSnapshot?, build: BuildInfo): InfoSection {
        val bands = bands(location)
        return InfoSection(
            id = "location",
            title = "Location",
            groups = listOfNotNull(
                group {
                    row("GPS / GNSS receiver") { features?.has(PackageManager.FEATURE_LOCATION_GPS)?.let(::yesNo) }
                    row("Network location") { features?.has(PackageManager.FEATURE_LOCATION_NETWORK)?.let(::yesNo) }
                    if (build.apiLevel >= Api.P) {
                        row("Location switched on") { location.locationEnabled?.let(::yesNo) }
                    }
                    row("Live position and satellites") { "Not shown: needs the location permission" }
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
                            ?.map { (constellation, signals) ->
                                "$constellation: " + signals.map { signal ->
                                    Names.gnssBand(signal.frequencyMhz) ?: "${Formatters.decimal(signal.frequencyMhz)} MHz"
                                }.distinct().joinToString(", ")
                            }
                            ?.joinToString("\n")
                    }
                },
                location.capabilities?.takeIf { it.isNotEmpty() }?.let { capabilities ->
                    group("GNSS capabilities") {
                        for ((name, supported) in capabilities) row(name) { yesNo(supported) }
                    }
                },
                group("Providers") {
                    if (location.providers.isEmpty()) row("Providers") { "None reported" }
                    for (provider in location.providers) row(provider.name) { describe(provider) }
                },
            ),
        )
    }

    /** Band names from the listed signals, or failing that from the antenna characterisation. */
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
}
