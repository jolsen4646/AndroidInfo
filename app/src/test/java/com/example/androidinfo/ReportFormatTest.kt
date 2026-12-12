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
                InfoGroup(
                    "Addresses",
                    listOf(
                        InfoItem("IP addresses", "2001:db8::1/64\n192.0.2.1/24"),
                        InfoItem("Network name", "Tap to allow precise location access", action = InfoAction.RequestPermission(PermissionGroup.LOCATION)),
                        InfoItem("Show antenna location", "Tap to show on screen", action = InfoAction.ShowNfcAntenna),
                        InfoItem("Used", "3.0 GB of 8.0 GB", fraction = 0.375f),
                        InfoItem("Odd \"name\"", "back\\slash\ttab"),
                    ),
                ),
                InfoGroup("Empty", emptyList()),
            ),
        ),
    )

    @Test
    fun theReportMatchesTheDocumentedFormat() {
        val expected = """
            {
              "format": "androidinfo-report",
              "formatVersion": 1,
              "title": "AndroidInfo report: Google Pixel 10",
              "generatedAt": "2026-12-12T20:25:03Z",
              "cards": [
                {
                  "id": "basics",
                  "title": "Basics",
                  "groups": [
                    {
                      "title": null,
                      "rows": [
                        {"label": "Device", "value": "Google Pixel 10"}
                      ]
                    }
                  ]
                },
                {
                  "id": "network",
                  "title": "Network",
                  "groups": [
                    {
                      "title": "Addresses",
                      "rows": [
                        {"label": "IP addresses", "value": "2001:db8::1/64\n192.0.2.1/24"},
                        {"label": "Network name", "value": null, "needsPermission": "location"},
                        {"label": "Used", "value": "3.0 GB of 8.0 GB", "fraction": 0.375},
                        {"label": "Odd \"name\"", "value": "back\\slash\ttab"}
                      ]
                    },
                    {
                      "title": "Empty",
                      "rows": []
                    }
                  ]
                }
              ]
            }

        """.trimIndent()
        assertEquals(expected, ReportExporter.toJson(sections, "2026-12-12T20:25:03Z"))
    }

    @Test
    fun anEmptyReportIsStillValid() {
        assertEquals(
            "{\n  \"format\": \"androidinfo-report\",\n  \"formatVersion\": 1,\n  \"title\": \"AndroidInfo report\",\n" +
                "  \"generatedAt\": \"t\",\n  \"cards\": []\n}\n",
            ReportExporter.toJson(emptyList(), "t"),
        )
    }

    @Test
    fun controlCharactersAreEscaped() {
        val json = ReportExporter.toJson(listOf(InfoSection("x", "X", listOf(InfoGroup(null, listOf(InfoItem("a", "b\u0001c")))))), "t")
        assertEquals(true, "\"b\\u0001c\"" in json)
    }
}
