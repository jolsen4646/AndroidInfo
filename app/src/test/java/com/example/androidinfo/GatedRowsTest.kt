package com.example.androidinfo

import com.example.androidinfo.data.DeviceReadings
import com.example.androidinfo.data.Gate
import com.example.androidinfo.data.InfoAction
import com.example.androidinfo.data.InfoItem
import com.example.androidinfo.data.LiveReadings
import com.example.androidinfo.data.PermissionGroup.BLUETOOTH
import com.example.androidinfo.data.PermissionGroup.LOCATION
import com.example.androidinfo.data.PermissionGroup.PHONE
import com.example.androidinfo.data.PermissionState
import com.example.androidinfo.data.PermissionState.BLOCKED
import com.example.androidinfo.data.PermissionState.GRANTED
import com.example.androidinfo.data.PermissionState.NOT_GRANTED
import com.example.androidinfo.data.StaticReadings
import com.example.androidinfo.data.cards.BluetoothCard
import com.example.androidinfo.data.cards.Cards
import com.example.androidinfo.data.cards.PrinterCard
import com.example.androidinfo.data.group
import com.example.androidinfo.data.readers.BluetoothSnapshot
import com.example.androidinfo.data.readers.BuildInfo
import com.example.androidinfo.data.readers.CellularSnapshot
import com.example.androidinfo.data.readers.FeaturesSnapshot
import com.example.androidinfo.data.readers.GnssSatelliteSnapshot
import com.example.androidinfo.data.readers.IdentifiersSnapshot
import com.example.androidinfo.data.readers.LocationSnapshot
import com.example.androidinfo.data.readers.NetworkLinkSnapshot
import com.example.androidinfo.data.readers.NetworkSnapshot
import com.example.androidinfo.data.readers.PairedDeviceSnapshot
import com.example.androidinfo.data.readers.PermissionsSnapshot
import com.example.androidinfo.data.readers.PositionSnapshot
import com.example.androidinfo.data.readers.PrinterSnapshot
import com.example.androidinfo.data.readers.SkySnapshot
import com.example.androidinfo.data.readers.SubscriptionSnapshot
import com.example.androidinfo.data.readers.WifiLinkSnapshot
import com.example.androidinfo.data.readers.UsbConfigurationSnapshot
import com.example.androidinfo.data.readers.UsbDeviceSnapshot
import com.example.androidinfo.data.readers.UsbInterfaceSnapshot
import com.example.androidinfo.data.readers.UsbSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The permission rule: a row that needs a permission shows a prompt in place of its value,
 * and once the permission is granted every such row, in every card, shows real data.
 */
private val REQUEST_LOCATION = InfoAction.RequestPermission(LOCATION)
private val REQUEST_PHONE = InfoAction.RequestPermission(PHONE)
private val REQUEST_BLUETOOTH = InfoAction.RequestPermission(BLUETOOTH)

class GatedRowsTest {
    private fun build(apiLevel: Int = 37) = BuildInfo(
        manufacturer = "Google", brand = "google", model = "Pixel 10", device = "frankel", product = "frankel",
        board = "frankel", hardware = "frankel", socManufacturer = "Google", socModel = "Tensor G5", sku = null,
        supportedAbis = listOf("arm64-v8a"), supports64Bit = true, androidVersion = "17", displayVersion = "17",
        apiLevel = apiLevel, codename = "REL", securityPatch = "2026-12-05", mediaPerformanceClass = 0,
        buildId = "ID", buildDisplay = "ID", incremental = "1", type = "user", tags = "release-keys",
        buildTimeMs = 0L, fingerprint = "fp", bootloader = "bl",
    )

    private val features = FeaturesSnapshot(
        mapOf("android.hardware.telephony" to 0, "android.hardware.bluetooth" to 0, "android.hardware.location.gps" to 0),
    )

