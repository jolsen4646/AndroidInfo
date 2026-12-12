package com.example.androidinfo.data.providers

import android.app.KeyguardManager
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Resources
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.NOT_EXPOSED
import com.example.androidinfo.data.group
import com.example.androidinfo.data.yesNo

object BiometricInfoProvider {
    fun load(context: Context): InfoSection {
        val pm = context.packageManager
        val biometrics = BiometricManager.from(context)
        val hasFingerprint = pm.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT)

        return InfoSection(
            id = "biometrics",
            title = "Biometrics",
            groups = listOf(
                group("Fingerprint scanner") {
                    row("Present") { yesNo(hasFingerprint) }
                    if (hasFingerprint) {
                        row("Sensor type") {
                            if (underDisplaySensor() != null) "Under-display" else NOT_EXPOSED
                        }
                        rowIfPresent("Sensor position") {
                            underDisplaySensor()?.let { (x, y, radius) ->
                                "centre ($x, $y) px, radius $radius px"
                            }
                        }
                    }
                },
                group("Other biometrics") {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        row("Face unlock hardware") { yesNo(pm.hasSystemFeature(PackageManager.FEATURE_FACE)) }
                        row("Iris scanner") { yesNo(pm.hasSystemFeature(PackageManager.FEATURE_IRIS)) }
                    } else {
                        row("Face / iris hardware") { "Reported from Android 10 only" }
                    }
                },
                group("Status") {
                    row("Strong biometric (Class 3)") { status(biometrics.canAuthenticate(Authenticators.BIOMETRIC_STRONG)) }
                    row("Weak biometric (Class 2)") { status(biometrics.canAuthenticate(Authenticators.BIOMETRIC_WEAK)) }
                    row("Screen lock set") {
                        yesNo((context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager).isDeviceSecure)
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        row("StrongBox keystore") { yesNo(pm.hasSystemFeature(PackageManager.FEATURE_STRONGBOX_KEYSTORE)) }
                    }
                },
            ),
        )
    }

    private fun status(code: Int): String = when (code) {
        BiometricManager.BIOMETRIC_SUCCESS -> "Available and enrolled"
        BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> "Hardware present, nothing enrolled"
        BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> "No hardware"
        BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> "Hardware currently unavailable"
        BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED -> "Security update required"
        BiometricManager.BIOMETRIC_ERROR_UNSUPPORTED -> "Not supported on this Android version"
        else -> "Unknown"
    }

    /**
     * Under-display fingerprint sensor as (x, y, radius) in natural-orientation pixels.
     *
     * There is no public API for this. Many OEMs declare it in the framework resource
     * `config_udfps_sensor_props`, which is readable by name; null when absent or empty.
     */
    @SuppressLint("DiscouragedApi") // A framework resource can only be looked up by name.
    private fun underDisplaySensor(): Triple<Int, Int, Int>? = try {
        val system = Resources.getSystem()
        val id = system.getIdentifier("config_udfps_sensor_props", "array", "android")
        val props = if (id != 0) system.getIntArray(id) else IntArray(0)
        if (props.size >= 3 && props[2] > 0) Triple(props[0], props[1], props[2]) else null
    } catch (_: Throwable) {
        null
    }
}
