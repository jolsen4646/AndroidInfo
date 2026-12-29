package com.example.androidinfo

import com.example.androidinfo.data.Gates
import com.example.androidinfo.data.InfoAction
import com.example.androidinfo.data.cards.HardwareTestsCard
import com.example.androidinfo.data.readers.AudioDeviceSnapshot
import com.example.androidinfo.tests.SoundLevel
import com.example.androidinfo.tests.ToneGenerator
import com.example.androidinfo.tests.ToneSetting
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SoundTestsTest {
    private val rate = 48_000

    /** [settings], 10 ms each, as the left and the right channel. */
    private fun play(vararg settings: ToneSetting?): Pair<List<Int>, List<Int>> {
        val tone = ToneGenerator(rate)
        val all = settings.flatMap { setting -> ShortArray(960).also { tone.fill(it, setting) }.map { it.toInt() } }
        return all.filterIndexed { i, _ -> i % 2 == 0 } to all.filterIndexed { i, _ -> i % 2 == 1 }
    }

    private fun waves(channel: List<Int>) = channel.zipWithNext().count { [a, b] -> a < 0 && b >= 0 }

    @Test
    fun theGridCoversWhatCanBeHeard() {
        assertEquals(50.0, ToneSetting(0f, 0f).hz, 0.01)
        assertEquals(1_000.0, ToneSetting.CENTER.hz, 0.01)
        assertEquals(20_000.0, ToneSetting(1f, 1f).hz, 0.01)
        assertEquals("Outside the grid", ToneSetting(0f, 1f), ToneSetting.at(-3f, 4f))
        assertEquals("Almost at the edge", listOf(0f, 1f, 0.1f), listOf(0.02f, 0.98f, 0.1f).map { ToneSetting.at(it, 0.5f).x })
        assertEquals(ToneSetting(1f, 0.25f), ToneSetting(0.75f, 0.5f).moved(right = 0.5f, up = -0.25f))
    }

    @Test
    fun theSettingIsPutInWords() {
        assertEquals("1.0 kHz · Center", ToneSetting.CENTER.describe())
        assertEquals("50 Hz · Left only", ToneSetting(0f, 0f).describe())
        assertEquals("20.0 kHz · Right only", ToneSetting(1f, 1f).describe())
        assertEquals("1.0 kHz · 50% left", ToneSetting(0.25f, 0.5f).describe())
    }

    @Test
    fun atAnEdgeOnlyThatSideIsHeard() {
        val [left, right] = play(ToneSetting(0f, 0.5f), ToneSetting(0f, 0.5f))
        assertTrue(right.all { it == 0 })
        assertTrue(left.max() in 16_000..ToneGenerator.PEAK)
        assertTrue(play(ToneSetting(1f, 0.5f), ToneSetting(1f, 0.5f)).first.all { it == 0 })
    }

    @Test
    fun itIsEquallyLoudFromSideToSide() {
        for (x in listOf(0f, 0.1f, 0.25f, 0.5f, 0.8f, 1f)) with(ToneSetting(x, 0.5f)) { assertEquals(1.0, left * left + right * right, 0.001) }
    }

    @Test
    fun aToneHasTheChosenPitch() {
        fun second(y: Float) = waves(play(*Array(100) { ToneSetting(0f, y) }).first)
        assertEquals(50.0, second(0f).toDouble(), 1.0)
        assertEquals(1_000.0, second(0.5f).toDouble(), 1.0)
        assertEquals(20_000.0, second(1f).toDouble(), 2.0)
    }

    /** Between two samples a 1 kHz tone changes by 13% of its peak at most. A jump would be a click. */
    @Test
    fun changesAndEndsAreWithoutClicks() {
        val low = ToneSetting(0f, 0.2f)
        val [left, right] = play(low, low, ToneSetting(1f, 0.5f), ToneSetting(0f, 0.3f), ToneSetting.CENTER, low, null)
        for (channel in listOf(left, right)) {
            assertTrue((listOf(0) + channel).zipWithNext().all { [a, b] -> abs(a - b) <= ToneGenerator.PEAK * 0.14 })
            assertTrue("Fades in and out", (channel.take(20) + channel.takeLast(20)).all { abs(it) < 1_000 })
        }
        assertTrue("Silent after the end", play(low, null, null).first.takeLast(480).all { it == 0 })
    }

    private val speaker = AudioDeviceSnapshot(type = 2, name = "", output = true, sampleRates = listOf(), channelCounts = listOf())

    @Test
    fun onlySoundHardwareThatIsThereIsTested() {
        fun tests(vararg devices: AudioDeviceSnapshot) = HardwareTestsCard.sound(devices.toList(), Gates(null)).map { it.action }
        assertEquals(listOf(InfoAction.TestSpeaker), tests(speaker))
        assertEquals(listOf(InfoAction.TestMicrophone), tests(speaker.copy(type = 15, output = false)))
        assertEquals("A phone line is not a microphone", listOf<InfoAction>(), tests(speaker.copy(type = 18, output = false)))
        assertTrue(tests().isEmpty())
    }

    @Test
    fun loudnessIsMeasuredAgainstTheLoudestPossible() {
        assertEquals(0f, SoundLevel.decibels(ShortArray(100) { -32_768 }, 100)!!, 0.01f)
        assertEquals(-20f, SoundLevel.decibels(ShortArray(100) { 3_277 }, 100)!!, 0.01f)
        assertNull("Only zeros", SoundLevel.decibels(ShortArray(100), 100))
        assertNull("Leftovers after the count are ignored", SoundLevel.decibels(ShortArray(100) { if (it < 50) 0 else 9 }, 50))
        assertEquals(1f, SoundLevel.fraction(0f))
        assertEquals(0f, SoundLevel.fraction(-90f))
    }
}
