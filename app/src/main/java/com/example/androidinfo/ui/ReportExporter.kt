package com.example.androidinfo.ui

import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.androidinfo.data.InfoSection

object ReportExporter {
    fun toText(sections: List<InfoSection>): String = buildString {
        appendLine("AndroidInfo report: ${Build.MANUFACTURER} ${Build.MODEL}")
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
            .putExtra(Intent.EXTRA_SUBJECT, "AndroidInfo report: ${Build.MANUFACTURER} ${Build.MODEL}")
            .putExtra(Intent.EXTRA_TEXT, toText(sections))
        context.startActivity(Intent.createChooser(send, "Share device report"))
    }
}
