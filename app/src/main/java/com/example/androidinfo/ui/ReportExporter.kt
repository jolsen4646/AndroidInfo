package com.example.androidinfo.ui

import android.content.Context
import android.content.Intent
import com.example.androidinfo.data.AppLog
import com.example.androidinfo.data.InfoAction
import com.example.androidinfo.data.InfoGroup
import com.example.androidinfo.data.InfoItem
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.cards.HardwareTestsCard
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * The shared or saved report: every card but the hardware tests, as JSON. The format is documented in docs/REPORT_FORMAT.md and
 * pinned by ReportFormatTest; change all three together, and raise [FORMAT_VERSION] with
 * every change of structure or format. It is the report's own version, independent of the app's.
 */
object ReportExporter {
    const val FORMAT = "androidinfo-report"
    const val FORMAT_VERSION = 1

    /** [generatedAt] is an ISO-8601 UTC time, e.g. 2026-12-12T20:25:03Z. */
    fun toJson(sections: List<InfoSection>, generatedAt: String): String = buildString {
        val cards = sections.filter { it.id != HardwareTestsCard.ID } // Buttons only.
        append("{\n")
        append("  \"format\": ${quote(FORMAT)},\n")
        append("  \"formatVersion\": $FORMAT_VERSION,\n")
        append("  \"title\": ${quote(title(sections))},\n")
        append("  \"generatedAt\": ${quote(generatedAt)},\n")
        append("  \"cards\": [")
        cards.forEachIndexed { cardIndex, section ->
            append(if (cardIndex == 0) "\n" else ",\n")
            append("    {\n")
            append("      \"id\": ${quote(section.id)},\n")
            append("      \"title\": ${quote(section.title)},\n")
            append("      \"groups\": [")
            val groups = section.groups.mapNotNull(::withoutButtons)
            groups.forEachIndexed { groupIndex, group ->
                append(if (groupIndex == 0) "\n" else ",\n")
                append("        {\n")
                append("          \"title\": ${group.title?.let(::quote) ?: "null"},\n")
                append("          \"rows\": [")
                val rows = group.items
                rows.forEachIndexed { rowIndex, item ->
                    append(if (rowIndex == 0) "\n" else ",\n")
                    append("            ").append(row(item))
                }
                append(if (rows.isEmpty()) "]\n" else "\n          ]\n")
                append("        }")
            }
            append(if (groups.isEmpty()) "]\n" else "\n      ]\n")
            append("    }")
        }
        append(if (cards.isEmpty()) "]\n" else "\n  ]\n")
        append("}\n")
    }

    /** Button rows ("Show antenna location") are not data and are left out, as is a group of nothing else. */
    private fun withoutButtons(group: InfoGroup): InfoGroup? {
        val rows = group.items.filter { it.action == null || it.action is InfoAction.RequestPermission }
        return if (rows.isEmpty() && group.items.isNotEmpty()) null else group.copy(items = rows)
    }

    /** The report as of now. */
    fun toJson(sections: List<InfoSection>): String {
        val now = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
            .apply { timeZone = TimeZone.getTimeZone("UTC") }
            .format(Date())
        return toJson(sections, now)
    }

    /** "androidinfo-LANDI-M20-20261224-150230.json", in local time. */
    fun fileName(sections: List<InfoSection>, time: Date = Date()): String {
        val device = device(sections)?.replace(Regex("[^A-Za-z0-9_-]+"), "-")?.trim('-')?.ifEmpty { null }
        return listOfNotNull("androidinfo", device, SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(time))
            .joinToString("-", postfix = ".json")
    }

    fun share(context: Context, sections: List<InfoSection>) {
        val json = toJson(sections)
        AppLog.info("Report shared: ${sections.size} cards, ${json.length} characters")
        // Sent as text so that it can go to any app (mail, chat, notes); the text itself is JSON.
        val send = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_SUBJECT, title(sections))
            .putExtra(Intent.EXTRA_TEXT, json)
        context.startActivity(Intent.createChooser(send, "Share device report"))
    }

    /** One row, on one line. A row still waiting for a permission has no value and says which one. */
    private fun row(item: InfoItem): String = buildString {
        val waitingFor = (item.action as? InfoAction.RequestPermission)?.group
        append("{\"label\": ").append(quote(item.label))
        append(", \"value\": ").append(if (waitingFor == null) quote(item.value) else "null")
        waitingFor?.let { append(", \"needsPermission\": ").append(quote(it.key)) }
        item.fraction?.takeIf { waitingFor == null }?.let { append(", \"fraction\": ").append(String.format(Locale.US, "%.3f", it)) }
        append("}")
    }

    /** A JSON string literal. */
    private fun quote(text: String): String = buildString(text.length + 2) {
        append('"')
        for (c in text) {
            when {
                c == '"' -> append("\\\"")
                c == '\\' -> append("\\\\")
                c == '\n' -> append("\\n")
                c == '\r' -> append("\\r")
                c == '\t' -> append("\\t")
                c < ' ' || c == ' ' || c == ' ' -> append(String.format(Locale.US, "\\u%04x", c.code))
                else -> append(c)
            }
        }
        append('"')
    }

    /** Named after the device as the Basics card shows it, so the two always match. */
    private fun title(sections: List<InfoSection>): String =
        device(sections)?.let { "AndroidInfo report: $it" } ?: "AndroidInfo report"

    private fun device(sections: List<InfoSection>): String? = sections.firstOrNull { it.id == "basics" }
        ?.groups?.firstOrNull()?.items?.firstOrNull { it.label == "Device" }?.value
}
