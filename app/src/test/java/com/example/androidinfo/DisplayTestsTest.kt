package com.example.androidinfo

import com.example.androidinfo.data.InfoAction
import com.example.androidinfo.data.cards.DisplayCard
import com.example.androidinfo.data.readers.DisplaySnapshot
import com.example.androidinfo.ui.ReportExporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class DisplayTestsTest {
    private fun display(id: Int) =
        DisplaySnapshot(id, "Screen", 720, 1600, 320, 300f, 300f, 2f, 60f, listOf(), 0, 2, null, null, null, null)

    @Test
    fun everyDisplayHasTestsAndTheReportHasNone() {
        val section = DisplayCard.section(listOf(display(0), display(11)), null)
        val actions = section.groups.flatMap { it.items }.mapNotNull { it.action }
        assertEquals(
            listOf(
                InfoAction.IdentifyDisplays,
            ),
            actions,
        )
        val json = ReportExporter.toJson(listOf(section), "2026-12-24T00:00:00Z")
        assertFalse("All displays" in json)
    }
}