    /** Readings as a reader would return them for the given permissions: gated fields are null unless granted. */
    private fun readings(
        location: PermissionState = NOT_GRANTED,
        precise: PermissionState = location,
        phone: PermissionState = NOT_GRANTED,
        bluetooth: PermissionState = NOT_GRANTED,
        apiLevel: Int = 37,
    ): DeviceReadings {
        val hasLocation = location == GRANTED
        val hasPrecise = precise == GRANTED
        val hasPhone = phone == GRANTED
        val hasBluetooth = bluetooth == GRANTED
        val position = PositionSnapshot(1.0, 2.0, 5f, 300.0, "gps", 1_000L)
        val link = NetworkLinkSnapshot(
            listOf(1), "wlan0", true, true, true, 30_000, 12_000, listOf("192.0.2.2/24"), listOf("192.0.2.1"),
            listOf("192.0.2.1"), null, false, null, 1500, null,
        )
        val live = LiveReadings(
            uptimeMs = 1L, wallClockMs = 61_000L, cpu = null, memory = null, storage = null, battery = null, power = null,
            sky = SkySnapshot(
                listening = hasPrecise,
                satellites = if (hasPrecise) listOf(GnssSatelliteSnapshot(1, 30f, true), GnssSatelliteSnapshot(6, 20f, false)) else null,
                position = if (hasPrecise) position else null,
            ),
            errors = emptyMap(),
        )
        val oldPhone = hasPhone && apiLevel < 29
        val identifiers = IdentifiersSnapshot(
            "My phone", null, if (oldPhone) "IMEI-1" else null, if (oldPhone) "SIM-SERIAL-1" else null,
            null, null, "BOOT-ID-1", 12, "ANDROID-ID-1", "00ff",
        )
        val static = StaticReadings(
            system = null, features = features, displays = null, cameras = null, biometrics = null, security = null,
            nfc = null, gpu = null, sensors = null, wifi = null,
            location = LocationSnapshot(true, emptyList(), "Chip", 2025, null, null, null, if (hasLocation) position else null),
            audio = null, codecs = null, input = null, printers = PrinterSnapshot(emptyList()), usb = UsbSnapshot(emptyList()),
            network = NetworkSnapshot(
                active = link, others = emptyList(), activeMetered = false, dataSaver = 1,
                wifi = WifiLinkSnapshot(
                    866, 5180, -50, 6, 1200, 1200,
                    ssid = if (hasPrecise) "NETWORK-1" else null, bssid = if (hasPrecise) "MAC-1" else null,
                ),
            ),
            cellular = CellularSnapshot(
                1, true, true, true, true, 1, 2, listOf(5), "Carrier", "Carrier", "310260", "us", "Carrier", "310260", "us",
                false, false, true, true, true, signalLevel = 3, signalDbm = -95,
                dataNetworkType = if (hasPhone || apiLevel >= 33) 20 else null,
                phoneNumber = if (hasPhone) "NUMBER-1" else null,
                subscriptions = if (hasPhone) listOf(SubscriptionSnapshot(0, "SIM", "Carrier", "us", false, "NUMBER-1")) else null,
                imeis = if (oldPhone) listOf("IMEI-1") else emptyList(),
            ),
            platform = null, satellite = null,
            bluetooth = BluetoothSnapshot(
                enabled = true, leFeatures = listOf("LE 2M PHY (faster)" to true), leAudio = true,
                name = if (hasBluetooth) "Pixel 10" else null,
                pairedDevices = if (hasBluetooth) listOf(PairedDeviceSnapshot("Buds", 3, 0x0400)) else null,
            ),
            // IDENTIFIERS-CARD: identifiers = identifiers,
            permissions = PermissionsSnapshot(mapOf(LOCATION to location, PHONE to phone, BLUETOOTH to bluetooth), precise),
            errors = emptyMap(),
        )
        return DeviceReadings(build(apiLevel), live, static)
    }

    private fun items(readings: DeviceReadings): List<Pair<String, InfoItem>> =
        Cards.build(readings).flatMap { section -> section.groups.flatMap { it.items }.map { section.id to it } }

    private fun prompts(readings: DeviceReadings, action: InfoAction): List<Pair<String, InfoItem>> =
        items(readings).filter { it.second.action == action }

    private fun value(readings: DeviceReadings, card: String, label: String): String? =
        items(readings).firstOrNull { it.first == card && it.second.label == label }?.second?.value

    @Test
    fun withoutPermissionsEveryGatedItemHasItsOwnPromptRow() {
        val r = readings()
        assertEquals(
            listOf("location" to "Position", "location" to "Satellites in view", "network" to "Network name", "network" to "Access point address"),
            prompts(r, REQUEST_LOCATION).map { it.first to it.second.label },
        )
        assertEquals(
            listOf("cellular" to "Phone number", "cellular" to "SIM details"),
            prompts(r, REQUEST_PHONE).map { it.first to it.second.label },
        )
        assertEquals(
            listOf("tests" to "Bluetooth printer tests", "printers" to "Bluetooth printers", "bluetooth" to "Device name", "bluetooth" to "Paired devices"),
            prompts(r, REQUEST_BLUETOOTH).map { it.first to it.second.label },
        )
        assertEquals("Tap to allow location access", value(r, "location", "Position"))
        assertEquals("Tap to allow precise location access", value(r, "network", "Network name"))
        assertEquals("Tap to allow phone access", value(r, "cellular", "Phone number"))
        assertEquals("Tap to allow Bluetooth access", value(r, "bluetooth", "Paired devices"))
    }

