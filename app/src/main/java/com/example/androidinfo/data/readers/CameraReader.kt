package com.example.androidinfo.data.readers

import android.content.Context
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata
import android.media.MediaRecorder
import android.os.Build
import android.util.Size
import com.example.androidinfo.data.guarded

data class PixelSize(val width: Int, val height: Int) {
    val area: Long get() = width.toLong() * height
}

/** One camera's characteristics as raw values. Null means the camera did not report it. */
data class CameraSnapshot(
    val id: String,
    val facing: Int?,
    val pixelArray: PixelSize?,
    val maxPhoto: PixelSize?,
    val maxVideo: PixelSize?,
    val sensorWidthMm: Float?,
    val sensorHeightMm: Float?,
    val focalLengthsMm: List<Float>?,
    val apertures: List<Float>?,
    val isoLow: Int?,
    val isoHigh: Int?,
    val maxDigitalZoom: Float?,
    val flash: Boolean?,
    val opticalStabilisation: Boolean?,
    /** Dioptres; above zero means the lens can focus. Often empty on logical multi-cameras. */
    val minFocusDistance: Float?,
    /** The same value for each physical lens behind a logical camera. */
    val physicalMinFocusDistances: List<Float>,
    val autofocusModes: List<Int>?,
    val sensorOrientation: Int?,
    val hardwareLevel: Int?,
    val capabilities: List<Int>?,
    /** Null before API 28, where physical cameras are not listed. */
    val physicalCameraIds: List<String>?,
)

/** Camera characteristics. Reading them needs no CAMERA permission. */
object CameraReader {
    fun read(context: Context): List<CameraSnapshot> {
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val ids = guarded { manager.cameraIdList.toList() }.orEmpty()
        return ids.mapNotNull { id ->
            guarded { manager.getCameraCharacteristics(id) }?.let { camera(manager, id, it) }
        }
    }

    private fun camera(manager: CameraManager, id: String, c: CameraCharacteristics): CameraSnapshot {
        val streams = guarded { c.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP) }
        val sensorSize = guarded { c.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE) }
        val iso = guarded { c.get(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE) }
        val physicalIds = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            guarded { c.physicalCameraIds.sorted() }.orEmpty()
        } else {
            null
        }
        return CameraSnapshot(
            id = id,
            facing = guarded { c.get(CameraCharacteristics.LENS_FACING) },
            pixelArray = guarded { c.get(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE) }?.let(::pixels),
            maxPhoto = guarded { streams?.getOutputSizes(ImageFormat.JPEG)?.maxByOrNull(::area) }?.let(::pixels),
            maxVideo = guarded { streams?.getOutputSizes(MediaRecorder::class.java)?.maxByOrNull(::area) }?.let(::pixels),
            sensorWidthMm = sensorSize?.width,
            sensorHeightMm = sensorSize?.height,
            focalLengthsMm = guarded { c.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.toList() },
            apertures = guarded { c.get(CameraCharacteristics.LENS_INFO_AVAILABLE_APERTURES)?.toList() },
            isoLow = iso?.lower,
            isoHigh = iso?.upper,
            maxDigitalZoom = guarded { c.get(CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM) },
            flash = guarded { c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) },
            opticalStabilisation = guarded {
                c.get(CameraCharacteristics.LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION)
                    ?.let { CameraMetadata.LENS_OPTICAL_STABILIZATION_MODE_ON in it }
            },
            minFocusDistance = guarded { c.get(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE) },
            physicalMinFocusDistances = physicalIds.orEmpty().mapNotNull { physicalId ->
                guarded {
                    manager.getCameraCharacteristics(physicalId)
                        .get(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE)
                }
            },
            autofocusModes = guarded { c.get(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES)?.toList() },
            sensorOrientation = guarded { c.get(CameraCharacteristics.SENSOR_ORIENTATION) },
            hardwareLevel = guarded { c.get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL) },
            capabilities = guarded { c.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)?.toList() },
            physicalCameraIds = physicalIds,
        )
    }

    private fun area(size: Size): Long = size.width.toLong() * size.height

    private fun pixels(size: Size): PixelSize = PixelSize(size.width, size.height)
}
