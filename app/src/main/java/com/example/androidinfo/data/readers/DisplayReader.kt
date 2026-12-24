package com.example.androidinfo.data.readers

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.util.DisplayMetrics
import android.view.Display
import android.view.RoundedCorner
import androidx.annotation.RequiresApi
import com.example.androidinfo.data.UNAVAILABLE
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

    /**
     * A second screen driven by an app (such as a USB customer display) is a virtual display:
     * Android copies its nominal density into xdpi/ydpi, which says nothing about its real size.
     */
    val densityIsNominal: Boolean
        get() = !isDefault && xdpi == densityDpi.toFloat() && ydpi == densityDpi.toFloat()

    /** Pixels are square, so clearly different densities mean the device declares a wrong panel size. */
    val densityIsImplausible: Boolean
        get() = xdpi > 0 && ydpi > 0 && maxOf(xdpi, ydpi) / minOf(xdpi, ydpi) > MAX_DENSITY_RATIO

    private companion object {
        const val MAX_DENSITY_RATIO = 1.15f
    }
}

object DisplayReader {
    fun read(context: Context): List<DisplaySnapshot> {
        val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        return displayManager.displays.map(::readDisplay)
    }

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

}
