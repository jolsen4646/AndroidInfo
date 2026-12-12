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
import com.example.androidinfo.data.group
import com.example.androidinfo.data.yesNo
import java.util.Locale

object DisplayInfoProvider {
    fun load(context: Context): InfoSection {
        val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        return InfoSection(
            id = "displays",
            title = "Displays",
            groups = displayManager.displays.map(::displayGroup),
        )
    }

    @Suppress("DEPRECATION") // getRealMetrics is the only per-display source of xdpi/ydpi.
    private fun displayGroup(display: Display): InfoGroup {
        val metrics = DisplayMetrics().also(display::getRealMetrics)
        val mode = display.mode
        // Mode dimensions are in the panel's natural orientation; so are xdpi/ydpi.
        val width = mode.physicalWidth
        val height = mode.physicalHeight

        return group("Display ${display.displayId}: ${display.name}") {
            row("Resolution") { "$width × $height px" }
            row("Pixel density") { "${metrics.densityDpi} dpi (${densityBucket(metrics.densityDpi)})" }
            row("Exact density") {
                String.format(Locale.US, "%.1f × %.1f ppi", metrics.xdpi, metrics.ydpi)
            }
            row("Physical size") { Formatters.physicalSize(width, height, metrics.xdpi, metrics.ydpi) }
            row("Density scale") { "${metrics.density}×" }
            row("Refresh rate") { String.format(Locale.US, "%.1f Hz", display.refreshRate) }
            row("Supported modes") {
                display.supportedModes
                    .map { String.format(Locale.US, "%d × %d @ %.1f Hz", it.physicalWidth, it.physicalHeight, it.refreshRate) }
                    .distinct().joinToString("\n")
            }
            row("Rotation") { rotationName(display.rotation) }
            row("State") { stateName(display.state) }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                row("HDR") { hdr(display) }
                row("Wide colour gamut") { yesNo(display.isWideColorGamut) }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                row("Cutout") {
                    val rects = display.cutout?.boundingRects.orEmpty()
                    if (rects.isEmpty()) "None" else rects.joinToString("\n") { "${it.width()} × ${it.height()} px at (${it.left}, ${it.top})" }
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                row("Rounded corners") {
                    val radii = listOf(
                        RoundedCorner.POSITION_TOP_LEFT, RoundedCorner.POSITION_TOP_RIGHT,
                        RoundedCorner.POSITION_BOTTOM_RIGHT, RoundedCorner.POSITION_BOTTOM_LEFT,
                    ).map { display.getRoundedCorner(it)?.radius ?: 0 }
                    if (radii.all { it == 0 }) "None" else "radius ${radii.distinct().joinToString(" / ")} px"
                }
            }
        }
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
