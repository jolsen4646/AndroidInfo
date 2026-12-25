package com.example.androidinfo.data.cards

import android.hardware.camera2.CameraMetadata
import com.example.androidinfo.data.Gate
import com.example.androidinfo.data.Gates
import com.example.androidinfo.data.InfoAction
import com.example.androidinfo.data.InfoGroup
import com.example.androidinfo.data.InfoItem
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.PermissionGroup
import com.example.androidinfo.data.group
import com.example.androidinfo.data.readers.CameraSnapshot
import com.example.androidinfo.data.readers.PixelSize
import com.example.androidinfo.data.yesNo
import java.util.Locale
import kotlin.math.sqrt

object CameraCard {
    /** Diagonal of a 35mm film frame, for equivalent focal lengths. */
    private const val FULL_FRAME_DIAGONAL_MM = 43.27f

    fun section(cameras: List<CameraSnapshot>, gates: Gates): InfoSection = InfoSection(
        id = "cameras",
        title = "Cameras",
        groups = cameras.map { cameraGroup(it, gates.of(PermissionGroup.CAMERA)) }.ifEmpty { listOf(group { row("Cameras") { "None reported" } }) },
    )

    private fun cameraGroup(c: CameraSnapshot, access: Gate): InfoGroup {
        val facing = when (c.facing) {
            CameraMetadata.LENS_FACING_FRONT -> "Front"
            CameraMetadata.LENS_FACING_BACK -> "Back"
            CameraMetadata.LENS_FACING_EXTERNAL -> "External"
            else -> "Unknown"
        }
        return group("Camera ${c.id} ($facing)") {
            row("Facing") { facing }
            row("Sensor resolution") { c.pixelArray?.let(::describeSize) }
            row("Max photo size") { c.maxPhoto?.let(::describeSize) }
            row("Max video size") { c.maxVideo?.let { "${it.width} × ${it.height}" } }
            row("Sensor size") {
                if (c.sensorWidthMm == null || c.sensorHeightMm == null) null
                else String.format(Locale.US, "%.2f × %.2f mm", c.sensorWidthMm, c.sensorHeightMm)
            }
            row("Focal length") {
                c.focalLengthsMm?.joinToString(", ") { String.format(Locale.US, "%.2f mm", it) }
            }
            row("35mm equivalent") {
                if (c.sensorWidthMm == null || c.sensorHeightMm == null || c.focalLengthsMm == null) return@row null
                val diagonal = sqrt(c.sensorWidthMm * c.sensorWidthMm + c.sensorHeightMm * c.sensorHeightMm)
                if (diagonal <= 0f) return@row null
                c.focalLengthsMm.joinToString(", ") {
                    String.format(Locale.US, "%.0f mm", it * FULL_FRAME_DIAGONAL_MM / diagonal)
                }
            }
            row("Aperture") { c.apertures?.joinToString(", ") { "f/$it" } }
            row("ISO range") { if (c.isoLow != null && c.isoHigh != null) "${c.isoLow} – ${c.isoHigh}" else null }
            row("Max digital zoom") { c.maxDigitalZoom?.let { String.format(Locale.US, "%.1f×", it) } }
            row("Flash") { c.flash?.let(::yesNo) }
            row("Optical stabilisation") { c.opticalStabilisation?.let(::yesNo) }
            row("Autofocus") { autofocus(c) }
            row("Sensor orientation") { c.sensorOrientation?.let { "$it°" } }
            row("Hardware level") { hardwareLevel(c.hardwareLevel) }
            row("Capabilities") { c.capabilities?.mapNotNull(::capabilityName)?.joinToString(", ") }
            c.physicalCameraIds?.let { ids -> rowIfPresent("Physical cameras") { ids.joinToString(", ") } }
            item(InfoItem("Camera preview", if (access.open) "Shows the live picture" else access.prompt, action = InfoAction.TestCamera(c.id)))
            if (c.flash == true) item(InfoItem("Flashlight test", "Switches this camera's light on and off", action = InfoAction.TestFlashlight(c.id)))
        }
    }

    /**
     * A lens can focus when its minimum focus distance is above zero. Logical multi-cameras
     * often leave that empty, so fall back to the physical lenses behind them, and then to
     * whether any autofocus mode other than "off" is offered.
     */
    private fun autofocus(c: CameraSnapshot): String? {
        c.minFocusDistance?.let { return if (it > 0f) "Yes" else "Fixed focus" }
        val distances = c.physicalMinFocusDistances
        if (distances.isNotEmpty()) {
            val focusing = distances.count { it > 0f }
            return when (focusing) {
                0 -> "Fixed focus"
                distances.size -> "Yes"
                else -> "Yes ($focusing of ${distances.size} lenses)"
            }
        }
        return c.autofocusModes?.let { modes ->
            if (modes.any { it != CameraMetadata.CONTROL_AF_MODE_OFF }) "Yes" else "Fixed focus"
        }
    }

    private fun describeSize(size: PixelSize): String =
        String.format(Locale.US, "%d × %d (%.1f MP)", size.width, size.height, size.area / 1_000_000.0)

    private fun hardwareLevel(level: Int?): String? = when (level) {
        null -> null
        CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_LEGACY -> "Legacy"
        CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_EXTERNAL -> "External"
        CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED -> "Limited"
        CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_FULL -> "Full"
        CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_3 -> "Level 3"
        else -> "Level $level"
    }

    private fun capabilityName(capability: Int): String? = when (capability) {
        CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR -> "Manual sensor"
        CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_POST_PROCESSING -> "Manual post-processing"
        CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_RAW -> "RAW"
        CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_BURST_CAPTURE -> "Burst"
        CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_DEPTH_OUTPUT -> "Depth"
        CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_CONSTRAINED_HIGH_SPEED_VIDEO -> "High-speed video"
        CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_LOGICAL_MULTI_CAMERA -> "Logical multi-camera"
        CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_MONOCHROME -> "Monochrome"
        CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_ULTRA_HIGH_RESOLUTION_SENSOR -> "Ultra-high-resolution sensor"
        else -> null // Backward-compatible and other baseline capabilities are not worth listing.
    }
}
