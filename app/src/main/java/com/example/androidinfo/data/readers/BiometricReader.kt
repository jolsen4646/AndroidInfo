package com.example.androidinfo.data.readers

import android.annotation.SuppressLint
import android.app.KeyguardManager
import android.content.Context
import android.content.res.Resources
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators
import com.example.androidinfo.data.guarded

data class UnderDisplaySensor(val x: Int, val y: Int, val radius: Int)

data class BiometricSnapshot(
    /** Under-display fingerprint sensor in natural-orientation pixels, where the OEM reveals it. */
    val underDisplaySensor: UnderDisplaySensor?,
    /** `BiometricManager.canAuthenticate` result codes; null when the call failed. */
    val strongStatus: Int?,
    val weakStatus: Int?,
    val deviceSecure: Boolean?,
)

object BiometricReader {
    fun read(context: Context): BiometricSnapshot {
        val biometrics = BiometricManager.from(context)
        return BiometricSnapshot(
            underDisplaySensor = underDisplaySensor(),
            strongStatus = guarded { biometrics.canAuthenticate(Authenticators.BIOMETRIC_STRONG) },
            weakStatus = guarded { biometrics.canAuthenticate(Authenticators.BIOMETRIC_WEAK) },
            deviceSecure = guarded {
                (context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager).isDeviceSecure
            },
        )
    }

    /**
     * There is no public API for this. Many OEMs declare it in the framework resource
     * `config_udfps_sensor_props`, which is readable by name; null when absent or empty.
     */
    @SuppressLint("DiscouragedApi") // A framework resource can only be looked up by name.
    private fun underDisplaySensor(): UnderDisplaySensor? = try {
        val system = Resources.getSystem()
        val id = system.getIdentifier("config_udfps_sensor_props", "array", "android")
        val props = if (id != 0) system.getIntArray(id) else IntArray(0)
        if (props.size >= 3 && props[2] > 0) UnderDisplaySensor(props[0], props[1], props[2]) else null
    } catch (_: Throwable) {
        null
    }
}
