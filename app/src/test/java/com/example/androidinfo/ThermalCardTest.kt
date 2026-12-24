package com.example.androidinfo

import com.example.androidinfo.data.cards.ThermalCard
import com.example.androidinfo.data.readers.BuildInfo
import com.example.androidinfo.data.readers.PowerSnapshot
import com.example.androidinfo.data.readers.ThermalZoneSnapshot
import org.junit.Assert.assertEquals
import org.junit.Test

class ThermalCardTest {
    private fun testBuild(apiLevel: Int = 33) = BuildInfo(
        manufacturer = "Google", brand = "google", model = "Pixel 10", device = "frankel", product = "frankel",
        board = "frankel", hardware = "frankel", socManufacturer = "Google", socModel = "Tensor G5", sku = null,
        supportedAbis = listOf("arm64-v8a"), supports64Bit = true, androidVersion = "17", displayVersion = "17",
        apiLevel = apiLevel, codename = "REL", securityPatch = "2026-12-05", mediaPerformanceClass = 0,
        buildId = "ID", buildDisplay = "ID", incremental = "1", type = "user", tags = "release-keys",
        buildTimeMs = 0L, fingerprint = "fp", bootloader = "bl",
    )

    private fun card(zones: List<Pair<String, Long>>, apiLevel: Int = 33) = ThermalCard.section(
        PowerSnapshot(0, 0.5f, zones.map { ThermalZoneSnapshot(it.first, it.second) }, false, false, false, null), testBuild(apiLevel),
    )

    @Test
    fun sensorsFarColderThanTheRestAreMarked() {
        val zones = listOf("gpu" to 38_400L, "soc" to 92L, "conn-therm" to -40_000L, "cpu" to 95_000L, "skin" to 33_000L, "modem" to 38_100L)
        val rows = card(zones).groups.last().items.associate { it.label to it.value }
        assertEquals("38.4 °C", rows["gpu"])
        assertEquals("0.1 °C (improbable reading)", rows["soc"])
        assertEquals("-40.0 °C (improbable reading)", rows["conn-therm"])
        assertEquals("95.0 °C", rows["cpu"])
    }

    @Test
    fun aColdDeviceIsNotImprobable() {
        assertEquals(listOf(false, false, false), ThermalCard.improbableZones(listOf(-5.0, 0.1, 12.0)))
        assertEquals(listOf(false, false), ThermalCard.improbableZones(listOf(0.1, 38.0))) // Too few to compare.
    }

    @Test
    fun aDeviceThatHidesItsSensorsSaysSo() {
        val rows = card(emptyList()).groups.single().items.map { it.label to it.value }
        assertEquals(
            listOf(
                "Thermal status" to "Normal",
                "Headroom" to "50% of the way to heavy throttling",
                "Temperature sensors" to "None that apps can read",
            ),
            rows,
        )
        assertEquals("Reported from Android 10 only", card(emptyList(), apiLevel = 28).groups.single().items.first().value)
    }
}
