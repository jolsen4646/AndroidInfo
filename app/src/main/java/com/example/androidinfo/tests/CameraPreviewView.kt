package com.example.androidinfo.tests

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.os.Handler
import android.os.Looper
import android.util.Size
import android.view.Surface
import android.view.TextureView
import com.example.androidinfo.data.AppLog
import com.example.androidinfo.data.guarded

/**
 * The live picture of one camera. Nothing is kept or taken as a photo. The camera is open only while
 * this is on screen. [onState] is given what to tell the user, or null once the picture is moving.
 */
@SuppressLint("ViewConstructor")
class CameraPreviewView(context: Context, private val cameraId: String, private val onState: (String?) -> Unit) :
    TextureView(context), TextureView.SurfaceTextureListener {

    private val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    private val handler = Handler(Looper.getMainLooper())
    private var camera: CameraDevice? = null
    private var target: Surface? = null
    private var size: Size? = null
    private var sensorOrientation = 0
    private var moving = false
    private var closed = false

    init {
        keepScreenOn = true
        surfaceTextureListener = this
    }

    override fun onSurfaceTextureAvailable(texture: SurfaceTexture, width: Int, height: Int) = open(texture)

    override fun onSurfaceTextureSizeChanged(texture: SurfaceTexture, width: Int, height: Int) = turnUpright()

    override fun onSurfaceTextureUpdated(texture: SurfaceTexture) {
        if (moving) return
        moving = true
        AppLog.info("Camera test: picture received")
        onState(null)
    }

    override fun onSurfaceTextureDestroyed(texture: SurfaceTexture): Boolean {
        close()
        return true
    }

    @SuppressLint("MissingPermission") // The test opens only once the camera is allowed; a refusal is caught.
    private fun open(texture: SurfaceTexture) {
        try {
            val characteristics = manager.getCameraCharacteristics(cameraId)
            val sizes = characteristics[CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP]?.getOutputSizes(SurfaceTexture::class.java)
            val chosen = PreviewFit.chooseSize(sizes.orEmpty().toList()) { it.width * it.height } ?: return fail("This camera offers no live picture.")
            size = chosen
            sensorOrientation = characteristics[CameraCharacteristics.SENSOR_ORIENTATION] ?: 0
            texture.setDefaultBufferSize(chosen.width, chosen.height)
            turnUpright()
            val surface = Surface(texture).also { target = it }
            val focuses = CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE in
                (characteristics[CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES] ?: IntArray(0))
            manager.openCamera(cameraId, Opened(surface, focuses), handler)
        } catch (e: CameraAccessException) {
            fail(if (e.reason == CameraAccessException.CAMERA_DISABLED) BLOCKED else DID_NOT_START, "reason ${e.reason}")
        } catch (e: Exception) {
            fail(DID_NOT_START, e.javaClass.simpleName)
        }
    }

    private inner class Opened(private val surface: Surface, private val focuses: Boolean) : CameraDevice.StateCallback() {
        override fun onOpened(device: CameraDevice) {
            if (closed) return device.close()
            camera = device
            try {
                @Suppress("DEPRECATION") // The replacement needs API 28.
                device.createCaptureSession(listOf(surface), Started(device), handler)
            } catch (e: Exception) {
                fail(DID_NOT_START, e.javaClass.simpleName)
            }
        }

        private inner class Started(private val device: CameraDevice) : CameraCaptureSession.StateCallback() {
            override fun onConfigured(session: CameraCaptureSession) {
                if (closed) return
                try {
                    val request = device.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW)
                    request.addTarget(surface)
                    if (focuses) request[CaptureRequest.CONTROL_AF_MODE] = CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE
                    session.setRepeatingRequest(request.build(), null, handler)
                } catch (e: Exception) {
                    fail(DID_NOT_START, e.javaClass.simpleName)
                }
            }

            override fun onConfigureFailed(session: CameraCaptureSession) = fail(DID_NOT_START, "session refused")
        }

        override fun onDisconnected(device: CameraDevice) {
            device.close()
            fail("Another app has taken the camera.", "disconnected")
        }

        override fun onError(device: CameraDevice, error: Int) {
            device.close()
            fail(
                when (error) {
                    ERROR_CAMERA_IN_USE, ERROR_MAX_CAMERAS_IN_USE -> "Another app is using the camera."
                    ERROR_CAMERA_DISABLED -> BLOCKED
                    else -> DID_NOT_START
                },
                "error $error",
            )
        }
    }

    private fun turnUpright() {
        val picture = size ?: return
        if (width == 0 || height == 0) return
        val fit = PreviewFit.of(width, height, picture.width, picture.height, sensorOrientation, display?.rotation ?: Surface.ROTATION_0)
        setTransform(
            Matrix().apply {
                setScale(fit.scaleX, fit.scaleY, width / 2f, height / 2f)
                postRotate(fit.degrees, width / 2f, height / 2f)
            },
        )
    }

    private fun fail(message: String, reason: String = "no sizes") {
        if (closed) return
        AppLog.info("Camera test: failed, $reason")
        onState(message)
    }

    /** Safe to call more than once. */
    fun close() {
        if (closed) return
        closed = true
        guarded { camera?.close() }
        camera = null
        target?.release()
        AppLog.info("Camera test: closed")
    }

    private companion object {
        const val DID_NOT_START = "The camera did not start."
        const val BLOCKED = "The camera is blocked on this device."
    }
}
