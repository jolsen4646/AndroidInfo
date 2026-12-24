package com.example.androidinfo.data.cards

import com.example.androidinfo.data.Formatters
import com.example.androidinfo.data.InfoAction
import com.example.androidinfo.data.InfoGroup
import com.example.androidinfo.data.InfoItem
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.group
import android.content.pm.PackageManager
import android.util.DisplayMetrics
import android.view.Display
import android.view.Surface
import com.example.androidinfo.data.readers.DisplaySnapshot
import com.example.androidinfo.data.readers.FeaturesSnapshot
import java.util.Locale

object DisplayCard {
    fun section(displays: List<DisplaySnapshot>, features: FeaturesSnapshot?): InfoSection = InfoSection(
        id = "displays",
        title = "Displays",
        groups = displays.map { displayGroup(it, features) } + group("All displays") {
            item(InfoItem("Identify displays", "Shows each display's number on it", action = InfoAction.IdentifyDisplays))
        },
    )

    private fun displayGroup(display: DisplaySnapshot, features: FeaturesSnapshot?): InfoGroup =
        group("Display ${display.id}: ${display.name}") {
            row("Resolution") { "${display.widthPx} × ${display.heightPx} px" }
            row("Pixel density") { "${display.densityDpi} dpi (${densityBucket(display.densityDpi)})" }
            row("Exact density") {
                val density = String.format(Locale.US, "%.1f × %.1f ppi", display.xdpi, display.ydpi)
                when {
                    display.densityIsNominal -> "Not reported by this display"
                    display.densityIsImplausible -> "$density (not reliable)"
                    else -> density
                }
            }
            row("Physical size") {
                physicalSize(display) ?: if (display.densityIsNominal) {
                    "Not reported by this display"
                } else {
                    "Not known: the size the device reports does not fit the screen's shape"
                }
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
            item(InfoItem("Test patterns", "Colours, gradients, grid and fine lines", action = InfoAction.TestPatterns(display.id)))
            // Android does not say whether a second display has touch.
            if (!display.isDefault) {
                item(InfoItem("Touch test", "If this display has touch", action = InfoAction.TestTouch(display.id)))
            } else if (features?.has(PackageManager.FEATURE_TOUCHSCREEN) != false) {
                item(InfoItem("Touch test", "Finds places that do not respond", action = InfoAction.TestTouch(display.id)))
            }
        }

    /** Null when the reported density cannot be used. Shared with the summary card, so the two agree. */
    fun physicalSize(display: DisplaySnapshot): String? =
        if (display.densityIsNominal || display.densityIsImplausible) null
        else Formatters.physicalSize(display.widthPx, display.heightPx, display.xdpi, display.ydpi)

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
