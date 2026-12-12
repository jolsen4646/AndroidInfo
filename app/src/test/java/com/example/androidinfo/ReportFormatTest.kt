package com.example.androidinfo

import com.example.androidinfo.data.InfoAction
import com.example.androidinfo.data.InfoGroup
import com.example.androidinfo.data.InfoItem
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.PermissionGroup
import com.example.androidinfo.ui.ReportExporter
import org.junit.Assert.assertEquals
import org.junit.Test

/** Pins the shared report to the format documented in docs/REPORT_FORMAT.md. */
class ReportFormatTest {
    private val sections = listOf(
        InfoSection("basics", "Basics", listOf(InfoGroup(null, listOf(InfoItem("Device", "Google Pixel 10"))))),
        InfoSection(
            "network", "Network",
            listOf(
                InfoGroup(null, listOf(InfoItem("Connection", "Wi-Fi"), InfoItem("Note", ""))),
                InfoGroup(
                    "Addresses",
                    listOf(
                        InfoItem("IP addresses", "2001:db8::1/64\n192.0.2.1/24"),
                        InfoItem("Network name", "Tap to allow precise location access", action = InfoAction.RequestPermission(PermissionGroup.LOCATION)),
                        InfoItem("Show antenna location", "Tap to show on screen", action = InfoAction.ShowNfcAntenna),
                    ),
                ),
            ),
        ),
    )

    @Test
    fun theReportMatchesTheDocumentedFormat() {
        assertEquals(
            """
            AndroidInfo report: Google Pixel 10

            == Basics ==
            Device: Google Pixel 10

            == Network ==
            Connection: Wi-Fi
            Note
            [Addresses]
            IP addresses: 2001:db8::1/64; 192.0.2.1/24

            """.trimIndent(),
            ReportExporter.toText(sections).replace("\r\n", "\n"),
        )
    }

    @Test
    fun withoutADeviceNameTheTitleIsPlain() {
        assertEquals("AndroidInfo report", ReportExporter.toText(emptyList()).trim())
    }
}
