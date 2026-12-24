package com.example.androidinfo

import com.example.androidinfo.data.InfoAction
import com.example.androidinfo.data.cards.DisplayCard
import com.example.androidinfo.data.readers.DisplaySnapshot
import com.example.androidinfo.tests.TestPattern
import com.example.androidinfo.ui.ReportExporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DisplayTestsTest {
    @Test
    fun patternsRunInOrderAndEnd() {
        assertEquals(TestPattern.entries.toList(), generateSequence(TestPattern.BLACK) { it.next() }.toList())
        assertNull(TestPattern.entries.last().next())
    }

    @Test
    fun gradientsReachBlackAndWhite() {
        for (size in listOf(720, 1280, 1920)) {
            val ramp = (0 until size).map { TestPattern.ramp(it, size) }
            val steps = (0 until size).map { TestPattern.step(it, size) }
            for (values in listOf(ramp, steps)) {
                assertEquals(0, values.first())
                assertEquals(255, values.last())
                assertEquals(values.sorted(), values)
            }
            assertEquals(256, ramp.distinct().size)
            assertEquals(TestPattern.GREY_STEPS, steps.distinct().size)
        }
    }

    private fun display(id: Int) =
        DisplaySnapshot(id, "Screen", 720, 1600, 320, 300f, 300f, 2f, 60f, listOf(), 0, 2, null, null, null, null)

    @Test
    fun everyDisplayHasTestsAndTheReportHasNone() {
        val section = DisplayCard.section(listOf(display(0), display(11)), null)
        val actions = section.groups.flatMap { it.items }.mapNotNull { it.action }
        assertEquals(
            listOf(
                InfoAction.TestPatterns(0),
                InfoAction.TestPatterns(11),
                InfoAction.IdentifyDisplays,
            ),
            actions,
        )
        val json = ReportExporter.toJson(listOf(section), "2026-12-24T00:00:00Z")
        assertFalse("Test patterns" in json || "All displays" in json)
    }
}
