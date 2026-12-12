package com.example.androidinfo.data.readers

import android.content.Context
import com.example.androidinfo.data.guarded

/**
 * Android gives an ordinary app almost nothing about satellite messaging: no "supports
 * Satellite SOS" call exists. What is left is whether Google's Pixel Satellite app, which
 * provides Satellite SOS on Pixels, is installed.
 */
data class SatelliteSnapshot(val pixelSatelliteAppInstalled: Boolean)

object SatelliteReader {
    private const val PIXEL_SATELLITE_APP = "com.google.android.apps.stargate"

    fun read(context: Context): SatelliteSnapshot = SatelliteSnapshot(
        pixelSatelliteAppInstalled = guarded { context.packageManager.getPackageInfo(PIXEL_SATELLITE_APP, 0) } != null,
    )
}
