package com.example.androidinfo.data

import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.sqrt

object Formatters {
    private val byteUnits = listOf("B", "KB", "MB", "GB", "TB")

    /** Binary units (1 GB = 1024³ B) for memory, matching how RAM is sold: "12 GB" is 12 × 1024³. */
    fun bytes(value: Long): String {
        if (value < 0) return UNAVAILABLE
        var amount = value.toDouble()
        var unit = 0
        while (amount >= 1024 && unit < byteUnits.lastIndex) {
            amount /= 1024
            unit++
        }
        return if (unit == 0) "$value B" else String.format(Locale.US, "%.2f %s", amount, byteUnits[unit])
    }

    private val storageUnits = listOf("B", "kB", "MB", "GB", "TB")

    /**
     * Decimal units (1 GB = 1,000,000,000 B) for storage, matching how drives are sold and how
     * Android Settings reports them: a "128 GB" phone reads 128 GB, not 119.
     */
    fun storageBytes(value: Long): String {
        if (value < 0) return UNAVAILABLE
        var amount = value.toDouble()
        var unit = 0
        while (amount >= 1000 && unit < storageUnits.lastIndex) {
            amount /= 1000
            unit++
        }
        return if (unit == 0) "$value B" else String.format(Locale.US, "%.2f %s", amount, storageUnits[unit])
    }

    fun frequencyKhz(khz: Long): String = when {
        khz >= 1_000_000 -> String.format(Locale.US, "%.2f GHz", khz / 1_000_000.0)
        khz >= 1_000 -> "${(khz / 1000.0).roundToInt()} MHz"
        else -> "$khz kHz"
    }

    fun percent(fraction: Float): String = "${(fraction.coerceIn(0f, 1f) * 100).roundToInt()}%"

    fun duration(millis: Long): String {
        val totalSeconds = millis / 1000
        val days = totalSeconds / 86_400
        val hours = totalSeconds % 86_400 / 3600
        val minutes = totalSeconds % 3600 / 60
        val seconds = totalSeconds % 60
        return buildString {
            if (days > 0) append("${days}d ")
            if (days > 0 || hours > 0) append("${hours}h ")
            append("${minutes}m ${seconds}s")
        }
    }

    fun pixelsToMm(pixels: Int, dpi: Float): Float = if (dpi > 0) pixels / dpi * 25.4f else 0f

    /** Physical size of a panel, e.g. `68.3 × 151.7 mm (6.55" diagonal)`. */
    fun physicalSize(widthPx: Int, heightPx: Int, xdpi: Float, ydpi: Float): String {
        if (xdpi <= 0 || ydpi <= 0) return UNAVAILABLE
        val widthMm = pixelsToMm(widthPx, xdpi)
        val heightMm = pixelsToMm(heightPx, ydpi)
        val diagonalInches = sqrt(widthMm * widthMm + heightMm * heightMm) / 25.4f
        return String.format(Locale.US, "%.1f × %.1f mm (%.2f\" diagonal)", widthMm, heightMm, diagonalInches)
    }

    fun decimal(value: Double, digits: Int = 2): String = String.format(Locale.US, "%.${digits}f", value)

    /** Vendor and product ID as usually written, e.g. "1234:5678". */
    fun usbId(vendorId: Int, productId: Int): String = String.format(Locale.US, "%04x:%04x", vendorId, productId)
}
