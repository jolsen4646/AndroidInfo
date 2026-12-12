package com.example.androidinfo

import com.example.androidinfo.data.Gates
import com.example.androidinfo.data.InfoAction
import com.example.androidinfo.data.InfoItem
import com.example.androidinfo.data.PermissionGroup
import com.example.androidinfo.data.PermissionState
import com.example.androidinfo.data.cards.IdentifiersCard
import com.example.androidinfo.data.readers.BuildInfo
import com.example.androidinfo.data.readers.IdentifiersSnapshot
import com.example.androidinfo.data.readers.PermissionsSnapshot
import com.example.androidinfo.data.readers.VolumeSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** An identifier is shown only if the device returned it; otherwise the row says who closed it and when. */
class IdentifiersCardTest {
    private fun build(apiLevel: Int) = BuildInfo(
        manufacturer = "Google", brand = "google", model = "Pixel", device = "d", product = "p",
        board = "b", hardware = "h", socManufacturer = null, socModel = null, sku = null,
        supportedAbis = listOf("arm64-v8a"), supports64Bit = true, androidVersion = "x", displayVersion = "x",
        apiLevel = apiLevel, codename = "REL", securityPatch = "2026-12-05", mediaPerformanceClass = 0,
        buildId = "ID", buildDisplay = "ID", incremental = "1", type = "user", tags = "release-keys",
        buildTimeMs = 0L, fingerprint = "fp", bootloader = "bl",
    )

    private val nothing = IdentifiersSnapshot(null, null, null, null, null, null, null, null, null, null)
    private val everything = IdentifiersSnapshot(
        deviceName = "My phone", serial = "SERIAL-1", imei = "IMEI-1", simSerial = "SIM-SERIAL-1",
        wifiMac = "MAC-1", socSerial = "1234567", bootId = "boot-id", bootCount = 42,
        androidId = "ANDROID-ID-1", widevineId = "00ff",
    )

    private fun rows(
        ids: IdentifiersSnapshot,
        apiLevel: Int,
        phone: PermissionState = PermissionState.NOT_GRANTED,
        volumes: List<VolumeSnapshot>? = null,
    ): Map<String, InfoItem> {
        val gates = Gates(PermissionsSnapshot(mapOf(PermissionGroup.PHONE to phone), PermissionState.NOT_GRANTED))
        return IdentifiersCard.section(ids, volumes, gates, build(apiLevel), 60_000L, 600_000L)
            .groups.flatMap { it.items }.associateBy { it.label }
    }

    @Test
    fun onCurrentAndroidTheHardwareIdentifiersAreClosedAndNeverPrompt() {
        val rows = rows(nothing, apiLevel = 37)
        assertEquals("Closed to apps since Android 8", rows.getValue("Serial number").value)
        assertEquals("Closed to apps since Android 10", rows.getValue("IMEI").value)
        assertEquals("Closed to apps since Android 10", rows.getValue("SIM serial (ICCID)").value)
        assertEquals("Closed to apps since Android 11", rows.getValue("Wi-Fi MAC address").value)
        assertEquals("Closed to apps since Android 6", rows.getValue("Bluetooth MAC address").value)
        assertEquals("Not exposed on this device", rows.getValue("SoC serial number").value)
        assertEquals("None present", rows.getValue("Removable storage ID").value)
        assertEquals(emptyList<InfoItem>(), rows.values.filter { it.action != null })
    }

    @Test
    fun beforeAndroid10ImeiAndSimSerialWaitForThePhonePermission() {
        val locked = rows(nothing, apiLevel = 28)
        assertEquals("Tap to allow phone access", locked.getValue("IMEI").value)
        assertEquals(InfoAction.RequestPermission(PermissionGroup.PHONE), locked.getValue("SIM serial (ICCID)").action)

        val open = rows(everything, apiLevel = 28, phone = PermissionState.GRANTED)
        assertEquals("IMEI-1", open.getValue("IMEI").value)
        assertEquals("SIM-SERIAL-1", open.getValue("SIM serial (ICCID)").value)
        assertNull(open.getValue("IMEI").action)
    }

    @Test
    fun anOldDeviceShowsWhatItStillReports() {
        val rows = rows(everything, apiLevel = 23, phone = PermissionState.GRANTED)
        assertEquals("SERIAL-1", rows.getValue("Serial number").value)
        assertEquals("MAC-1", rows.getValue("Wi-Fi MAC address").value)
        assertEquals("Reported from Android 7 only", rows.getValue("Boot count").value)
        assertEquals("Not reported by this device", rows(nothing, apiLevel = 29).getValue("Wi-Fi MAC address").value)
        assertEquals("Not reported", rows(nothing, apiLevel = 23).getValue("Serial number").value)
    }

    @Test
    fun valuesTheDeviceReturnsAreShownAsTheyAre() {
        val rows = rows(everything, apiLevel = 37)
        assertEquals("My phone", rows.getValue("Device name").value)
        assertEquals("1234567", rows.getValue("SoC serial number").value)
        assertEquals("boot-id", rows.getValue("Boot ID").value)
        assertEquals("42", rows.getValue("Boot count").value)
        assertEquals("ANDROID-ID-1", rows.getValue("Android ID").value)
        assertEquals("00ff", rows.getValue("Widevine device ID").value)
        // A serial the snapshot somehow carries is still not shown where Android has closed it.
        assertEquals("Closed to apps since Android 8", rows.getValue("Serial number").value)
    }

    @Test
    fun removableStorageIsListedByItsVolumeId() {
        val card = VolumeSnapshot("SD card", null, "/storage/VOLUME-1", "vfat", "mounted", false, true, false, "VOLUME-1")
        val internal = VolumeSnapshot("Internal", null, "/storage/emulated/0", null, "mounted", true, false, true, null)
        val rows = rows(nothing, apiLevel = 37, volumes = listOf(internal, card))
        assertEquals("VOLUME-1", rows.getValue("Storage ID: SD card").value)
        assertNull(rows["Removable storage ID"])
    }

    @Test
    fun startTimeIsRoundedToTheMinuteAndNeedsBothClocks() {
        assertEquals(IdentifiersCard.startedAt(60_000L, 600_000L), IdentifiersCard.startedAt(60_900L, 600_000L))
        assertNull(IdentifiersCard.startedAt(null, 600_000L))
    }
}
