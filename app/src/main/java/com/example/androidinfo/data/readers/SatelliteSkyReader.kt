package com.example.androidinfo.data.readers

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.location.GnssStatus
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.annotation.RequiresApi
import com.example.androidinfo.data.AppLog
import com.example.androidinfo.data.guarded

/** One satellite. [constellation] is a `GnssStatus.CONSTELLATION_*` value; [signalDbHz] its carrier-to-noise density. */
data class GnssSatelliteSnapshot(val constellation: Int, val signalDbHz: Float, val usedInFix: Boolean)

data class PositionSnapshot(
    val latitude: Double,
    val longitude: Double,
    val accuracyMetres: Float?,
    val altitudeMetres: Double?,
    val provider: String?,
    /** Wall-clock time of the fix. */
    val timeMs: Long,
)

data class SkySnapshot(
    /** The receiver is on and being listened to. */
    val listening: Boolean,
    /** Null until the receiver has reported at least once. */
    val satellites: List<GnssSatelliteSnapshot>?,
    /** The latest fix received while listening. */
    val position: PositionSnapshot?,
)

/**
 * The one reader that has to stay switched on: satellites are only reported while the GPS
 * receiver is running. The view model starts it while the Location card is open and stops
 * it otherwise, so the receiver is never left on. Needs precise location; without it,
 * [setActive] does nothing.
 */
object SatelliteSkyReader {
    private const val INTERVAL_MS = 1_000L

    private var listening = false
    @Volatile private var satellites: List<GnssSatelliteSnapshot>? = null
    @Volatile private var position: PositionSnapshot? = null
    private var statusCallback: Any? = null

    private val locationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            position = position(location)
        }

        // Abstract before API 30, so they must be implemented for older devices.
        @Deprecated("Deprecated in the platform")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
        override fun onProviderEnabled(provider: String) = Unit
        override fun onProviderDisabled(provider: String) = Unit
    }

    fun read(): SkySnapshot = SkySnapshot(listening, satellites, position)

    fun position(location: Location): PositionSnapshot = PositionSnapshot(
        latitude = location.latitude,
        longitude = location.longitude,
        accuracyMetres = if (location.hasAccuracy()) location.accuracy else null,
        altitudeMetres = if (location.hasAltitude()) location.altitude else null,
        provider = location.provider,
        timeMs = location.time,
    )

    /** Starts or stops the receiver to match [wanted]. Safe to call repeatedly. */
    @Synchronized
    @SuppressLint("MissingPermission") // Checked on the first line.
    fun setActive(context: Context, wanted: Boolean) {
        val allowed = PermissionReader.granted(context, Manifest.permission.ACCESS_FINE_LOCATION)
        val start = wanted && allowed
        if (start == listening) return
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return
        if (start) {
            val hasGps = guarded { manager.allProviders.contains(LocationManager.GPS_PROVIDER) } == true
            if (!hasGps) return
            val started = guarded {
                manager.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER, INTERVAL_MS, 0f, locationListener, Looper.getMainLooper(),
                )
                true
            } == true
            if (!started) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) guarded { registerStatus(manager) }
            listening = true
            AppLog.info("GPS listening started (Location card open)")
        } else {
            guarded { manager.removeUpdates(locationListener) }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) guarded { unregisterStatus(manager) }
            listening = false
            AppLog.info("GPS listening stopped")
            satellites = null
            position = null
        }
    }

    @RequiresApi(Build.VERSION_CODES.N)
    @SuppressLint("MissingPermission")
    private fun registerStatus(manager: LocationManager) {
        val callback = object : GnssStatus.Callback() {
            override fun onSatelliteStatusChanged(status: GnssStatus) {
                satellites = (0 until status.satelliteCount).map {
                    GnssSatelliteSnapshot(status.getConstellationType(it), status.getCn0DbHz(it), status.usedInFix(it))
                }
            }
        }
        manager.registerGnssStatusCallback(callback, Handler(Looper.getMainLooper()))
        statusCallback = callback
    }

    @RequiresApi(Build.VERSION_CODES.N)
    private fun unregisterStatus(manager: LocationManager) {
        (statusCallback as? GnssStatus.Callback)?.let(manager::unregisterGnssStatusCallback)
        statusCallback = null
    }
}
