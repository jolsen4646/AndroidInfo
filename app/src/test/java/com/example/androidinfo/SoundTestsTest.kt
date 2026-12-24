package com.example.androidinfo

import com.example.androidinfo.data.InfoAction
import com.example.androidinfo.data.cards.AudioCard
import com.example.androidinfo.data.readers.AudioDeviceSnapshot
import com.example.androidinfo.tests.Tone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SoundTestsTest {
    @Test
    fun aToneComesFromTheChosenSideOnly() {
        val samples = Tone.samples(48_000, 1_000, left = true, right = false)
        assertEquals(96_000, samples.size)
        val [left, right] = samples.withIndex().partition { it.index % 2 == 0 }
        assertTrue(right.all { it.value.toInt() == 0 })
        assertTrue(left.maxOf { it.value.toInt() } in 16_000..16_384)
        // A thousand waves in one second: the signal rises through zero that often.
        assertEquals(1_000, left.zipWithNext().count { [a, b] -> a.value < 0 && b.value >= 0 }.let { (it + 5) / 10 * 10 })
    }

    @Test
    fun aToneStartsAndEndsSoftly() {
        val samples = Tone.samples(48_000, 1_000, left = true, right = true)
        for (edge in listOf(samples.take(40), samples.takeLast(40))) assertTrue(edge.all { it in -1_000..1_000 })
    }

    private val speaker = AudioDeviceSnapshot(type = 2, name = "", output = true, sampleRates = listOf(), channelCounts = listOf())

    @Test
    fun onlySoundHardwareThatIsThereIsTested() {
        assertEquals(listOf(InfoAction.TestSpeaker), AudioCard.testRows(listOf(speaker)).map { it.action })
        assertTrue(AudioCard.testRows(listOf()).isEmpty())
    }
}
