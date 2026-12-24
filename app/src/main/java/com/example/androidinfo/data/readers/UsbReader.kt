package com.example.androidinfo.data.readers

import android.content.Context
import android.hardware.usb.UsbConfiguration
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import com.example.androidinfo.data.guarded

/** The standard USB class codes that say what an interface is for. */
data class UsbInterfaceSnapshot(val usbClass: Int, val subclass: Int, val protocol: Int)

/** One way the device can be set up. Android does not say which of several is in use. */
data class UsbConfigurationSnapshot(val maxPowerMa: Int, val selfPowered: Boolean, val interfaces: List<UsbInterfaceSnapshot>)

data class UsbDeviceSnapshot(
    /** The device node, e.g. "/dev/bus/usb/001/005": bus, then device number. */
    val path: String,
    val vendorId: Int,
    val productId: Int,
    val manufacturer: String?,
    val product: String?,
    /** The USB specification the device declares, e.g. "2.10". Not its speed. */
    val version: String?,
    val usbClass: Int,
    val subclass: Int,
    val protocol: Int,
    val configurations: List<UsbConfigurationSnapshot>,
) {
    /** Whether the device as a whole, or any part of it, is of [code]. */
    fun hasClass(code: Int): Boolean = usbClass == code || configurations.any { c -> c.interfaces.any { it.usbClass == code } }
}

data class UsbSnapshot(val devices: List<UsbDeviceSnapshot>)

/**
 * The USB devices attached to this one, as far as the system shows them to an ordinary app: some
 * makers hide certain devices, and nothing tells the app so. No permission is needed, except for serial numbers,
 * which would take a dialog per device and are deliberately not read.
 */
object UsbReader {
    fun read(context: Context): UsbSnapshot {
        val manager = context.getSystemService(Context.USB_SERVICE) as? UsbManager // Null without USB support.
        return UsbSnapshot(manager?.deviceList?.values.orEmpty().map(::device).sortedBy { it.path })
    }

    private fun device(device: UsbDevice) = UsbDeviceSnapshot(
        path = device.deviceName,
        vendorId = device.vendorId,
        productId = device.productId,
        manufacturer = text(guarded { device.manufacturerName }),
        product = text(guarded { device.productName }),
        version = text(guarded { device.version }),
        usbClass = device.deviceClass,
        subclass = device.deviceSubclass,
        protocol = device.deviceProtocol,
        configurations = guarded { (0 until device.configurationCount).map { configuration(device.getConfiguration(it)) } }.orEmpty(),
    )

    private fun configuration(configuration: UsbConfiguration) = UsbConfigurationSnapshot(
        maxPowerMa = configuration.maxPower,
        selfPowered = configuration.isSelfPowered,
        interfaces = (0 until configuration.interfaceCount).map {
            val part = configuration.getInterface(it)
            UsbInterfaceSnapshot(part.interfaceClass, part.interfaceSubclass, part.interfaceProtocol)
        },
    )

    private fun text(value: String?): String? = value?.trim()?.ifEmpty { null }
}
