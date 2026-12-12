package com.example.androidinfo.data.cards

import com.example.androidinfo.data.Api
import com.example.androidinfo.data.InfoItem
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.group
import com.example.androidinfo.data.readers.BuildInfo
import com.example.androidinfo.data.readers.PackageVersion
import com.example.androidinfo.data.readers.PlatformSnapshot

object PlatformCard {
    fun section(platform: PlatformSnapshot, build: BuildInfo): InfoSection = InfoSection(
        id = "platform",
        title = "Platform components",
        groups = listOfNotNull(
            group {
                row("Google Play services") { platform.playServices?.let(::describe) ?: "Not installed" }
                if (build.apiLevel >= Api.O) {
                    row("WebView") {
                        platform.webView?.let { "${describe(it)}\n${it.packageName}" } ?: "None installed"
                    }
                }
            },
            if (build.apiLevel >= Api.R) {
                group("SDK extensions") {
                    val extensions = platform.sdkExtensions
                    if (extensions.isNullOrEmpty()) row("SDK extensions") { extensions?.let { "None reported" } }
                    extensions?.forEach { (level, version) -> row(extensionName(level)) { "Version $version" } }
                }
            } else {
                null
            },
            if (build.apiLevel >= Api.Q) {
                group("System modules (${platform.modules?.size ?: 0})") {
                    val modules = platform.modules
                    if (modules.isNullOrEmpty()) row("System modules") { modules?.let { "None reported" } }
                    modules?.forEach { item(InfoItem(it.name, listOfNotNull(it.versionName, it.packageName).joinToString("\n"))) }
                }
            } else {
                null
            },
            group("Shared libraries (${platform.sharedLibraries.size})") {
                if (platform.sharedLibraries.isEmpty()) row("Shared libraries") { "None reported" }
                for (library in platform.sharedLibraries) item(InfoItem(library, ""))
            },
        ),
    )

    private fun describe(version: PackageVersion): String =
        version.versionName ?: version.versionCode?.toString() ?: "Installed"

    /** Extensions are keyed by the Android release whose APIs they extend. */
    private fun extensionName(level: Int): String = when (level) {
        30 -> "Android 11 (R) extensions"
        31 -> "Android 12 (S) extensions"
        33 -> "Android 13 (T) extensions"
        34 -> "Android 14 (U) extensions"
        35 -> "Android 15 (V) extensions"
        36 -> "Android 16 (B) extensions"
        1_000_000 -> "Ad services extensions"
        else -> "API $level extensions"
    }
}
