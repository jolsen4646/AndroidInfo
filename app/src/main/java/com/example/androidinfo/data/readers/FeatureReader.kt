package com.example.androidinfo.data.readers

import android.content.Context
import android.os.Build

/**
 * Every system feature the device declares, read once. Cards ask this instead of the
 * package manager, so "does the device have X" has a single answer everywhere.
 */
data class FeaturesSnapshot(
    /** Feature name to declared version (0 when unversioned, or before API 24). */
    val versions: Map<String, Int>,
) {
    fun has(name: String): Boolean = name in versions
    fun version(name: String): Int? = versions[name]
    val sortedNames: List<String> get() = versions.keys.sorted()
}

object FeatureReader {
    fun read(context: Context): FeaturesSnapshot {
        val versioned = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N
        // The entry with a null name carries the OpenGL ES version; see GpuReader.
        return FeaturesSnapshot(
            context.packageManager.systemAvailableFeatures
                .filter { it.name != null }
                .associate { it.name to if (versioned) it.version else 0 },
        )
    }
}
