package com.example.androidinfo

import com.example.androidinfo.data.InfoAction
import com.example.androidinfo.data.cards.HardwareTestsCard
import com.example.androidinfo.data.readers.DisplaySnapshot
import com.example.androidinfo.tests.TestPattern
import com.example.androidinfo.tests.TouchGrid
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

    @Test
    fun touchedSquaresAndFingersAreCounted() {
        val grid = TouchGrid(720, 1600, 72)
        assertEquals(10 to 22, grid.columns to grid.rows)
        grid.fingerDown(0)
        grid.touch(0f, 0f)
        grid.touch(5f, 5f)
        grid.fingerDown(1)
        grid.touch(720f, 1600f) // The far edge belongs to the last square.
        grid.touch(-1f, 10f)
        assertTrue(grid.isTouched(0, 0) && grid.isTouched(9, 21))
        assertEquals(listOf("2 of 220 squares", "Fingers: 2 now, 2 at most"), grid.summary())
        grid.fingerUp(1)
        assertEquals(1, grid.fingers)
        assertEquals(2, grid.mostFingers)
        assertFalse(grid.complete)
        for (x in 0 until 10) for (y in 0 until 22) grid.touch(x * 72f + 1, y * 1600f / 22 + 1)
        assertTrue(grid.complete)
    }

    private fun display(id: Int) =
        DisplaySnapshot(id, "Screen", 720, 1600, 320, 300f, 300f, 2f, 60f, listOf(), 0, 2, null, null, null, null)

    @Test
    fun patternsCoverAllDisplaysAndEachHasItsOwnTouchTest() {
        val rows = HardwareTestsCard.displays(listOf(display(0), display(11)), null)
        assertEquals(
            listOf(
                InfoAction.IdentifyDisplays, InfoAction.TestPatterns,
                InfoAction.TestTouch(0), InfoAction.TestTouch(11),
            ),
            rows.map { it.action },
        )
        assertEquals("Display 11 (Screen): If this display has touch", rows.last().value)
        val only = HardwareTestsCard.displays(listOf(display(0)), null)
        assertEquals("With one display there is nothing to tell apart", "Finds places that do not respond", only.last().value)
        assertFalse("all displays" in only[1].value)
    }
}
