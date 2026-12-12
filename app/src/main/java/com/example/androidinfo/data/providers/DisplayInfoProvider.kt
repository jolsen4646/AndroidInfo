package com.example.androidinfo.data.providers

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.util.DisplayMetrics
import android.view.Display
import android.view.RoundedCorner
import android.view.Surface
import androidx.annotation.RequiresApi
import com.example.androidinfo.data.Formatters
import com.example.androidinfo.data.InfoGroup
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.UNAVAILABLE
import com.example.androidinfo.data.group
import com.example.androidinfo.data.guarded
import com.example.androidinfo.data.yesNo
import java.util.Locale

/**
 * One reading of a display. Pixel dimensions and xdpi/ydpi are in the panel's natural
 * orientation. Fields that need a newer Android version are null on older ones.
 */
data class DisplaySnapshot(
    val id: Int,
    val name: String,
    val widthPx: Int,
    val heightPx: Int,
    val densityDpi: Int,
    val xdpi: Float,
    val ydpi: Float,
    val densityScale: Float,
    val refreshRate: Float,
    val supportedModes: List<String>,
    val rotation: Int,
    val state: Int,
    val hdr: String?,
    val wideColorGamut: String?,
    val cutout: String?,
    val roundedCorners: String?,
) {
    /** The built-in screen. */
    val isDefault: Boolean get() = id == Display.DEFAULT_DISPLAY
}

object DisplayInfoProvider {
    fun read(context: Context): List<DisplaySnapshot> {
        val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        return displayManager.displays.map(::readDisplay)
    }

    fun section(displays: List<DisplaySnapshot>): InfoSection = InfoSection(
        id = "displays",
        title = "Displays",
        groups = displays.map(::displayGroup),
    )

    @Suppress("DEPRECATION") // getRealMetrics is the only per-display source of xdpi/ydpi.
    private fun readDisplay(display: Display): DisplaySnapshot {
        val metrics = DisplayMetrics().also(display::getRealMetrics)
        val mode = display.mode
        return DisplaySnapshot(
            id = display.displayId,
            name = display.name,
            // Mode dimensions are in the panel's natural orientation; so are xdpi/ydpi.
            widthPx = mode.physicalWidth,
            heightPx = mode.physicalHeight,
            densityDpi = metrics.densityDpi,
            xdpi = metrics.xdpi,
            ydpi = metrics.ydpi,
            densityScale = metrics.density,
            refreshRate = display.refreshRate,
            supportedModes = guarded {
                display.supportedModes
                    .map { String.format(Locale.US, "%d × %d @ %.1f Hz", it.physicalWidth, it.physicalHeight, it.refreshRate) }
                    .distinct()
            }.orEmpty(),
            rotation = display.rotation,
            state = display.state,
            hdr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) guarded { hdr(display) } ?: UNAVAILABLE else null,
            wideColorGamut = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                guarded { yesNo(display.isWideColorGamut) } ?: UNAVAILABLE
            } else {
                null
            },
            cutout = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) guarded { cutout(display) } ?: UNAVAILABLE else null,
            roundedCorners = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                guarded { roundedCorners(display) } ?: UNAVAILABLE
            } else {
                null
            },
        )
    }

    private fun displayGroup(display: DisplaySnapshot): InfoGroup =
        group("Display ${display.id}: ${display.name}") {
            row("Resolution") { "${display.widthPx} × ${display.heightPx} px" }
            row("Pixel density") { "${display.densityDpi} dpi (${densityBucket(display.densityDpi)})" }
            row("Exact density") { String.format(Locale.US, "%.1f × %.1f ppi", display.xdpi, display.ydpi) }
            row("Physical size") {
                Formatters.physicalSize(display.widthPx, display.heightPx, display.xdpi, display.ydpi)
            }
            row("Density scale") { "${display.densityScale}×" }
            row("Refresh rate") { String.format(Locale.US, "%.1f Hz", display.refreshRate) }
            row("Supported modes") { display.supportedModes.joinToString("\n") }
            row("Rotation") { rotationName(display.rotation) }
            row("State") { stateName(display.state) }
            display.hdr?.let { row("HDR") { it } }
            display.wideColorGamut?.let { row("Wide colour gamut") { it } }
            display.cutout?.let { row("Cutout") { it } }
            display.roundedCorners?.let { row("Rounded corners") { it } }
        }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun cutout(display: Display): String {
        val rects = display.cutout?.boundingRects.orEmpty()
        return if (rects.isEmpty()) {
            "None"
        } else {
            rects.joinToString("\n") { "${it.width()} × ${it.height()} px at (${it.left}, ${it.top})" }
        }
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun roundedCorners(display: Display): String {
        val radii = listOf(
            RoundedCorner.POSITION_TOP_LEFT, RoundedCorner.POSITION_TOP_RIGHT,
            RoundedCorner.POSITION_BOTTOM_RIGHT, RoundedCorner.POSITION_BOTTOM_LEFT,
        ).map { display.getRoundedCorner(it)?.radius ?: 0 }
        return if (radii.all { it == 0 }) "None" else "radius ${radii.distinct().joinToString(" / ")} px"
    }

    @RequiresApi(Build.VERSION_CODES.O)
    @Suppress("DEPRECATION") // Per-mode HDR types need API 34; the display-level list covers all.
    private fun hdr(display: Display): String {
        val types = display.hdrCapabilities?.supportedHdrTypes?.map {
            when (it) {
                Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION -> "Dolby Vision"
                Display.HdrCapabilities.HDR_TYPE_HDR10 -> "HDR10"
                Display.HdrCapabilities.HDR_TYPE_HLG -> "HLG"
                Display.HdrCapabilities.HDR_TYPE_HDR10_PLUS -> "HDR10+"
                else -> "Type $it"
            }
        }.orEmpty()
        return if (types.isEmpty()) "Not supported" else types.joinToString(", ")
    }

    private fun densityBucket(dpi: Int): String = when {
        dpi <= DisplayMetrics.DENSITY_LOW -> "ldpi"
        dpi <= DisplayMetrics.DENSITY_MEDIUM -> "mdpi"
        dpi <= DisplayMetrics.DENSITY_HIGH -> "hdpi"
        dpi <= DisplayMetrics.DENSITY_XHIGH -> "xhdpi"
        dpi <= DisplayMetrics.DENSITY_XXHIGH -> "xxhdpi"
        else -> "xxxhdpi"
    }

    private fun rotationName(rotation: Int): String = when (rotation) {
        Surface.ROTATION_0 -> "0°"
        Surface.ROTATION_90 -> "90°"
        Surface.ROTATION_180 -> "180°"
        Surface.ROTATION_270 -> "270°"
        else -> "Unknown"
    }

    private fun stateName(state: Int): String = when (state) {
        Display.STATE_ON -> "On"
        Display.STATE_OFF -> "Off"
        Display.STATE_DOZE, Display.STATE_DOZE_SUSPEND -> "Doze"
        Display.STATE_VR -> "VR"
        else -> "Unknown"
    }
}
