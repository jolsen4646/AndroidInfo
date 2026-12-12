package com.example.androidinfo.data.providers

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorManager
import android.net.wifi.ScanResult
import android.net.wifi.WifiManager
import android.os.Build
import com.example.androidinfo.data.InfoItem
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.group
import com.example.androidinfo.data.yesNo

object SensorInfoProvider {
    fun load(context: Context): InfoSection {
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensors = manager.getSensorList(Sensor.TYPE_ALL).sortedBy { it.name.lowercase() }
        return InfoSection(
            id = "sensors",
            title = "Sensors (${sensors.size})",
            groups = listOf(
                group {
                    if (sensors.isEmpty()) row("Sensors") { "None reported" }
                    for (sensor in sensors) {
                        item(
                            InfoItem(
                                sensor.name,
                                "${sensor.vendor}\n" +
                                    "${sensor.stringType.removePrefix("android.sensor.")} · " +
                                    "range ${sensor.maximumRange} · ${sensor.power} mA" +
                                    if (sensor.isWakeUpSensor) " · wake-up" else "",
                            ),
                        )
                    }
                },
            ),
        )
    }
}

/**
 * Radios and ports, from declared system features only: no location or phone permissions.
 * InlinedApi: the newer feature names and Wi-Fi standard IDs are plain constants, safe to pass
 * to older platforms, which simply answer "no".
 */
@SuppressLint("InlinedApi")
object ConnectivityInfoProvider {
    fun load(context: Context): InfoSection {
        val pm = context.packageManager
        fun has(feature: String) = yesNo(pm.hasSystemFeature(feature))
        val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager

        return InfoSection(
            id = "connectivity",
            title = "Connectivity",
            groups = listOf(
                group("Wi-Fi") {
                    row("Wi-Fi") { has(PackageManager.FEATURE_WIFI) }
                    if (wifi != null) {
                        row("5 GHz band") { yesNo(wifi.is5GHzBandSupported) }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            row("6 GHz band") { yesNo(wifi.is6GHzBandSupported) }
                            row("Standards") {
                                listOf(
                                    ScanResult.WIFI_STANDARD_11N to "Wi-Fi 4 (11n)",
                                    ScanResult.WIFI_STANDARD_11AC to "Wi-Fi 5 (11ac)",
                                    ScanResult.WIFI_STANDARD_11AX to "Wi-Fi 6 (11ax)",
                                    ScanResult.WIFI_STANDARD_11BE to "Wi-Fi 7 (11be)",
                                ).filter { wifi.isWifiStandardSupported(it.first) }.joinToString(", ") { it.second }
                            }
                        }
                    }
                    row("Wi-Fi Direct") { has(PackageManager.FEATURE_WIFI_DIRECT) }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        row("Wi-Fi Aware") { has(PackageManager.FEATURE_WIFI_AWARE) }
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        row("Wi-Fi RTT (ranging)") { has(PackageManager.FEATURE_WIFI_RTT) }
                    }
                },
                group("Other radios") {
                    row("Bluetooth") { has(PackageManager.FEATURE_BLUETOOTH) }
                    row("Bluetooth Low Energy") { has(PackageManager.FEATURE_BLUETOOTH_LE) }
                    row("Cellular") { has(PackageManager.FEATURE_TELEPHONY) }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        row("eSIM") { has(PackageManager.FEATURE_TELEPHONY_EUICC) }
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        row("Ultra-wideband") { has(PackageManager.FEATURE_UWB) }
                    }
                    row("GPS") { has(PackageManager.FEATURE_LOCATION_GPS) }
                    row("Infrared emitter") { has(PackageManager.FEATURE_CONSUMER_IR) }
                },
                group("Ports") {
                    row("USB host") { has(PackageManager.FEATURE_USB_HOST) }
                    row("USB accessory") { has(PackageManager.FEATURE_USB_ACCESSORY) }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                        row("Ethernet") { has(PackageManager.FEATURE_ETHERNET) }
                    }
                },
            ),
        )
    }
}

object FeaturesInfoProvider {
    fun load(context: Context): InfoSection {
        // The entry with a null name carries the OpenGL ES version, shown in the GPU section.
        val features = context.packageManager.systemAvailableFeatures
            .filter { it.name != null }.sortedBy { it.name }
        return InfoSection(
            id = "features",
            title = "System features (${features.size})",
            groups = listOf(
                group {
                    for (feature in features) {
                        val version = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && feature.version > 0) {
                            "v${feature.version}"
                        } else {
                            ""
                        }
                        item(InfoItem(feature.name, version))
                    }
                },
            ),
        )
    }
}
