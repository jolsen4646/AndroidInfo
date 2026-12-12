package com.example.androidinfo.data.cards

import android.annotation.SuppressLint
import android.content.pm.PackageManager
import com.example.androidinfo.data.Api
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.group
import com.example.androidinfo.data.readers.BuildInfo
import com.example.androidinfo.data.readers.FeaturesSnapshot
import com.example.androidinfo.data.readers.GpuSnapshot

/** InlinedApi: newer feature names are plain strings, safe to look up on platforms that do not declare them. */
@SuppressLint("InlinedApi")
object GpuCard {
    fun section(gpu: GpuSnapshot, features: FeaturesSnapshot?, build: BuildInfo): InfoSection = InfoSection(
        id = "gpu",
        title = "GPU",
        groups = listOf(
            group {
                row("Vendor") { gpu.vendor }
                row("Renderer") { gpu.renderer }
                row("OpenGL ES version") { gpu.glVersion }
                row("OpenGL extensions") { gpu.extensionCount }
                row("Vulkan") { features?.let { vulkan(it, build) } }
            },
        ),
    )

    private fun vulkan(features: FeaturesSnapshot, build: BuildInfo): String {
        if (build.apiLevel < Api.N) return "Not supported"
        // Packed as VK_MAKE_VERSION: major in bits 22+, minor in 12..21, patch in 0..11.
        val v = features.version(PackageManager.FEATURE_VULKAN_HARDWARE_VERSION) ?: return "Not supported"
        return "${v shr 22}.${(v shr 12) and 0x3ff}.${v and 0xfff}"
    }
}
