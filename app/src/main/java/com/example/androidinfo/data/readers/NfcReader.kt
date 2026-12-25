package com.example.androidinfo.data.readers

import android.content.Context
import android.content.pm.ApplicationInfo
import android.nfc.NfcAdapter
import android.os.Build
import com.example.androidinfo.data.guarded
import com.example.androidinfo.nfc.NfcAntennaData

/**
 * One reading of NFC state. Fields that need an adapter, or a newer Android version, are
 * null without one. Whether the device *declares* NFC comes from [FeaturesSnapshot].
 */
data class NfcSnapshot(
    /**
     * A usable NFC adapter exists. The declared feature is fixed, but the reader can be in a part that
     * is unplugged (the customer display of the SUNMI D3 PRO), so the two can differ.
     */
    val adapterPresent: Boolean,
    val enabled: Boolean?,
    /** "Not supported", "Supported, on" or "Supported, off"; empty if unreadable; null before API 29. */
    val secureNfc: String?,
    /** Real antenna positions, or in debug builds a labeled sample; null when there are none. */
    val antenna: NfcAntennaData?,
)

object NfcReader {
    fun read(context: Context): NfcSnapshot {
        val adapter = guarded { NfcAdapter.getDefaultAdapter(context) }
        return NfcSnapshot(
            adapterPresent = adapter != null,
            enabled = adapter?.let { guarded { it.isEnabled } },
            secureNfc = if (adapter != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                guarded {
                    if (!adapter.isSecureNfcSupported) "Not supported"
                    else if (adapter.isSecureNfcEnabled) "Supported, on" else "Supported, off"
                }.orEmpty()
            } else {
                null
            },
            antenna = antennaData(context),
        )
    }

    /**
     * Antenna positions from the platform (API 34+, and only where the OEM filled them in).
     * Debuggable builds fall back to a labeled sample so the locator can be exercised on
     * emulators and devices that report nothing; release builds return null.
     */
    private fun antennaData(context: Context): NfcAntennaData? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val info = guarded { NfcAdapter.getDefaultAdapter(context)?.nfcAntennaInfo }
            val antennas = info?.availableNfcAntennas.orEmpty()
            if (info != null && antennas.isNotEmpty()) {
                return NfcAntennaData(
                    deviceWidthMm = info.deviceWidth,
                    deviceHeightMm = info.deviceHeight,
                    foldable = info.isDeviceFoldable,
                    antennas = antennas.map { it.locationX to it.locationY },
                )
            }
        }
        val debuggable = context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
        return if (debuggable) sampleAntennaData(context) else null
    }

    /** A plausible phone: antenna centred horizontally, a quarter of the way down the back. */
    private fun sampleAntennaData(context: Context): NfcAntennaData {
        val metrics = context.resources.displayMetrics
        val shortPx = minOf(metrics.widthPixels, metrics.heightPixels)
        val longPx = maxOf(metrics.widthPixels, metrics.heightPixels)
        val widthMm = (shortPx / metrics.xdpi * 25.4f).toInt() + 4
        val heightMm = (longPx / metrics.ydpi * 25.4f).toInt() + 8
        return NfcAntennaData(
            deviceWidthMm = widthMm,
            deviceHeightMm = heightMm,
            foldable = false,
            antennas = listOf(widthMm / 2 to heightMm / 4),
            sample = true,
        )
    }
}
