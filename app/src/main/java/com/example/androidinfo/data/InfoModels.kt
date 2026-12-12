package com.example.androidinfo.data

/** Shown when Android has no public way for an app to read the value. */
const val NOT_EXPOSED = "Not exposed by Android"

/** Shown when the API exists but returned nothing (or failed) on this device. */
const val UNAVAILABLE = "Unavailable"

enum class InfoAction { SHOW_NFC_ANTENNA }

/**
 * One row. [fraction] (0..1) adds a usage bar under the row; [action] makes the row tappable.
 */
data class InfoItem(
    val label: String,
    val value: String,
    val fraction: Float? = null,
    val action: InfoAction? = null,
)

data class InfoGroup(val title: String?, val items: List<InfoItem>)

data class InfoSection(val id: String, val title: String, val groups: List<InfoGroup>)

/**
 * Collects rows for a group. Every value is computed inside its own guard so that a single
 * failing or missing API degrades to [UNAVAILABLE] instead of blanking the section.
 */
class GroupBuilder {
    val items = mutableListOf<InfoItem>()

    fun row(label: String, fraction: Float? = null, value: () -> Any?) {
        val text = guarded(value)?.toString()?.trim().orEmpty()
        items += InfoItem(label, text.ifEmpty { UNAVAILABLE }, fraction?.coerceIn(0f, 1f))
    }

    /** Adds the row only when the value is present; for optional, device-specific extras. */
    fun rowIfPresent(label: String, value: () -> Any?) {
        val text = guarded(value)?.toString()?.trim().orEmpty()
        if (text.isNotEmpty()) items += InfoItem(label, text)
    }

    fun item(item: InfoItem) {
        items += item
    }
}

inline fun group(title: String? = null, build: GroupBuilder.() -> Unit): InfoGroup =
    InfoGroup(title, GroupBuilder().apply(build).items)

/** Runs [block], returning null on any failure (SecurityException, missing hidden API, ...). */
fun <T> guarded(block: () -> T?): T? = try {
    block()
} catch (_: Throwable) {
    null
}

fun yesNo(value: Boolean): String = if (value) "Yes" else "No"
