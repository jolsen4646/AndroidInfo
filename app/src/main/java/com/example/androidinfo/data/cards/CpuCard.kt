package com.example.androidinfo.data.cards

import com.example.androidinfo.data.Formatters
import com.example.androidinfo.data.InfoGroup
import com.example.androidinfo.data.InfoItem
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.UNAVAILABLE
import com.example.androidinfo.data.group
import com.example.androidinfo.data.readers.CoreState
import com.example.androidinfo.data.readers.CpuSnapshot
import com.example.androidinfo.data.readers.SystemSnapshot

object CpuCard {
    fun section(cpu: CpuSnapshot, system: SystemSnapshot?): InfoSection = InfoSection(
        id = "cpu",
        title = "CPU",
        groups = listOf(identityGroup(cpu, system), loadGroup(cpu), coresGroup(cpu)),
    )

    private fun identityGroup(cpu: CpuSnapshot, system: SystemSnapshot?): InfoGroup = group {
        val cores = cpu.cores
        val parsed = cpu.parsed
        val coreCount = cpu.coreCount
        row("Make") { cpu.make }
        row("Model") { cpu.model }
        row("Core types") {
            parsed.cores.mapNotNull { it.name }
                .groupingBy { it }.eachCount()
                .map { (name, count) -> "$count × $name" }
                .joinToString("\n")
        }
        row("Cores") {
            val online = cores.count { it.online }
            if (online == coreCount) "$coreCount" else "$coreCount ($online online)"
        }
        row("Clusters") { clusters(cores) }
        row("Architecture") { system?.architecture }
        row("ABIs") { cpu.abis.joinToString(", ") }
        row("64-bit") { if (cpu.supports64Bit) "Yes" else "No" }
        row("Governor") { cores.mapNotNull { it.governor }.distinct().joinToString(", ") }
        row("Features") { parsed.features.joinToString(" ") }
    }

    /** Groups cores that share a maximum frequency, fastest first (prime / big / little). */
    private fun clusters(cores: List<CoreState>): String? {
        val byMax = cores.filter { it.maxKhz != null }.groupBy { it.maxKhz!! }
        if (byMax.isEmpty()) return null
        return byMax.toSortedMap(compareByDescending { it })
            .map { (max, members) -> "${members.size} × up to ${Formatters.frequencyKhz(max)}" }
            .joinToString("\n")
    }

    private fun loadGroup(cpu: CpuSnapshot): InfoGroup = group("Current load") {
        val cores = cpu.cores
        val measured = cpu.measuredLoad
        val estimates = cores.mapNotNull { it.loadFraction }
        when {
            measured != null -> item(
                InfoItem("Utilisation", "${Formatters.percent(measured)} (measured)", measured),
            )
            estimates.isNotEmpty() -> {
                val average = estimates.average().toFloat()
                item(
                    InfoItem(
                        "Load",
                        "${Formatters.percent(average)} (frequency-based estimate)",
                        average,
                    ),
                )
            }
            else -> item(
                InfoItem(
                    "Load",
                    "$UNAVAILABLE — this device blocks both /proc/stat and the cpufreq nodes",
                ),
            )
        }
    }

    private fun coresGroup(cpu: CpuSnapshot): InfoGroup = group("Per core") {
        val cores = cpu.cores
        val parsed = cpu.parsed
        for (core in cores) {
            val name = parsed.cores.firstOrNull { it.index == core.index }?.name
            val label = if (name != null) "CPU ${core.index}\n$name" else "CPU ${core.index}"
            val value = when {
                !core.online -> "Offline"
                core.currentKhz != null && core.maxKhz != null ->
                    "${Formatters.frequencyKhz(core.currentKhz)} of ${Formatters.frequencyKhz(core.maxKhz)}"
                core.currentKhz != null -> Formatters.frequencyKhz(core.currentKhz)
                core.maxKhz != null -> "up to ${Formatters.frequencyKhz(core.maxKhz)}"
                else -> "Frequency not readable"
            }
            item(InfoItem(label, value, core.loadFraction))
        }
    }
}