    @Test
    fun grantingAPermissionTurnsEveryOneOfItsRowsIntoData() {
        val r = readings(location = GRANTED, phone = GRANTED, bluetooth = GRANTED)
        val left = items(r).filter { it.second.action?.permission == true }
        assertTrue("rows still prompting: ${left.map { it.first to it.second.label }}", left.isEmpty())
        assertFalse(items(r).any { "Tap to allow" in it.second.value || "Blocked in Settings" in it.second.value })

        assertTrue(value(r, "location", "Position")!!.startsWith("1.00000, 2.00000"))
        assertEquals("2", value(r, "location", "In view"))
        assertEquals("1", value(r, "location", "Used in fix"))
        assertEquals("1 in view, 1 used · avg 30 dB-Hz", value(r, "location", "GPS"))
        assertEquals("NETWORK-1", value(r, "network", "Network name"))
        assertEquals("MAC-1", value(r, "network", "Access point address"))
        assertEquals("NUMBER-1", value(r, "cellular", "Phone number"))
        assertEquals("Carrier · Physical SIM · US · NUMBER-1", value(r, "cellular", "SIM 1 details"))
        assertEquals("Pixel 10", value(r, "bluetooth", "Device name"))
        assertEquals("Audio / video · Classic + Low Energy", value(r, "bluetooth", "Buds"))
    }

    @Test
    fun onePermissionDoesNotOpenAnothersRows() {
        val r = readings(phone = GRANTED)
        assertTrue(prompts(r, REQUEST_PHONE).isEmpty())
        assertEquals(4, prompts(r, REQUEST_LOCATION).size)
        assertEquals(4, prompts(r, REQUEST_BLUETOOTH).size)
    }

    @Test
    fun approximateLocationOpensPositionButNotTheRowsNeedingPrecise() {
        val r = readings(location = GRANTED, precise = NOT_GRANTED)
        assertEquals(
            listOf("Satellites in view", "Network name", "Access point address"),
            prompts(r, REQUEST_LOCATION).map { it.second.label },
        )
        assertTrue(value(r, "location", "Position")!!.startsWith("1.00000"))
    }

    /** With no GPS receiver there is nothing for the permission to unlock on that row. */
    @Test
    fun satellitesAreNotPromptedForWithoutAReceiver() {
        for (state in listOf(NOT_GRANTED, GRANTED)) {
            val r = readings(location = state)
            val noGps = r.copy(static = r.static.copy(features = FeaturesSnapshot(emptyMap())))
            assertEquals("No GPS receiver", value(noGps, "location", "Satellites in view"))
        }
    }

    @Test
    fun aBlockedPermissionSaysSoOnEveryRow() {
        val r = readings(location = BLOCKED, phone = BLOCKED, bluetooth = BLOCKED)
        val gated = items(r).filter { it.second.action?.permission == true }
        assertEquals(10, gated.size)
        assertTrue(gated.all { it.second.value == "Blocked in Settings — tap to open" })
    }

    @Test
    fun networkTypeNeedsPhoneAccessOnlyBeforeAndroid13() {
        assertEquals("5G (NR)", value(readings(apiLevel = 37), "cellular", "Network type"))
        val old = readings(apiLevel = 31)
        assertEquals("Tap to allow phone access", value(old, "cellular", "Network type"))
        assertEquals("5G (NR)", value(readings(phone = GRANTED, apiLevel = 31), "cellular", "Network type"))
    }

    @Test
    fun imeiIsShownBeforeAndroid10AndExplainedOtherwise() {
        assertEquals("Tap to allow phone access", value(readings(apiLevel = 28), "cellular", "IMEI"))
        val open = readings(phone = GRANTED, apiLevel = 28)
        assertEquals("IMEI-1", value(open, "cellular", "IMEI"))
        val none = open.copy(static = open.static.copy(cellular = open.static.cellular!!.copy(imeis = emptyList())))
        assertEquals("Not reported by this device", value(none, "cellular", "IMEI"))

        // From Android 10 no permission helps, so there is no prompt.
        assertTrue(value(readings(apiLevel = 29), "cellular", "IMEI")!!.startsWith("Not available: since Android 10"))
        val noRadio = open.copy(static = open.static.copy(features = FeaturesSnapshot(emptyMap())))
        assertTrue(value(noRadio, "cellular", "IMEI")!!.startsWith("None: only devices with a cellular radio"))
    }

