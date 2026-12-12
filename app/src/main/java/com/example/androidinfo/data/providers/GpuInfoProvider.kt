package com.example.androidinfo.data.providers

import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.GLES20
import android.os.Build
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.group

object GpuInfoProvider {
    private data class GlStrings(val vendor: String?, val renderer: String?, val version: String?, val extensions: Int)

    /** The GPU cannot change at runtime, and creating a GL context is not free. */
    private val glStrings: GlStrings? by lazy { queryGl(3) ?: queryGl(2) }

    fun load(context: Context): InfoSection {
        val gl = glStrings
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        return InfoSection(
            id = "gpu",
            title = "GPU",
            groups = listOf(
                group {
                    row("Vendor") { gl?.vendor }
                    row("Renderer") { gl?.renderer }
                    row("OpenGL ES version") { gl?.version ?: activityManager.deviceConfigurationInfo.glEsVersion }
                    row("OpenGL extensions") { gl?.extensions }
                    row("Vulkan") { vulkan(context) }
                },
            ),
        )
    }

    private fun vulkan(context: Context): String {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return "Not supported"
        val feature = context.packageManager.systemAvailableFeatures
            .firstOrNull { it.name == PackageManager.FEATURE_VULKAN_HARDWARE_VERSION }
            ?: return "Not supported"
        // Packed as VK_MAKE_VERSION: major in bits 22+, minor in 12..21, patch in 0..11.
        val v = feature.version
        return "${v shr 22}.${(v shr 12) and 0x3ff}.${v and 0xfff}"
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
