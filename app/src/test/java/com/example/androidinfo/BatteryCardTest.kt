package com.example.androidinfo

import com.example.androidinfo.data.cards.BatteryCard
import com.example.androidinfo.data.readers.BatterySnapshot
import com.example.androidinfo.data.readers.BuildInfo
import com.example.androidinfo.data.readers.PowerSnapshot
import com.example.androidinfo.data.readers.ThermalZoneSnapshot
import org.junit.Assert.assertEquals
import org.junit.Test

class BatteryCardTest {
    private fun testBuild(apiLevel: Int = 33) = BuildInfo(
        manufacturer = "Google", brand = "google", model = "Pixel 10", device = "frankel", product = "frankel",
        board = "frankel", hardware = "frankel", socManufacturer = "Google", socModel = "Tensor G5", sku = null,
        supportedAbis = listOf("arm64-v8a"), supports64Bit = true, androidVersion = "17", displayVersion = "17",
        apiLevel = apiLevel, codename = "REL", securityPatch = "2026-12-05", mediaPerformanceClass = 0,
        buildId = "ID", buildDisplay = "ID", incremental = "1", type = "user", tags = "release-keys",
        buildTimeMs = 0L, fingerprint = "fp", bootloader = "bl",
    )

    private val charging = 2
    private val discharging = 3

    private fun battery(level: Int, status: Int, microAmps: Int?, microAh: Int?, millivolts: Int = 8_594, tenths: Int = 250) = BatterySnapshot(
        level = level, scale = 100, present = true, status = status, plugged = 2, health = 2, temperature = tenths,
        voltageMv = millivolts, technology = "Li-ion", currentMicroAmps = microAmps, chargeCounterMicroAh = microAh,
        cycleCountSupported = false, cycleCount = null,
    )

    private fun rows(battery: BatterySnapshot, zones: List<ThermalZoneSnapshot> = emptyList()): Map<String, String> =
        BatteryCard.section(battery, PowerSnapshot(0, null, zones, false, false, false, null), testBuild())
            .groups.flatMap { it.items }.associate { it.label to it.value }

    @Test
    fun plausibleReadingsAreShownPlain() {
        val rows = rows(battery(97, charging, 450_000, 4_914_020, millivolts = 4_361))
        assertEquals("450 mA", rows["Current"])
        assertEquals("4914 mAh", rows["Remaining charge"])
        assertEquals("4.361 V", rows["Voltage"])
        assertEquals("25.0 °C", rows["Temperature"])
    }

    @Test
    fun improbableReadingsAreShownAndMarked() {
        val rows = rows(battery(92, charging, 12, 1, millivolts = 0, tenths = -400))
        assertEquals("12 µA (improbable reading)", rows["Current"])
        assertEquals("1 µAh (improbable reading)", rows["Remaining charge"])
        assertEquals("0.000 V (improbable reading)", rows["Voltage"])
        assertEquals("-40.0 °C (improbable reading)", rows["Temperature"])
    }

    @Test
    fun smallValuesThatCanBeRealAreNotMarked() {
        assertEquals("50 mAh", rows(battery(1, discharging, -300_000, 50_000))["Remaining charge"])
        assertEquals("500 µA", rows(battery(99, charging, 500, null))["Current"])
        assertEquals("-500 µA (improbable reading)", rows(battery(99, discharging, -500, null))["Current"])
    }

    @Test
    fun sensorsFarColderThanTheRestAreMarked() {
        val zones = listOf("gpu" to 38_400L, "soc" to 92L, "conn-therm" to -40_000L, "cpu" to 95_000L, "skin" to 33_000L, "modem" to 38_100L)
        val rows = rows(battery(92, charging, 450_000, 4_000_000), zones.map { ThermalZoneSnapshot(it.first, it.second) })
        assertEquals("38.4 °C", rows["gpu"])
        assertEquals("0.1 °C (improbable reading)", rows["soc"])
        assertEquals("-40.0 °C (improbable reading)", rows["conn-therm"])
        assertEquals("95.0 °C", rows["cpu"])
    }

    @Test
    fun aColdDeviceIsNotImprobable() {
        assertEquals(listOf(false, false, false), BatteryCard.improbableZones(listOf(-5.0, 0.1, 12.0)))
        assertEquals(listOf(false, false), BatteryCard.improbableZones(listOf(0.1, 38.0))) // Too few to compare.
    }
}
