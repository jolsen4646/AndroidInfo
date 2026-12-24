package com.example.androidinfo

import com.example.androidinfo.data.InfoGroup
import com.example.androidinfo.data.cards.UsbCard
import com.example.androidinfo.data.readers.FeaturesSnapshot
import com.example.androidinfo.data.readers.UsbConfigurationSnapshot
import com.example.androidinfo.data.readers.UsbDeviceSnapshot
import com.example.androidinfo.data.readers.UsbInterfaceSnapshot
import com.example.androidinfo.data.readers.UsbSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class UsbCardTest {
    private val host = FeaturesSnapshot(mapOf("android.hardware.usb.host" to 0))

    private fun configuration(vararg classes: Pair<Int, Int>, milliAmps: Int = 0, selfPowered: Boolean = false) =
        UsbConfigurationSnapshot(milliAmps, selfPowered, classes.map { UsbInterfaceSnapshot(it.first, it.second, 0) })

    private fun device(
        vararg configurations: UsbConfigurationSnapshot,
        usbClass: Int = 0,
        manufacturer: String? = "Maker",
        product: String? = "Thing",
        path: String = "/dev/bus/usb/001/005",
    ) = UsbDeviceSnapshot(path, 0x0b95, 0x1790, manufacturer, product, "2.10", usbClass, 0, 0, configurations.toList())

    private fun groups(vararg devices: UsbDeviceSnapshot, features: FeaturesSnapshot = host): List<InfoGroup> =
        UsbCard.section(UsbSnapshot(devices.toList()), features).groups

    private fun InfoGroup.values() = items.associate { it.label to it.value }

    @Test
    fun aDeviceIsDescribedByItsInterfaces() {
        // As a USB network adapter reports itself: the maker's own mode first, then the standard ones.
        val adapter = device(
            configuration(0xFF to 0xFF, selfPowered = true), configuration(2 to 13, 10 to 0), configuration(2 to 6, 10 to 0),
        )
        val [summary, group] = groups(adapter)
        assertEquals("1", summary.values()["Connected devices"])
        assertEquals("Thing", group.title)
        val rows = group.values()
        assertEquals("Network adapter", rows["Kind"])
        assertEquals("0b95:1790", rows["ID"])
        assertEquals("Self-powered", rows["Power"])
        assertEquals("Bus 1, device 5", rows["Address"])
        assertEquals("Configuration 1: Vendor-specific\nConfiguration 2: Network adapter, Data\nConfiguration 3: Network adapter, Data", rows["Interfaces"])
    }

    @Test
    fun hubsAreListedApartAndNotCounted() {
        val groups = groups(device(configuration(9 to 0), usbClass = 9, product = null, manufacturer = null))
        assertEquals("None connected", groups[0].values()["Connected devices"])
        assertEquals("Hubs and controllers (1)", groups[1].title)
        assertEquals("0b95:1790 · USB 2.10 · Bus 1, device 5", groups[1].values()["USB hub"])
    }

    @Test
    fun missingDetailsAreSaidOrLeftOut() {
        val group = groups(device(manufacturer = null, product = null, path = "odd")).last()
        assertEquals("USB device", group.title)
        assertEquals("Not reported", group.values()["Kind"])
        assertEquals("Not reported", group.values()["Product"])
        assertEquals("odd", group.values()["Address"])
        assertFalse("Power" in group.values())
        assertFalse("Interfaces" in group.values())
    }

    @Test
    fun powerAndTheDevicesOwnClass() {
        val rows = groups(device(configuration(0xFF to 0, milliAmps = 500), usbClass = 8)).last().values()
        assertEquals("Storage", rows["Kind"])
        assertEquals("Up to 500 mA from USB", rows["Power"])
        assertEquals("Vendor-specific", rows["Interfaces"])
    }

    @Test
    fun withoutUsbHostItSaysWhyThereAreNone() {
        val rows = groups(features = FeaturesSnapshot(emptyMap())).single().values()
        assertEquals("No", rows["USB host"])
        assertEquals("None: this device cannot act as a USB host", rows["Connected devices"])
    }
}
