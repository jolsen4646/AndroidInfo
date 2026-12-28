package com.example.androidinfo.tests

import android.content.Context
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraManager
import com.example.androidinfo.data.AppLog

/** Whether the light is on, and why the last switching failed, if it did. */
data class FlashlightState(val on: Boolean = false, val problem: String? = null)

/** Switches a camera's light on and off, which needs no camera permission. */
class Flashlight(context: Context, private val cameraId: String) {
    private val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager

    /** Null when it worked, otherwise why not, in words for the user. */
    fun switch(on: Boolean): String? = try {
        manager.setTorchMode(cameraId, on)
        AppLog.info("Flashlight test: switched ${if (on) "on" else "off"}")
        null
    } catch (e: CameraAccessException) {
        AppLog.info("Flashlight test: failed, reason ${e.reason}")
        when (e.reason) {
            CameraAccessException.CAMERA_IN_USE, CameraAccessException.MAX_CAMERAS_IN_USE -> "Another app is using the camera."
            CameraAccessException.CAMERA_DISABLED -> "The camera is blocked on this device."
            else -> "The light did not respond."
        }
    } catch (e: Exception) {
        AppLog.info("Flashlight test: failed, ${e.javaClass.simpleName}")
        "The light did not respond."
    }
}
