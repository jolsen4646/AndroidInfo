package com.example.androidinfo.data.cards

import com.example.androidinfo.data.Api
import com.example.androidinfo.data.Formatters
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.group
import com.example.androidinfo.data.readers.BuildInfo
import com.example.androidinfo.data.readers.SystemSnapshot

object DeviceCard {
    fun section(build: BuildInfo, system: SystemSnapshot?, uptimeMs: Long?): InfoSection = InfoSection(
        id = "device",
        title = "Device",
        groups = listOf(
            group {
                row("Manufacturer") { build.manufacturer }
                row("Brand") { build.brand }
                row("Model") { build.model }
                row("Device (code name)") { build.device }
                row("Product") { build.product }
                row("Board") { build.board }
                row("Hardware") { build.hardware }
                if (build.apiLevel >= Api.S) {
                    row("SoC manufacturer") { build.socManufacturer ?: "unknown" }
                    row("SoC model") { build.socModel ?: "unknown" }
                    rowIfPresent("SKU") { build.sku }
                }
                row("Form factor") { system?.formFactor }
                row("Supported ABIs") { build.supportedAbis.joinToString(", ") }
                row("Uptime") { uptimeMs?.let(Formatters::duration) }
            },
        ),
    )
}
