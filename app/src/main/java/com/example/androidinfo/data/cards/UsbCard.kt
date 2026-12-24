package com.example.androidinfo.data.cards

import android.content.pm.PackageManager
import com.example.androidinfo.data.Formatters
import com.example.androidinfo.data.InfoGroup
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.Names
import com.example.androidinfo.data.group
import com.example.androidinfo.data.readers.FeaturesSnapshot
import com.example.androidinfo.data.readers.UsbDeviceSnapshot
import com.example.androidinfo.data.readers.UsbSnapshot
import com.example.androidinfo.data.yesNo

/** USB devices attached to this one. Hubs and host controllers come last, a line each. */
object UsbCard {
    const val ID = "usb"
    const val TITLE = "USB"

    private const val CLASS_PER_INTERFACE = 0x00
    private const val CLASS_HUB = 0x09
    private const val CLASS_DATA = 0x0A
    private const val CLASS_MISCELLANEOUS = 0xEF
    private const val CLASS_VENDOR = 0xFF

    fun section(usb: UsbSnapshot, features: FeaturesSnapshot?): InfoSection {
        val [hubs, devices] = usb.devices.partition { it.usbClass == CLASS_HUB }
        val host = features?.has(PackageManager.FEATURE_USB_HOST)
        return InfoSection(
            id = ID,
            title = TITLE,
            groups = listOfNotNull(
                group {
                    row("USB host") { host?.let(::yesNo) }
                    row("Connected devices") {
                        when {
                            devices.isNotEmpty() -> devices.size
                            host == false -> "None: this device cannot act as a USB host"
                            else -> "None connected"
                        }
                    }
                },
            ) + devices.map(::deviceGroup) + listOfNotNull(
                if (hubs.isEmpty()) {
                    null
                } else {
                    group("Hubs and controllers (${hubs.size})") {
                        for (hub in hubs) {
                            row(hub.product ?: hub.manufacturer ?: "USB hub") {
                                listOfNotNull(id(hub), hub.version?.let { "USB $it" }, address(hub)).joinToString(" · ")
                            }
                        }
                    }
                },
            ),
        )
    }

    private fun deviceGroup(device: UsbDeviceSnapshot): InfoGroup = group(device.product ?: device.manufacturer ?: "USB device") {
        row("Kind") { kind(device) }
        row("Manufacturer") { device.manufacturer ?: "Not reported" }
        row("Product") { device.product ?: "Not reported" }
        row("ID") { id(device) }
        rowIfPresent("USB version") { device.version }
        rowIfPresent("Power") { power(device) }
        rowIfPresent("Interfaces") { interfaces(device) }
        row("Address") { address(device) }
    }

    private fun id(device: UsbDeviceSnapshot) = Formatters.usbId(device.vendorId, device.productId)

    /** The device's own class, or, where it leaves that to its interfaces, what those are for. */
    fun kind(device: UsbDeviceSnapshot): String {
        if (device.usbClass != CLASS_PER_INTERFACE && device.usbClass != CLASS_MISCELLANEOUS) {
            return Names.usbClass(device.usbClass, device.subclass, device.protocol)
        }
        val parts = device.configurations.flatMap { it.interfaces }.filter { it.usbClass != CLASS_DATA }
        // A maker's own interface says nothing about the kind, so it counts only when there is no other.
        return parts.filter { it.usbClass != CLASS_VENDOR }.ifEmpty { parts }
            .map { Names.usbClass(it.usbClass, it.subclass, it.protocol) }.distinct().joinToString(", ").ifEmpty { "Not reported" }
    }

    private fun power(device: UsbDeviceSnapshot): String = listOfNotNull(
        if (device.configurations.any { it.selfPowered }) "Self-powered" else null,
        device.configurations.maxOfOrNull { it.maxPowerMa }?.takeIf { it > 0 }?.let { "Up to $it mA from USB" },
    ).joinToString(" · ")

    /** One line per configuration, numbered only when the device has several. */
    private fun interfaces(device: UsbDeviceSnapshot): String {
        val lines = device.configurations.map { c -> c.interfaces.map { Names.usbClass(it.usbClass, it.subclass, it.protocol) }.distinct().joinToString(", ") }
        return if (lines.size > 1) {
            lines.withIndex().joinToString("\n") { "Configuration ${it.index + 1}: ${it.value.ifEmpty { "none" }}" }
        } else {
            lines.joinToString()
        }
    }

    /** "/dev/bus/usb/001/005" -> "Bus 1, device 5". */
    private fun address(device: UsbDeviceSnapshot): String {
        val numbers = device.path.split('/').takeLast(2).map { it.toIntOrNull() }
        return if (numbers.size == 2 && null !in numbers) "Bus ${numbers[0]}, device ${numbers[1]}" else device.path
    }
}
