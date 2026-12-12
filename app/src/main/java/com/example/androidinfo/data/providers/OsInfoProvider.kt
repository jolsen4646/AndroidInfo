package com.example.androidinfo.data.providers

import android.os.Build
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.group
import java.text.DateFormat
import java.util.Date

object OsInfoProvider {
    fun load(): InfoSection = InfoSection(
        id = "os",
        title = "Operating system",
        groups = listOf(
            group("Version") {
                row("Android version") { Build.VERSION.RELEASE }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    row("Display version") { Build.VERSION.RELEASE_OR_PREVIEW_DISPLAY }
                }
                row("API level") { Build.VERSION.SDK_INT }
                row("Codename") { Build.VERSION.CODENAME }
                row("Security patch") { Build.VERSION.SECURITY_PATCH }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    row("Media performance class") {
                        Build.VERSION.MEDIA_PERFORMANCE_CLASS.takeIf { it > 0 } ?: "Not declared"
                    }
                }
            },
            group("Build") {
                row("Build ID") { Build.ID }
                row("Build display") { Build.DISPLAY }
                row("Incremental") { Build.VERSION.INCREMENTAL }
                row("Type") { Build.TYPE }
                row("Tags") { Build.TAGS }
                row("Build date") { DateFormat.getDateTimeInstance().format(Date(Build.TIME)) }
                row("Fingerprint") { Build.FINGERPRINT }
                row("Bootloader") { Build.BOOTLOADER }
                row("Baseband") { Build.getRadioVersion() }
            },
            group("Runtime") {
                row("Kernel") { "${System.getProperty("os.name")} ${System.getProperty("os.version")}" }
                row("Kernel architecture") { System.getProperty("os.arch") }
                row("Runtime") {
                    "${System.getProperty("java.vm.name")} ${System.getProperty("java.vm.version")}"
                }
            },
        ),
    )
}
