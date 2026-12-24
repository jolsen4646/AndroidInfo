package com.example.androidinfo

import com.example.androidinfo.data.cards.BatteryCard
import com.example.androidinfo.data.readers.BatterySnapshot
import com.example.androidinfo.data.readers.PowerSnapshot
import org.junit.Assert.assertEquals
import org.junit.Test

class BatteryCardTest {
    private val charging = 2
    private val discharging = 3

    private fun battery(level: Int, status: Int, microAmps: Int?, microAh: Int?, millivolts: Int = 8_594, tenths: Int = 250) = BatterySnapshot(
        level = level, scale = 100, present = true, status = status, plugged = 2, health = 2, temperature = tenths,
        voltageMv = millivolts, technology = "Li-ion", currentMicroAmps = microAmps, chargeCounterMicroAh = microAh,
        cycleCountSupported = false, cycleCount = null,
    )

    private fun rows(battery: BatterySnapshot): Map<String, String> =
        BatteryCard.section(battery, PowerSnapshot(0, null, emptyList(), false, false, false, null))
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
}
