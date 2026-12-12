package com.example.androidinfo.data.readers

import android.annotation.SuppressLint
import android.content.Context
import android.net.wifi.ScanResult
import android.net.wifi.WifiManager
import android.os.Build
import com.example.androidinfo.data.guarded

/** What the Wi-Fi hardware supports. Null fields could not be read or need a newer Android. */
data class WifiSnapshot(
    val band5Ghz: Boolean?,
    /** Null before API 30. */
    val band6Ghz: Boolean?,
    /** Supported Wi-Fi generations as display names; null before API 30. */
    val standards: List<String>?,
)

@SuppressLint("InlinedApi") // The standard IDs are plain constants, safe on older platforms.
object WifiReader {
    /** Null when the device has no Wi-Fi service at all. */
    fun read(context: Context): WifiSnapshot? {
        val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return null
        val atLeastR = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
        return WifiSnapshot(
            band5Ghz = guarded { wifi.is5GHzBandSupported },
            band6Ghz = if (atLeastR) guarded { wifi.is6GHzBandSupported } else null,
            standards = if (atLeastR) {
                guarded {
                    listOf(
                        ScanResult.WIFI_STANDARD_11N to "Wi-Fi 4 (11n)",
                        ScanResult.WIFI_STANDARD_11AC to "Wi-Fi 5 (11ac)",
                        ScanResult.WIFI_STANDARD_11AX to "Wi-Fi 6 (11ax)",
                        ScanResult.WIFI_STANDARD_11BE to "Wi-Fi 7 (11be)",
                    ).filter { wifi.isWifiStandardSupported(it.first) }.map { it.second }
                }
            } else {
                null
            },
        )
    }
}
