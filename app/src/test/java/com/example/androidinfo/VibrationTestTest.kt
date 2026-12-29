package com.example.androidinfo

import com.example.androidinfo.data.readers.FrequencyRange
import com.example.androidinfo.tests.VibrationControls
import com.example.androidinfo.tests.VibrationPattern
import com.example.androidinfo.tests.VibrationSetting
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VibrationTestTest {
    private val range = FrequencyRange(low = 50f, high = 170f, natural = 140f)

    @Test
    fun theGridCoversTheRangeOfTheMotor() {
        assertEquals(50f, VibrationSetting(0.5f, 0f).hz(range), 0.01f)
        assertEquals(170f, VibrationSetting(0.5f, 1f).hz(range), 0.01f)
        assertEquals("Outside the grid", VibrationSetting(1f, 0f), VibrationSetting.at(7f, -2f))
        assertEquals("Never off", VibrationSetting.WEAKEST, VibrationSetting.at(0f, 0.5f).x)
        assertEquals(VibrationSetting(1f, 0.25f), VibrationSetting(0.75f, 0.5f).moved(right = 0.5f, up = -0.25f))
    }

    @Test
    fun theCenterIsTheNaturalFrequency() {
        assertEquals(140f, VibrationSetting.center(range).hz(range), 0.01f)
        assertEquals(0.5f, VibrationSetting.center(range).x)
        for (natural in listOf(null, 300f)) {
            assertEquals("Not reported, or out of range", 110f, range.copy(natural = natural).let { VibrationSetting.center(it).hz(it) }, 0.01f)
        }
    }

    @Test
    fun onlyWhatCanBeChangedIsDescribed() {
        val center = VibrationSetting.center(range)
        assertEquals("140 Hz · 50%", center.describe(VibrationControls(strength = true, range = range)))
        assertEquals("Strength 50%", center.describe(VibrationControls(strength = true, range = null)))
        assertNull(center.describe(VibrationControls(strength = false, range = null)))
    }

    @Test
    fun strengthStaysWithinWhatAndroidTakes() {
        assertEquals(255, VibrationSetting.at(1f, 0f).amplitude)
        assertEquals(1, VibrationSetting(0f, 0f).amplitude)
    }

    @Test
    fun stepsKeepToTheLimitsAndAddUp() {
        for (pattern in VibrationPattern.entries) {
            val steps = VibrationSetting.steps(pattern, 0.5f, shortest = 20, longest = 1_000)
            assertTrue(pattern.title, steps.all { it.ms in 20..1_000 })
            val extra = if (pattern.offMs == 0L) 20.0 else 0.0
            // Dividing a long step loses less than a millisecond a piece.
            assertEquals(pattern.title, pattern.onMs + pattern.offMs + extra, steps.sumOf { it.ms }.toDouble(), steps.size.toDouble())
            assertEquals("Ends at rest", 0f, steps.last().strength)
        }
    }
}
