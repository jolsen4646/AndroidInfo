package com.example.androidinfo.data.readers

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.example.androidinfo.data.PermissionState

/**
 * Which runtime permissions the user has granted. The app never asks unprompted: a row that
 * needs one says so, and tapping it asks.
 */
data class PermissionsSnapshot(
    /** Approximate or precise location. */
    val location: PermissionState,
    /** Precise location, which satellites and the Wi-Fi network name need. */
    val preciseLocation: PermissionState,
    val phone: PermissionState,
    /** Always granted before Android 12, where Bluetooth needs no prompt. */
    val bluetooth: PermissionState,
)

object PermissionReader {
    const val LOCATION = "location"
    const val PHONE = "phone"
    const val BLUETOOTH = "bluetooth"

    private const val PREFERENCES = "permissions"

    /** The permissions to ask Android for, per group, on this Android version. */
    fun permissionsFor(group: String): Array<String> = when (group) {
        LOCATION -> arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        PHONE -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            arrayOf(Manifest.permission.READ_PHONE_STATE, Manifest.permission.READ_PHONE_NUMBERS)
        } else {
            arrayOf(Manifest.permission.READ_PHONE_STATE)
        }
        BLUETOOTH -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            emptyArray()
        }
        else -> emptyArray()
    }

    fun read(context: Context): PermissionsSnapshot {
        val fine = granted(context, Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = granted(context, Manifest.permission.ACCESS_COARSE_LOCATION)
        return PermissionsSnapshot(
            location = state(context, LOCATION, fine || coarse),
            // Once approximate is granted Android will still offer the upgrade, so it is never "blocked".
            preciseLocation = if (coarse && !fine) PermissionState.NOT_GRANTED else state(context, LOCATION, fine),
            phone = state(context, PHONE, permissionsFor(PHONE).all { granted(context, it) }),
            bluetooth = state(context, BLUETOOTH, permissionsFor(BLUETOOTH).all { granted(context, it) }),
        )
    }

    fun granted(context: Context, permission: String): Boolean =
        context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

    /**
     * Android does not say whether it will still show a permission dialog, so the screen
     * records it here when a request comes back refused without one having appeared.
     */
    @SuppressLint("UseKtx") // One call; not worth a dependency on core-ktx.
    fun setBlocked(context: Context, group: String, blocked: Boolean) {
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).edit().putBoolean(group, blocked).apply()
    }

    private fun state(context: Context, group: String, granted: Boolean): PermissionState = when {
        granted -> PermissionState.GRANTED
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).getBoolean(group, false) -> PermissionState.BLOCKED
        else -> PermissionState.NOT_GRANTED
    }
}
