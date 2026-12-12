package com.example.androidinfo.data.cards

import android.annotation.SuppressLint
import android.content.pm.PackageManager
import com.example.androidinfo.data.Api
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.NOT_EXPOSED
import com.example.androidinfo.data.group
import com.example.androidinfo.data.readers.BuildInfo
import com.example.androidinfo.data.readers.FeaturesSnapshot
import com.example.androidinfo.data.readers.NetworkSnapshot
import com.example.androidinfo.data.readers.SatelliteSnapshot
import com.example.androidinfo.data.readers.WifiSnapshot
import com.example.androidinfo.data.yesNo

/**
 * Radios and ports the device declares. InlinedApi: the newer feature names are plain string
 * constants, safe to look up on older platforms, which simply do not declare them.
 */
@SuppressLint("InlinedApi")
object ConnectivityCard {
    /** NetworkCapabilities.TRANSPORT_SATELLITE. */
    private const val SATELLITE_TRANSPORT = 10

    fun section(
        features: FeaturesSnapshot,
        wifi: WifiSnapshot?,
        satellite: SatelliteSnapshot?,
        network: NetworkSnapshot?,
        build: BuildInfo,
    ): InfoSection {
        fun has(feature: String) = yesNo(features.has(feature))
        return InfoSection(
            id = "connectivity",
            title = "Connectivity",
            groups = listOf(
                group("Wi-Fi") {
                    row("Wi-Fi") { has(PackageManager.FEATURE_WIFI) }
                    if (wifi != null) {
                        row("5 GHz band") { wifi.band5Ghz?.let(::yesNo) }
                        if (build.apiLevel >= Api.R) {
                            row("6 GHz band") { wifi.band6Ghz?.let(::yesNo) }
                            row("Standards") { wifi.standards?.joinToString(", ") }
                        }
                    }
                    row("Wi-Fi Direct") { has(PackageManager.FEATURE_WIFI_DIRECT) }
                    if (build.apiLevel >= Api.O) row("Wi-Fi Aware") { has(PackageManager.FEATURE_WIFI_AWARE) }
                    if (build.apiLevel >= Api.P) row("Wi-Fi RTT (ranging)") { has(PackageManager.FEATURE_WIFI_RTT) }
                },
                group("Other radios") {
                    row("Bluetooth") { has(PackageManager.FEATURE_BLUETOOTH) }
                    row("Bluetooth Low Energy") { has(PackageManager.FEATURE_BLUETOOTH_LE) }
                    row("Cellular") { has(PackageManager.FEATURE_TELEPHONY) }
                    if (build.apiLevel >= Api.P) row("eSIM") { has(PackageManager.FEATURE_TELEPHONY_EUICC) }
                    if (build.apiLevel >= Api.S) row("Ultra-wideband") { has(PackageManager.FEATURE_UWB) }
                    row("GPS") { has(PackageManager.FEATURE_LOCATION_GPS) }
                    row("Infrared emitter") { has(PackageManager.FEATURE_CONSUMER_IR) }
                },
                // Android has no public "supports satellite SOS" call; these are the signs an app can see.
                group("Satellite") {
                    row("Satellite SOS support") { NOT_EXPOSED }
                    row("Satellite feature declared") {
                        features.sortedNames.filter { "satellite" in it.lowercase() }.joinToString("\n").ifEmpty { "No" }
                    }
                    row("Pixel Satellite app") {
                        satellite?.let { if (it.pixelSatelliteAppInstalled) "Installed" else "Not installed" }
                    }
                    row("Connected by satellite now") {
                        network?.let { yesNo(SATELLITE_TRANSPORT in it.active?.transports.orEmpty()) }
                    }
                },
                group("Ports") {
                    row("USB host") { has(PackageManager.FEATURE_USB_HOST) }
                    row("USB accessory") { has(PackageManager.FEATURE_USB_ACCESSORY) }
                    if (build.apiLevel >= Api.N) row("Ethernet") { has(PackageManager.FEATURE_ETHERNET) }
                },
            ),
        )
    }
}
