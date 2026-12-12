package com.example.androidinfo.data

import com.example.androidinfo.data.readers.PermissionsSnapshot

/**
 * The gate for each permission group, built once from the one permission reading, so every
 * card words its prompts the same way, and they all open together. A missing reading counts
 * as not granted.
 */
class Gates(private val permissions: PermissionsSnapshot?) {
    fun of(group: PermissionGroup) = Gate(permissions?.state(group), InfoAction.RequestPermission(group), group.access)

    val location = of(PermissionGroup.LOCATION)
    val phone = of(PermissionGroup.PHONE)
    val bluetooth = of(PermissionGroup.BLUETOOTH)

    /** Satellites and the Wi-Fi name need precise location; approximate is not enough. */
    val preciseLocation =
        Gate(permissions?.preciseLocation, InfoAction.RequestPermission(PermissionGroup.LOCATION), "precise location")
}
