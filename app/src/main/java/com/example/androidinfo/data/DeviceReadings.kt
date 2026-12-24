package com.example.androidinfo.data

import com.example.androidinfo.data.readers.AudioSnapshot
import com.example.androidinfo.data.readers.BatterySnapshot
import com.example.androidinfo.data.readers.BluetoothSnapshot
import com.example.androidinfo.data.readers.BiometricSnapshot
import com.example.androidinfo.data.readers.BuildInfo
import com.example.androidinfo.data.readers.CameraSnapshot
import com.example.androidinfo.data.readers.CellularSnapshot
import com.example.androidinfo.data.readers.CodecSnapshot
import com.example.androidinfo.data.readers.CpuSnapshot
import com.example.androidinfo.data.readers.DisplaySnapshot
import com.example.androidinfo.data.readers.FeaturesSnapshot
import com.example.androidinfo.data.readers.GpuSnapshot
import com.example.androidinfo.data.readers.InputSnapshot
import com.example.androidinfo.data.readers.LocationSnapshot
import com.example.androidinfo.data.readers.MemorySnapshot
import com.example.androidinfo.data.readers.NetworkSnapshot
import com.example.androidinfo.data.readers.NfcSnapshot
// IDENTIFIERS-CARD: import com.example.androidinfo.data.readers.IdentifiersSnapshot
import com.example.androidinfo.data.readers.PermissionsSnapshot
import com.example.androidinfo.data.readers.PlatformSnapshot
import com.example.androidinfo.data.readers.PowerSnapshot
import com.example.androidinfo.data.readers.PrinterSnapshot
import com.example.androidinfo.data.readers.SatelliteSnapshot
import com.example.androidinfo.data.readers.SecuritySnapshot
import com.example.androidinfo.data.readers.SensorSnapshot
import com.example.androidinfo.data.readers.SkySnapshot
import com.example.androidinfo.data.readers.StorageSnapshot
import com.example.androidinfo.data.readers.SystemSnapshot
import com.example.androidinfo.data.readers.UsbSnapshot
import com.example.androidinfo.data.readers.WifiSnapshot

/**
 * Everything read from the device, in one place. Each value is read once, by a reader, and
 * then shown by as many cards as need it. A null snapshot means that reader failed; the
 * reason is in `errors` under the reading's name.
 */
data class DeviceReadings(val build: BuildInfo, val live: LiveReadings, val static: StaticReadings) {
    fun error(reading: String): String? = live.errors[reading] ?: static.errors[reading]
}

/** Readings whose values move; taken every few seconds while the app is visible. */
data class LiveReadings(
    val uptimeMs: Long?,
    /** Wall-clock time of this reading, for ages such as the security patch's. */
    val wallClockMs: Long?,
    val cpu: CpuSnapshot?,
    val memory: MemorySnapshot?,
    val storage: StorageSnapshot?,
    val battery: BatterySnapshot?,
    val power: PowerSnapshot?,
    /** Satellites and live position; filled only while the Location card is open. */
    val sky: SkySnapshot?,
    val errors: Map<String, String>,
)

/** Readings that change only on hardware or settings events; taken on resume and on those events. */
data class StaticReadings(
    val system: SystemSnapshot?,
    val features: FeaturesSnapshot?,
    val displays: List<DisplaySnapshot>?,
    val cameras: List<CameraSnapshot>?,
    val biometrics: BiometricSnapshot?,
    val security: SecuritySnapshot?,
    val nfc: NfcSnapshot?,
    val gpu: GpuSnapshot?,
    val sensors: List<SensorSnapshot>?,
    /** Null also when the device has no Wi-Fi service; see `errors` to tell the two apart. */
    val wifi: WifiSnapshot?,
    val location: LocationSnapshot?,
    val audio: AudioSnapshot?,
    val codecs: List<CodecSnapshot>?,
    val printers: PrinterSnapshot?,
    val usb: UsbSnapshot?,
    val input: InputSnapshot?,
    val network: NetworkSnapshot?,
    /** Null also when the device has no telephony service; see `errors` to tell the two apart. */
    val cellular: CellularSnapshot?,
    val platform: PlatformSnapshot?,
    val satellite: SatelliteSnapshot?,
    val bluetooth: BluetoothSnapshot?,
    // IDENTIFIERS-CARD: val identifiers: IdentifiersSnapshot?,
    val permissions: PermissionsSnapshot?,
    val errors: Map<String, String>,
)
