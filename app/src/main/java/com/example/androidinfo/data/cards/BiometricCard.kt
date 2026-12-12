package com.example.androidinfo.data.cards

import android.annotation.SuppressLint
import android.content.pm.PackageManager
import androidx.biometric.BiometricManager
import com.example.androidinfo.data.Api
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.NOT_EXPOSED
import com.example.androidinfo.data.group
import com.example.androidinfo.data.readers.BiometricSnapshot
import com.example.androidinfo.data.readers.BuildInfo
import com.example.androidinfo.data.readers.FeaturesSnapshot
import com.example.androidinfo.data.readers.SecuritySnapshot
import com.example.androidinfo.data.yesNo

/** InlinedApi: newer feature names are plain strings, safe to look up on platforms that do not declare them. */
@SuppressLint("InlinedApi")
object BiometricCard {
    fun section(
        biometrics: BiometricSnapshot,
        security: SecuritySnapshot?,
        features: FeaturesSnapshot?,
        build: BuildInfo,
    ): InfoSection {
        val hasFingerprint = features?.has(PackageManager.FEATURE_FINGERPRINT)
        val sensor = biometrics.underDisplaySensor
        return InfoSection(
            id = "biometrics",
            title = "Biometrics",
            groups = listOf(
                group("Fingerprint scanner") {
                    row("Present") { hasFingerprint?.let(::yesNo) }
                    if (hasFingerprint == true) {
                        row("Sensor type") { if (sensor != null) "Under-display" else NOT_EXPOSED }
                        rowIfPresent("Sensor position") {
                            sensor?.let { "centre (${it.x}, ${it.y}) px, radius ${it.radius} px" }
                        }
                    }
                },
                group("Other biometrics") {
                    if (build.apiLevel >= Api.Q) {
                        row("Face unlock hardware") { features?.has(PackageManager.FEATURE_FACE)?.let(::yesNo) }
                        row("Iris scanner") { features?.has(PackageManager.FEATURE_IRIS)?.let(::yesNo) }
                    } else {
                        row("Face / iris hardware") { "Reported from Android 10 only" }
                    }
                },
                group("Status") {
                    row("Strong biometric (Class 3)") { biometrics.strongStatus?.let(::status) }
                    row("Weak biometric (Class 2)") { biometrics.weakStatus?.let(::status) }
                    row("Screen lock set") { security?.deviceSecure?.let(::yesNo) }
                    if (build.apiLevel >= Api.P) {
                        row("StrongBox keystore") {
                            features?.has(PackageManager.FEATURE_STRONGBOX_KEYSTORE)?.let(::yesNo)
                        }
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
}
