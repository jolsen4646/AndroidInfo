package com.example.androidinfo.data.cards

import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.group
import com.example.androidinfo.data.readers.BuildInfo
import com.example.androidinfo.data.readers.SystemSnapshot
import java.text.DateFormat
import java.util.Date

object OsCard {
    fun section(build: BuildInfo, system: SystemSnapshot?): InfoSection = InfoSection(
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
                row("Baseband") { system?.baseband }
            },
            group("Runtime") {
                row("Kernel") { system?.let { "${it.kernelName} ${it.kernelVersion}" } }
                row("Kernel architecture") { system?.architecture }
                row("Runtime") { system?.let { "${it.vmName} ${it.vmVersion}" } }
            },
        ),
    )
}
