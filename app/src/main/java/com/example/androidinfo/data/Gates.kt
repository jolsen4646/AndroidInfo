package com.example.androidinfo.data

import com.example.androidinfo.data.readers.PermissionsSnapshot

/**
 * The gates for each permission, built once from the one permission reading, so every card
 * words its prompts the same way and they all open together. A missing reading counts as
 * not granted.
 */
class Gates(permissions: PermissionsSnapshot?) {
    val location = Gate(permissions?.location, InfoAction.REQUEST_LOCATION, "location")
    val preciseLocation = Gate(permissions?.preciseLocation, InfoAction.REQUEST_LOCATION, "precise location")
    val phone = Gate(permissions?.phone, InfoAction.REQUEST_PHONE, "phone")
    val bluetooth = Gate(permissions?.bluetooth, InfoAction.REQUEST_BLUETOOTH, "Bluetooth")
}
