package com.example.androidinfo.data.providers

import android.content.Context
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata
import android.media.MediaRecorder
import android.os.Build
import android.util.Size
import com.example.androidinfo.data.InfoGroup
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.group
import com.example.androidinfo.data.guarded
import com.example.androidinfo.data.yesNo
import java.util.Locale
import kotlin.math.sqrt

/** Camera characteristics. Reading them needs no CAMERA permission. */
object CameraInfoProvider {
    /** Diagonal of a 35mm film frame, for equivalent focal lengths. */
    private const val FULL_FRAME_DIAGONAL_MM = 43.27f

    fun load(context: Context): InfoSection {
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val ids = guarded { manager.cameraIdList.toList() }.orEmpty()
        val groups = ids.mapNotNull { id ->
            guarded { manager.getCameraCharacteristics(id) }?.let { cameraGroup(manager, id, it) }
        }
        return InfoSection(
            id = "cameras",
            title = "Cameras",
            groups = groups.ifEmpty { listOf(group { row("Cameras") { "None reported" } }) },
        )
    }

    private fun cameraGroup(manager: CameraManager, id: String, c: CameraCharacteristics): InfoGroup {
        val facing = when (c.get(CameraCharacteristics.LENS_FACING)) {
            CameraMetadata.LENS_FACING_FRONT -> "Front"
            CameraMetadata.LENS_FACING_BACK -> "Back"
            CameraMetadata.LENS_FACING_EXTERNAL -> "External"
            else -> "Unknown"
        }
        val sensorSize = c.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
        val focalLengths = c.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
        val streams = c.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)

        return group("Camera $id ($facing)") {
            row("Facing") { facing }
            row("Sensor resolution") {
                c.get(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE)?.let(::describeSize)
            }
            row("Max photo size") {
                streams?.getOutputSizes(ImageFormat.JPEG)?.maxByOrNull(::area)?.let(::describeSize)
            }
            row("Max video size") {
                streams?.getOutputSizes(MediaRecorder::class.java)?.maxByOrNull(::area)
                    ?.let { "${it.width} × ${it.height}" }
            }
            row("Sensor size") {
                sensorSize?.let { String.format(Locale.US, "%.2f × %.2f mm", it.width, it.height) }
            }
            row("Focal length") {
                focalLengths?.joinToString(", ") { String.format(Locale.US, "%.2f mm", it) }
            }
            row("35mm equivalent") {
                if (sensorSize == null || focalLengths == null) return@row null
                val diagonal = sqrt(sensorSize.width * sensorSize.width + sensorSize.height * sensorSize.height)
                if (diagonal <= 0f) return@row null
                focalLengths.joinToString(", ") {
                    String.format(Locale.US, "%.0f mm", it * FULL_FRAME_DIAGONAL_MM / diagonal)
                }
            }
            row("Aperture") {
                c.get(CameraCharacteristics.LENS_INFO_AVAILABLE_APERTURES)?.joinToString(", ") { "f/$it" }
            }
            row("ISO range") {
                c.get(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE)?.let { "${it.lower} – ${it.upper}" }
            }
            row("Max digital zoom") {
                c.get(CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM)?.let { String.format(Locale.US, "%.1f×", it) }
            }
            row("Flash") { c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE)?.let(::yesNo) }
            row("Optical stabilisation") {
                c.get(CameraCharacteristics.LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION)?.let { modes ->
                    yesNo(CameraMetadata.LENS_OPTICAL_STABILIZATION_MODE_ON in modes)
                }
            }
            row("Autofocus") { autofocus(manager, c) }
            row("Sensor orientation") { c.get(CameraCharacteristics.SENSOR_ORIENTATION)?.let { "$it°" } }
            row("Hardware level") { hardwareLevel(c.get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL)) }
            row("Capabilities") {
                c.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)
                    ?.toList()?.mapNotNull(::capabilityName)?.joinToString(", ")
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                rowIfPresent("Physical cameras") { c.physicalCameraIds.sorted().joinToString(", ") }
            }
        }
    }

    /**
     * A lens can focus when its minimum focus distance is above zero. Logical multi-cameras
     * often leave that key empty, so fall back to the physical lenses behind them, and then
     * to whether any autofocus mode other than "off" is offered.
     */
    private fun autofocus(manager: CameraManager, c: CameraCharacteristics): String? {
        c.get(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE)?.let {
            return if (it > 0f) "Yes" else "Fixed focus"
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val distances = c.physicalCameraIds.mapNotNull { physicalId ->
                guarded {
                    manager.getCameraCharacteristics(physicalId)
                        .get(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE)
                }
            }
            if (distances.isNotEmpty()) {
                val focusing = distances.count { it > 0f }
                return when (focusing) {
                    0 -> "Fixed focus"
                    distances.size -> "Yes"
                    else -> "Yes ($focusing of ${distances.size} lenses)"
                }
            }
        }
        return c.get(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES)?.let { modes ->
            if (modes.any { it != CameraMetadata.CONTROL_AF_MODE_OFF }) "Yes" else "Fixed focus"
        }
    }

    private fun area(size: Size): Long = size.width.toLong() * size.height

    private fun describeSize(size: Size): String =
        String.format(Locale.US, "%d × %d (%.1f MP)", size.width, size.height, area(size) / 1_000_000.0)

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
