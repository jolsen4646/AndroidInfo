package com.example.androidinfo.data.readers

import android.content.Context
import android.os.SystemClock
import com.example.androidinfo.data.AppLog
import com.example.androidinfo.data.LiveReadings
import com.example.androidinfo.data.StaticReadings

/**
 * The one place every reader is called from. Nothing outside `data/readers` touches the
 * system to obtain a value for display.
 */
object Readers {
    fun live(context: Context, build: BuildInfo): LiveReadings {
        val log = ErrorLog()
        return LiveReadings(
            uptimeMs = log.read("uptime") { SystemClock.elapsedRealtime() },
            wallClockMs = log.read("clock") { System.currentTimeMillis() },
            cpu = log.read("cpu") { CpuReader.read(build) },
            memory = log.read("memory") { MemoryReader.read(context) },
            storage = log.read("storage") { StorageReader.read(context) },
            battery = log.read("battery") { BatteryReader.read(context) },
            power = log.read("power") { PowerReader.read(context) },
            sky = log.read("sky") { SatelliteSkyReader.read() },
            errors = log.errors,
        )
    }

    fun static(context: Context): StaticReadings {
        val log = ErrorLog()
        return StaticReadings(
            system = log.read("system") { SystemReader.read(context) },
            features = log.read("features") { FeatureReader.read(context) },
            displays = log.read("displays") { DisplayReader.read(context) },
            cameras = log.read("cameras") { CameraReader.read(context) },
            biometrics = log.read("biometrics") { BiometricReader.read(context) },
            security = log.read("security") { SecurityReader.read(context) },
            nfc = log.read("nfc") { NfcReader.read(context) },
            gpu = log.read("gpu") { GpuReader.read(context) },
            sensors = log.read("sensors") { SensorReader.read(context) },
            wifi = log.read("wifi") { WifiReader.read(context) },
            location = log.read("location") { LocationReader.read(context) },
            audio = log.read("audio") { AudioReader.read(context) },
            codecs = log.read("codecs") { CodecReader.read() },
            printers = log.read("printers") { PrinterReader.read(context) },
            usb = log.read("usb") { UsbReader.read(context) },
            input = log.read("input") { InputReader.read(context) },
            network = log.read("network") { NetworkReader.read(context) },
            cellular = log.read("cellular") { CellularReader.read(context) },
            platform = log.read("platform") { PlatformReader.read(context) },
            satellite = log.read("satellite") { SatelliteReader.read(context) },
            bluetooth = log.read("bluetooth") { BluetoothReader.read(context) },
            // IDENTIFIERS-CARD: identifiers = log.read("identifiers") { IdentifierReader.read(context) },
            permissions = log.read("permissions") { PermissionReader.read(context) },
            errors = log.errors,
        )
    }

    /** A reader that fails outright yields null, and its reason is kept for the card to show. */
    private class ErrorLog {
        val errors = mutableMapOf<String, String>()

        inline fun <T> read(name: String, block: () -> T): T? = try {
            block()
        } catch (t: Throwable) {
            errors[name] = "${t.javaClass.simpleName}: ${t.message}"
            AppLog.once("reader|$name|${t.javaClass.name}", AppLog.Level.WARN, "Reader '$name' failed; its card shows an error", t)
            null
        }
    }
}
