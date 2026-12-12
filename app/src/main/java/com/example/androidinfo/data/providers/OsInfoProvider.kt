package com.example.androidinfo.data.providers

import android.os.Build
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.group
import java.text.DateFormat
import java.util.Date

object OsInfoProvider {
    fun load(build: BuildInfo): InfoSection = InfoSection(
        id = "os",
        title = "Operating system",
        groups = listOf(
            group("Version") {
                row("Android version") { build.androidVersion }
                build.displayVersion?.let { row("Display version") { it } }
                row("API level") { build.apiLevel }
                row("Codename") { build.codename }
                row("Security patch") { build.securityPatch }
                build.mediaPerformanceClass?.let { performanceClass ->
                    row("Media performance class") { performanceClass.takeIf { it > 0 } ?: "Not declared" }
                }
            },
            group("Build") {
                row("Build ID") { build.buildId }
                row("Build display") { build.buildDisplay }
                row("Incremental") { build.incremental }
                row("Type") { build.type }
                row("Tags") { build.tags }
                row("Build date") { DateFormat.getDateTimeInstance().format(Date(build.buildTimeMs)) }
                row("Fingerprint") { build.fingerprint }
                row("Bootloader") { build.bootloader }
                // Not a constant: the radio reports this once it is up, so it is asked each time.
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
