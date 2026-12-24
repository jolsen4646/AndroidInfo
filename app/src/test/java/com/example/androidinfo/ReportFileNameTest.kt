package com.example.androidinfo

import com.example.androidinfo.data.InfoGroup
import com.example.androidinfo.data.InfoItem
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.ui.ReportExporter
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.Date

class ReportFileNameTest {
    /** In the phone's own time zone, as the file name is. */
    private val time: Date = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 24, 15, 2, 30) }.time

    private fun name(device: String) = ReportExporter.fileName(
        listOf(InfoSection("basics", "Basics", listOf(InfoGroup(null, listOf(InfoItem("Device", device)))))), time,
    )

    @Test
    fun theNameHoldsTheDeviceAndTheLocalTime() {
        assertEquals("androidinfo-LANDI-M20-20261224-150230.json", name("LANDI M20"))
        assertEquals("androidinfo-SUNMI-D3_PRO-20261224-150230.json", name("SUNMI D3_PRO"))
    }

    @Test
    fun charactersThatFilesCannotHoldAreReplaced() {
        assertEquals("androidinfo-A-B-C-20261224-150230.json", name("A/B: \\C?"))
        assertEquals("androidinfo-Ger-t-20261224-150230.json", name("..Gerät.."))
    }

    @Test
    fun aMissingDeviceNameIsLeftOut() {
        assertEquals("androidinfo-20261224-150230.json", ReportExporter.fileName(emptyList(), time))
        assertEquals("androidinfo-20261224-150230.json", name("设备"))
    }
}
