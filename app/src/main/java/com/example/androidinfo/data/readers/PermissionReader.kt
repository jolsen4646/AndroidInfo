package com.example.androidinfo.data.readers

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.example.androidinfo.data.PermissionGroup
import com.example.androidinfo.data.PermissionState

/**
 * Which runtime permissions the user has granted, per group in AppPermissions.kt. The app
 * never asks unprompted: a row that needs one says so, and tapping it asks.
 */
data class PermissionsSnapshot(
    val states: Map<PermissionGroup, PermissionState>,
    /** Precise location, which satellites and the Wi-Fi network name need. */
    val preciseLocation: PermissionState,
) {
    /** A group Android needs no dialog for on this version (Bluetooth before 12) reads as granted. */
    fun state(group: PermissionGroup): PermissionState = states[group] ?: PermissionState.NOT_GRANTED
}

object PermissionReader {
    private const val PREFERENCES = "permissions"

    /** The permissions to ask Android for, for [group], on this Android version. */
    fun permissionsFor(group: PermissionGroup): List<String> = group.toRequest(Build.VERSION.SDK_INT)

    fun read(context: Context): PermissionsSnapshot {
        val fine = granted(context, Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = granted(context, Manifest.permission.ACCESS_COARSE_LOCATION)
        return PermissionsSnapshot(
            states = PermissionGroup.entries.associateWith { group ->
                // Approximate location alone already opens the Position row.
                state(context, group, if (group == PermissionGroup.LOCATION) fine || coarse else granted(context, group))
            },
            // Once approximate is granted Android will still offer the upgrade, so it is never "blocked".
            preciseLocation = if (coarse && !fine) {
                PermissionState.NOT_GRANTED
            } else {
                state(context, PermissionGroup.LOCATION, fine)
            },
        )
    }

    fun granted(context: Context, permission: String): Boolean =
        context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

    /** True when everything [group] asks for on this Android version is granted. */
    fun granted(context: Context, group: PermissionGroup): Boolean = permissionsFor(group).all { granted(context, it) }

    /**
     * Android does not say whether it will still show a permission dialog, so the screen
     * records it here when a request comes back refused without one having appeared.
     */
    @SuppressLint("UseKtx") // One call; not worth a dependency on core-ktx.
    fun setBlocked(context: Context, group: PermissionGroup, blocked: Boolean) {
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).edit().putBoolean(group.key, blocked).apply()
    }

    private fun state(context: Context, group: PermissionGroup, granted: Boolean): PermissionState = when {
        granted -> PermissionState.GRANTED
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).getBoolean(group.key, false) -> PermissionState.BLOCKED
        else -> PermissionState.NOT_GRANTED
    }
}
