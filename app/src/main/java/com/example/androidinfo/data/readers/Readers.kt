package com.example.androidinfo.data.readers

import android.content.Context
import android.os.SystemClock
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
            cpu = log.read("cpu") { CpuReader.read(build) },
            memory = log.read("memory") { MemoryReader.read(context) },
            storage = log.read("storage") { StorageReader.read(context) },
            battery = log.read("battery") { BatteryReader.read(context) },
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
            nfc = log.read("nfc") { NfcReader.read(context) },
            gpu = log.read("gpu") { GpuReader.read(context) },
            sensors = log.read("sensors") { SensorReader.read(context) },
            wifi = log.read("wifi") { WifiReader.read(context) },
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
            null
        }
    }
}
