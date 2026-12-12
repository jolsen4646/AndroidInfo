package com.example.androidinfo.data.readers

import android.app.ActivityManager
import android.content.Context
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.GLES20
import com.example.androidinfo.data.guarded

data class GpuSnapshot(
    val vendor: String?,
    val renderer: String?,
    /** Version string from the driver, or failing that the version the system declares. */
    val glVersion: String?,
    val extensionCount: Int?,
)

object GpuReader {
    private data class GlStrings(val vendor: String?, val renderer: String?, val version: String?, val extensions: Int)

    /** The GPU cannot change at runtime, and creating a GL context is not free. */
    private val glStrings: GlStrings? by lazy { queryGl(3) ?: queryGl(2) }

    fun read(context: Context): GpuSnapshot {
        val gl = glStrings
        return GpuSnapshot(
            vendor = gl?.vendor,
            renderer = gl?.renderer,
            glVersion = gl?.version ?: guarded {
                (context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).deviceConfigurationInfo.glEsVersion
            },
            extensionCount = gl?.extensions,
        )
    }

    /** Reads the driver strings from a throwaway off-screen context; null if EGL setup fails. */
    private fun queryGl(clientVersion: Int): GlStrings? {
        val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        if (display == EGL14.EGL_NO_DISPLAY) return null
        val version = IntArray(2)
        if (!EGL14.eglInitialize(display, version, 0, version, 1)) return null

        var context = EGL14.EGL_NO_CONTEXT
        var surface = EGL14.EGL_NO_SURFACE
        try {
            // EGL_OPENGL_ES3_BIT_KHR (0x40) is the same value as EGLExt.EGL_OPENGL_ES3_BIT_KHR.
            val renderable = if (clientVersion >= 3) 0x40 else EGL14.EGL_OPENGL_ES2_BIT
            val configs = arrayOfNulls<EGLConfig>(1)
            val count = IntArray(1)
            val configAttributes = intArrayOf(
                EGL14.EGL_RENDERABLE_TYPE, renderable,
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
                EGL14.EGL_NONE,
            )
            if (!EGL14.eglChooseConfig(display, configAttributes, 0, configs, 0, 1, count, 0) || count[0] == 0) {
                return null
            }
            context = EGL14.eglCreateContext(
                display, configs[0], EGL14.EGL_NO_CONTEXT,
                intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, clientVersion, EGL14.EGL_NONE), 0,
            )
            if (context == null || context == EGL14.EGL_NO_CONTEXT) return null
            surface = EGL14.eglCreatePbufferSurface(
                display, configs[0],
                intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE), 0,
            )
            if (surface == null || surface == EGL14.EGL_NO_SURFACE) return null
            if (!EGL14.eglMakeCurrent(display, surface, surface, context)) return null

            return GlStrings(
                vendor = GLES20.glGetString(GLES20.GL_VENDOR),
                renderer = GLES20.glGetString(GLES20.GL_RENDERER),
                version = GLES20.glGetString(GLES20.GL_VERSION),
                extensions = GLES20.glGetString(GLES20.GL_EXTENSIONS).orEmpty().split(' ').count { it.isNotBlank() },
            )
        } catch (_: Throwable) {
            return null
        } finally {
            EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            if (surface != null && surface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, surface)
            if (context != null && context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context)
        }
    }
}
