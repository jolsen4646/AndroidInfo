package com.example.androidinfo.data.readers

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.ext.SdkExtensions
import android.webkit.WebView
import com.example.androidinfo.data.guarded

data class PackageVersion(val packageName: String, val versionName: String?, val versionCode: Long?)

data class ModuleSnapshot(val name: String, val packageName: String, val versionName: String?)

/** Parts of the platform that update separately from the Android version. */
data class PlatformSnapshot(
    /** Android API level (30 = R, 31 = S, ...) to its SDK extension version; null before API 30. */
    val sdkExtensions: Map<Int, Int>?,
    /** Updatable system (Mainline) modules; null before API 29. */
    val modules: List<ModuleSnapshot>?,
    val sharedLibraries: List<String>,
    /** Null before API 26, or when no WebView is installed. */
    val webView: PackageVersion?,
    /** Null when Google Play services is not installed. */
    val playServices: PackageVersion?,
)

@SuppressLint("WebViewApiAvailability") // The framework call is enough here, and is gated to API 26.
object PlatformReader {
    private const val PLAY_SERVICES = "com.google.android.gms"

    /** Modules and libraries only change with a system update, and are slow to list, so read once. */
    private var modules: List<ModuleSnapshot>? = null
    private var sharedLibraries: List<String>? = null

    @Synchronized
    fun read(context: Context): PlatformSnapshot {
        val packages = context.packageManager
        if (modules == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) modules = guarded { modules(packages) }
        if (sharedLibraries == null) sharedLibraries = guarded { packages.systemSharedLibraryNames?.filterNotNull()?.sorted() }
        return PlatformSnapshot(
            sdkExtensions = when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> guarded { SdkExtensions.getAllExtensionVersions().toSortedMap() }
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> guarded {
                    mapOf(Build.VERSION_CODES.R to SdkExtensions.getExtensionVersion(Build.VERSION_CODES.R))
                }
                else -> null
            },
            modules = modules,
            sharedLibraries = sharedLibraries.orEmpty(),
            webView = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) guarded { WebView.getCurrentWebViewPackage() }?.let(::version) else null,
            playServices = guarded { packages.getPackageInfo(PLAY_SERVICES, 0) }?.let(::version),
        )
    }

    private fun modules(packages: PackageManager): List<ModuleSnapshot> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return emptyList()
        return packages.getInstalledModules(0).mapNotNull { module ->
            val packageName = module.packageName ?: return@mapNotNull null
            // A module is an APEX or an APK; only one of the two lookups finds it.
            val info = guarded { packages.getPackageInfo(packageName, PackageManager.MATCH_APEX) }
                ?: guarded { packages.getPackageInfo(packageName, 0) }
            ModuleSnapshot(module.name?.toString() ?: packageName, packageName, info?.versionName)
        }.sortedBy { it.name.lowercase() }
    }

    private fun version(info: PackageInfo): PackageVersion {
        @Suppress("DEPRECATION") // versionCode is the only form before API 28.
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode else info.versionCode.toLong()
        return PackageVersion(info.packageName, info.versionName, code)
    }
}