    @Test
    fun aMissingPermissionReadingCountsAsNotGranted() {
        val r = readings()
        val unread = r.copy(static = r.static.copy(permissions = null))
        assertEquals(10, items(unread).count { it.second.action?.permission == true })
    }

    @Test
    fun gatedRowIsAnOrdinaryRowOnceOpen() {
        val open = group { gatedRow("Name", Gate(GRANTED, REQUEST_PHONE, "phone")) { "value" } }.items.single()
        assertEquals("value", open.value)
        assertNull(open.action)
        val shut = group { gatedRow("Name", Gate(NOT_GRANTED, REQUEST_PHONE, "phone")) { error("must not be read") } }.items.single()
        assertEquals(REQUEST_PHONE, shut.action)
    }

    @Test
    fun pairedDeviceKindsAreNamed() {
        assertEquals("Phone", BluetoothCard.majorClass(0x0200))
        assertEquals("Wearable", BluetoothCard.majorClass(0x0700))
        assertNull(BluetoothCard.majorClass(0x1F00))
        assertNull(BluetoothCard.majorClass(null))
    }

    @Test
    fun printersAreFoundAmongPairedDevices() {
        assertTrue(PrinterCard.isPrinter(PairedDeviceSnapshot("Inner Printer", 2, 0x1F00)))
        assertTrue(PrinterCard.isPrinter(PairedDeviceSnapshot("TM-P20", 1, 0x0600, 0x0680)))
        assertFalse(PrinterCard.isPrinter(PairedDeviceSnapshot("Scanner", 1, 0x0600, 0x0640)))
        assertFalse(PrinterCard.isPrinter(PairedDeviceSnapshot("Buds", 3, 0x0400, 0x0404)))

        val r = readings(bluetooth = GRANTED)
        assertEquals("None paired", value(r, "printers", "Bluetooth printers"))
        val off = r.copy(static = r.static.copy(bluetooth = r.static.bluetooth!!.copy(enabled = false, pairedDevices = null)))
        assertEquals("Switch Bluetooth on to list them", value(off, "printers", "Bluetooth printers"))
        val withPrinter = r.static.bluetooth.copy(pairedDevices = listOf(PairedDeviceSnapshot("InnerPrinter", 1, null)))
        val found = r.copy(static = r.static.copy(bluetooth = withPrinter))
        assertTrue(value(found, "printers", "InnerPrinter") != null)
        assertNull(value(found, "printers", "Bluetooth printers"))
    }

    @Test
    fun aUsbPrinterIsInBothItsCards() {
        val printer = UsbDeviceSnapshot(
            "/dev/bus/usb/001/002", 0x04b8, 0x0202, "EPSON", "TM-T88V", "2.00", 0, 0, 0,
            listOf(UsbConfigurationSnapshot(2, true, listOf(UsbInterfaceSnapshot(7, 1, 2)))),
        )
        val r = readings().let { it.copy(static = it.static.copy(usb = UsbSnapshot(listOf(printer)))) }
        assertEquals("ID 04b8:0202", value(r, "printers", "EPSON TM-T88V"))
        assertEquals("Printer", value(r, "usb", "Kind"))
    }

    @Test
    fun theAllowAllButtonAsksForExactlyWhatRowsStillNeed() {
        fun locked(r: DeviceReadings) = Cards.lockedGroups(Cards.build(r))
        assertEquals(setOf(LOCATION, PHONE, BLUETOOTH), locked(readings()))
        assertEquals(setOf(LOCATION, BLUETOOTH), locked(readings(phone = GRANTED)))
        // Approximate location alone leaves rows waiting for precise, so Location is still asked for.
        assertEquals(setOf(LOCATION), locked(readings(location = GRANTED, precise = NOT_GRANTED, phone = GRANTED, bluetooth = GRANTED)))
        assertEquals(setOf(PHONE), locked(readings(location = GRANTED, phone = BLOCKED, bluetooth = GRANTED)))
        assertTrue(locked(readings(location = GRANTED, phone = GRANTED, bluetooth = GRANTED)).isEmpty())
    }
}
