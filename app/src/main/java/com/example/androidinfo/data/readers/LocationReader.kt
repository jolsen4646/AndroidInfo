package com.example.androidinfo.data.readers

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.location.LocationManager
import android.os.Build
import com.example.androidinfo.data.guarded

data class LocationProviderSnapshot(
    val name: String,
    val enabled: Boolean?,
    /** `ProviderProperties` values; null before API 31 or when not reported. */
    val accuracy: Int?,
    val powerUsage: Int?,
    val needsSatellite: Boolean?,
    val needsNetwork: Boolean?,
    val needsCell: Boolean?,
)

/** One signal the GNSS chip can track. [constellation] is a `GnssStatus.CONSTELLATION_*` value. */
data class GnssSignalSnapshot(val constellation: Int, val frequencyMhz: Double, val codeType: String?)

/**
 * What can be learned about positioning without a location permission: no fix, no satellites
 * in view. Null fields need a newer Android version or were not reported.
 */
data class LocationSnapshot(
    /** The master location switch; null if it cannot be told. */
    val locationEnabled: Boolean?,
    val providers: List<LocationProviderSnapshot>,
    val gnssModel: String?,
    val gnssYear: Int?,
    /** Capability name to supported; null before API 30. */
    val capabilities: List<Pair<String, Boolean>>?,
    /** Carrier frequencies the antennas are characterized for; null before API 31. */
    val antennaFrequenciesMhz: List<Double>?,
    /** Null before API 34, or when the chip does not list them. */
    val signals: List<GnssSignalSnapshot>?,
    /** The most recent fix any provider holds; null without a location permission, or if there is none. */
    val lastPosition: PositionSnapshot?,
)

object LocationReader {
    fun read(context: Context): LocationSnapshot {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val capabilities = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) guarded { manager.gnssCapabilities } else null
        val providers = guarded { manager.allProviders }.orEmpty().sorted().map { provider(manager, it) }
        return LocationSnapshot(
            locationEnabled = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) guarded { manager.isLocationEnabled } else switchedOn(providers),
            providers = providers,
            gnssModel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) guarded { manager.gnssHardwareModelName } else null,
            gnssYear = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) guarded { manager.gnssYearOfHardware }?.takeIf { it > 0 } else null,
            capabilities = capabilities?.let { c ->
                buildList {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        add("Raw measurements" to c.hasMeasurements())
                        add("Navigation messages" to c.hasNavigationMessages())
                        add("Antenna info" to c.hasAntennaInfo())
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        add("Single-shot fix" to c.hasSingleShotFix())
                        add("Scheduling" to c.hasScheduling())
                        add("Geofencing" to c.hasGeofencing())
                        add("Low power mode" to c.hasLowPowerMode())
                        add("On-demand time" to c.hasOnDemandTime())
                        add("Assisted (MSA)" to c.hasMsa())
                        add("Assisted (MSB)" to c.hasMsb())
                        add("Satellite blocklist" to c.hasSatelliteBlocklist())
                        add("Satellite PVT" to c.hasSatellitePvt())
                        add("Measurement corrections" to c.hasMeasurementCorrections())
                        add("Correlation vectors" to c.hasMeasurementCorrelationVectors())
                        add("Power reporting" to c.hasPowerTotal())
                    }
                }
            },
            antennaFrequenciesMhz = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                guarded { manager.gnssAntennaInfos?.map { it.carrierFrequencyMHz } }
            } else {
                null
            },
            signals = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                guarded {
                    capabilities?.gnssSignalTypes?.map {
                        GnssSignalSnapshot(it.constellationType, it.carrierFrequencyHz / 1e6, it.codeType)
                    }
                }
            } else {
                null
            },
            lastPosition = lastPosition(context, manager),
        )
    }

    @SuppressLint("MissingPermission") // Checked on the first line.
    private fun lastPosition(context: Context, manager: LocationManager): PositionSnapshot? {
        val allowed = PermissionReader.granted(context, Manifest.permission.ACCESS_FINE_LOCATION) ||
            PermissionReader.granted(context, Manifest.permission.ACCESS_COARSE_LOCATION)
        if (!allowed) return null
        return guarded { manager.allProviders }.orEmpty()
            .mapNotNull { guarded { manager.getLastKnownLocation(it) } }
            .maxByOrNull { it.time }
            ?.let(SatelliteSkyReader::position)
    }

    /**
     * Before Android 9 the location switch only turned the providers on and off, so it is on when any
     * of them is. The passive one never finds a position itself and always counts as on.
     */
    fun switchedOn(providers: List<LocationProviderSnapshot>): Boolean? =
        providers.filter { it.name != LocationManager.PASSIVE_PROVIDER }.mapNotNull { it.enabled }.ifEmpty { null }?.any { it }

    private fun provider(manager: LocationManager, name: String): LocationProviderSnapshot {
        val enabled = guarded { manager.isProviderEnabled(name) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val properties = guarded { manager.getProviderProperties(name) }
            if (properties != null) {
                return LocationProviderSnapshot(
                    name = name,
                    enabled = enabled,
                    accuracy = properties.accuracy,
                    powerUsage = properties.powerUsage,
                    needsSatellite = properties.hasSatelliteRequirement(),
                    needsNetwork = properties.hasNetworkRequirement(),
                    needsCell = properties.hasCellRequirement(),
                )
            }
        }
        return LocationProviderSnapshot(name, enabled, null, null, null, null, null)
    }
}
