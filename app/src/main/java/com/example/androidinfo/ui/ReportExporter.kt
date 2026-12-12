package com.example.androidinfo.ui

import android.content.Context
import android.content.Intent
import com.example.androidinfo.data.InfoSection

object ReportExporter {
    fun toText(sections: List<InfoSection>): String = buildString {
        appendLine(title(sections))
        for (section in sections) {
            appendLine()
            appendLine("== ${section.title} ==")
            for (group in section.groups) {
                group.title?.let { appendLine("[$it]") }
                for (item in group.items) {
                    if (item.action != null) continue // Buttons, not data.
                    val label = item.label.replace('\n', ' ')
                    val value = item.value.replace("\n", "; ")
                    appendLine(if (value.isEmpty()) label else "$label: $value")
                }
            }
        }
    }

    fun share(context: Context, sections: List<InfoSection>) {
        val send = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_SUBJECT, title(sections))
            .putExtra(Intent.EXTRA_TEXT, toText(sections))
        context.startActivity(Intent.createChooser(send, "Share device report"))
    }

    /** Named after the device as the Basics card shows it, so the two always match. */
    private fun title(sections: List<InfoSection>): String {
        val device = sections.firstOrNull { it.id == "basics" }
            ?.groups?.firstOrNull()?.items?.firstOrNull { it.label == "Device" }?.value
        return if (device == null) "AndroidInfo report" else "AndroidInfo report: $device"
    }
}
