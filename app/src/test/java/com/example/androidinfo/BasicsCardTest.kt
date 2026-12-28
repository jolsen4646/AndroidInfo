package com.example.androidinfo

import com.example.androidinfo.data.UNAVAILABLE
import com.example.androidinfo.data.cards.SecurityCard
import com.example.androidinfo.data.cards.BasicsCard
import com.example.androidinfo.data.cards.BatteryCard
import com.example.androidinfo.data.cards.DisplayCard
import com.example.androidinfo.data.readers.BatterySnapshot
import com.example.androidinfo.data.readers.CpuSnapshot
import com.example.androidinfo.data.readers.BuildInfo
import com.example.androidinfo.data.readers.DisplaySnapshot
import com.example.androidinfo.data.readers.FeaturesSnapshot
import com.example.androidinfo.data.readers.MemorySnapshot
import com.example.androidinfo.data.readers.NfcSnapshot
import com.example.androidinfo.data.readers.SecuritySnapshot
import com.example.androidinfo.data.readers.ParsedCpuInfo
import com.example.androidinfo.data.readers.CpuInfoParser
import com.example.androidinfo.data.readers.SpaceUsage
import com.example.androidinfo.data.readers.StorageSnapshot
import com.example.androidinfo.data.readers.VolumeSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BasicsCardTest {
    private val gb = 1024L * 1024 * 1024
    private val storageGb = 1_000_000_000L
    private fun build(manufacturer: String = "Acme", model: String = "Model 1", brand: String = "acme") = BuildInfo(
        manufacturer = manufacturer, brand = brand, model = model, device = "codename", product = "codename",
        board = "codename", hardware = "codename", socManufacturer = "Acme", socModel = "Chip 1", sku = null,
        supportedAbis = listOf("arm64-v8a"), supports64Bit = true, androidVersion = "17", displayVersion = "17",
        apiLevel = 37, codename = "REL", securityPatch = "2026-12-05", mediaPerformanceClass = 0,
        buildId = "ID", buildDisplay = "ID", incremental = "1", type = "user", tags = "release-keys",
        buildTimeMs = 0L, fingerprint = "fp", bootloader = "bl",
    )

    @Test
    fun theDeviceIsNamedAfterItsBrand() {
        fun name(manufacturer: String, brand: String, model: String = "Model 1") = build(manufacturer, model, brand).deviceName
        assertEquals("Shop Model 1", name("Factory", "Shop"))
        assertEquals("Acme Model 1", name("Acme", "acme"))
        assertEquals("Acme Model 1", name("Acme", "generic"))
        assertEquals("Shop Model 1", name("unknown", "Shop"))
        assertEquals("Android Model 1", name("unknown", "Android", "Android Model 1"))
        assertEquals("Shop", name("Factory", "Shop", ""))
    }

    private val parsed: ParsedCpuInfo = CpuInfoParser.parse("")

    private val cpu = CpuSnapshot("Acme", "Chip 1", 8, listOf("arm64-v8a"), true, parsed, emptyList(), null)
    private val memory = MemorySnapshot(
        totalBytes = 12 * gb, availableBytes = 3 * gb, advertisedBytes = 12 * gb, thresholdBytes = gb,
        lowMemory = false, procMeminfo = emptyMap(), lowRamDevice = false, heapMb = 256, largeHeapMb = 512,
    )
    private val sdCard = VolumeSnapshot("SD card", SpaceUsage(64 * storageGb, 14 * storageGb), "/storage/1234", "vfat", "mounted", false, true, false, "1234")
    private fun storage(volumes: List<VolumeSnapshot> = emptyList()) = StorageSnapshot(
        true, 128 * storageGb, SpaceUsage(110 * storageGb, 28 * storageGb), null, "f2fs", "Encrypted", null, null, null, volumes,
    )
    private val battery = BatterySnapshot(82, 100, true, 2, 1, 2, 250, 4200, "Li-ion", null, null, true, 10)
    private val display = DisplaySnapshot(
        0, "Built-in Screen", 1080, 2400, 420, 400f, 400f, 2.625f, 60f, emptyList(), 0, 2, null, null, null, null,
    )
    private val external = display.copy(id = 3, name = "HDMI", widthPx = 1920, heightPx = 1080)

    private fun nfc(adapter: Boolean = true, enabled: Boolean? = true) = NfcSnapshot(adapter, enabled, null, null)

    private fun security(developerOptions: Boolean? = false, usb: Boolean? = false, wireless: Boolean? = false) =
        SecuritySnapshot(true, developerOptions, usb, wireless, null, false, null, null, null)

    private fun rows(
        storage: StorageSnapshot? = storage(),
        displays: List<DisplaySnapshot>? = listOf(display),
        battery: BatterySnapshot? = this.battery,
        nfc: NfcSnapshot? = nfc(),
        features: FeaturesSnapshot? = FeaturesSnapshot(mapOf("android.hardware.nfc" to 0)),
        security: SecuritySnapshot? = security(),
    ) = BasicsCard.section(build(), cpu, memory, storage, battery, displays, nfc, features, security)
        .groups.single().items.associateBy { it.label }

    @Test
    fun rows_carryTheSharedReadings() {
        val rows = rows()
        assertEquals("Acme Model 1", rows.getValue("Device").value)
        assertEquals("17", rows.getValue("Android version").value)
        assertEquals("37", rows.getValue("API level").value)
        assertEquals("Acme Chip 1 · 8 cores", rows.getValue("Processor").value)
        assertEquals("9.00 GB used of 12.00 GB\n3.00 GB available", rows.getValue("Memory").value)
        assertEquals(0.75f, rows.getValue("Memory").fraction!!, 0.001f)
        assertEquals("82.00 GB used of 110.00 GB\n28.00 GB free\n128.00 GB advertised", rows.getValue("Storage").value)
        assertEquals("82% · Charging", rows.getValue("Battery").value)
        assertEquals("1080 × 2400 px\n68.6 × 152.4 mm (6.58\" diagonal)", rows.getValue("Display").value)
    }

    @Test
    fun singleStorageDevice_hasNoDeviceCountRow() {
        assertNull(rows()["Storage devices"])
    }

    @Test
    fun nfcRow_reportsPresenceAndState() {
        assertEquals("Present, enabled", rows().getValue("NFC").value)
        assertEquals("Present, disabled", rows(nfc = nfc(enabled = false)).getValue("NFC").value)
        assertEquals("Not present", rows(nfc = nfc(adapter = false, enabled = null), features = FeaturesSnapshot(emptyMap())).getValue("NFC").value)
        assertEquals(
            "Declared, but no NFC adapter is available",
            rows(nfc = nfc(adapter = false, enabled = null)).getValue("NFC").value,
        )
    }

    @Test
    fun severalStorageDevices_areAggregatedAndCounted() {
        val rows = rows(storage = storage(listOf(sdCard)))
        assertEquals("132.00 GB used of 174.00 GB\n42.00 GB free\n192.00 GB advertised", rows.getValue("Storage").value)
        assertEquals("2 (internal + 1 removable)", rows.getValue("Storage devices").value)
    }

    @Test
    fun displayRow_usesTheBuiltInScreenEvenWhenListedSecond() {
        val rows = rows(displays = listOf(external, display))
        assertEquals(true, rows.getValue("Display").value.startsWith("1080 × 2400 px"))
    }

    /** Mains-powered terminals report no battery, yet Android fills in a level of 50%. */
    @Test
    fun missingBattery_showsNoPlaceholderValues() {
        val none = BatterySnapshot(50, 100, false, 1, 0, 1, 0, 0, "", null, null, false, null)
        val row = rows(battery = none).getValue("Battery")
        assertEquals("Not present", row.value)
        assertNull(row.fraction)

        val card = BatteryCard.section(none, null)
        assertEquals(listOf("Present" to "No"), card.groups.first().items.map { it.label to it.value })
    }

    @Test
    fun displaySize_isNotGuessedFromUnusableDensities() {
        fun size(display: DisplaySnapshot) =
            DisplayCard.section(listOf(display)).groups.first().items.first { it.label == "Physical size" }.value

        // A USB customer screen: a virtual display whose xdpi/ydpi are only its nominal density.
        val virtual = display.copy(id = 2, widthPx = 1280, heightPx = 800, densityDpi = 160, xdpi = 160f, ydpi = 160f)
        assertEquals("Not reported by this display", size(virtual))
        // The same figures on the built-in screen are taken at face value.
        assertEquals("203.2 × 127.0 mm (9.43\" diagonal)", size(virtual.copy(id = 0)))

        // A panel declared as 53 × 88 mm for 720 × 1600 pixels.
        val wrong = display.copy(widthPx = 720, heightPx = 1600, xdpi = 345f, ydpi = 460f)
        assertEquals(true, size(wrong).startsWith("Not known"))
        assertEquals("720 × 1600 px\nPhysical size not known", rows(displays = listOf(wrong)).getValue("Display").value)
    }

    @Test
    fun manufacturerIsNotRepeatedWhenTheModelStartsWithIt() {
        val section = BasicsCard.section(
            build("acme", "Acme Galaxy"), null, null, null, null, null, null, null, null,
        )
        val rows = section.groups.single().items.associateBy { it.label }
        assertEquals("Acme Galaxy", rows.getValue("Device").value)
    }

    @Test
    fun placeholderManufacturerIsLeftOut() {
        val section = BasicsCard.section(
            build("unknown", "Android SDK built for x86", brand = "Android"), null, null, null, null, null, null, null, null,
        )
        val rows = section.groups.single().items.associateBy { it.label }
        assertEquals("Android SDK built for x86", rows.getValue("Device").value)
    }

    @Test
    fun missingReadings_showAsUnavailable() {
        val rows = BasicsCard.section(build(), null, null, null, null, null, null, null, null)
            .groups.single().items.associateBy { it.label }
        for (label in listOf("Processor", "Memory", "Storage", "Display", "Battery", "NFC")) {
            assertEquals(label, UNAVAILABLE, rows.getValue(label).value)
        }
    }

    @Test
    fun developerOptionsStateIsShown() {
        assertEquals("Off, or hidden by Android", rows().getValue("Developer options").value)
        assertEquals("On", rows(security = security(developerOptions = true)).getValue("Developer options").value)
        assertEquals(UNAVAILABLE, rows(security = security(developerOptions = null)).getValue("Developer options").value)
        assertEquals(UNAVAILABLE, rows(security = null).getValue("Developer options").value)
    }

    @Test
    fun debuggingStateIsShown() {
        assertEquals("Off", rows().getValue("USB debugging").value)
        assertEquals("Off", rows().getValue("Wireless debugging").value)
        val on = rows(security = security(usb = true, wireless = true))
        assertEquals("On", on.getValue("USB debugging").value)
        assertEquals("On", on.getValue("Wireless debugging").value)
        assertEquals(UNAVAILABLE, rows(security = security(wireless = null)).getValue("Wireless debugging").value)
    }

    /** Some Android 17 builds tell apps these two settings are off whatever their real state. */
    @Test
    fun hiddenDeveloperStateIsReadFromOtherEvidence() {
        fun snapshot(usbAdb: Boolean?, wireless: Boolean? = false) =
            SecuritySnapshot(true, false, false, wireless, null, false, null, null, null, usbAdbActive = usbAdb)

        val usbOn = snapshot(usbAdb = true)
        assertEquals("On", SecurityCard.usbDebugging(usbOn))
        assertEquals("On (debugging is on)", SecurityCard.developerOptions(usbOn, 37))

        val wirelessOn = snapshot(usbAdb = false, wireless = true)
        assertEquals("Off", SecurityCard.usbDebugging(wirelessOn))
        assertEquals("On (debugging is on)", SecurityCard.developerOptions(wirelessOn, 37))

        val nothing = snapshot(usbAdb = false)
        assertEquals("Off", SecurityCard.usbDebugging(nothing))
        assertEquals("Off, or hidden by Android", SecurityCard.developerOptions(nothing, 37))
        assertEquals("Off", SecurityCard.developerOptions(nothing, 35))
    }
}
