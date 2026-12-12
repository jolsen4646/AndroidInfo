package com.example.androidinfo.data.providers

import com.example.androidinfo.data.Formatters
import com.example.androidinfo.data.InfoGroup
import com.example.androidinfo.data.InfoItem
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.SysFs
import com.example.androidinfo.data.UNAVAILABLE
import com.example.androidinfo.data.group

data class CoreState(
    val index: Int,
    val minKhz: Long?,
    val maxKhz: Long?,
    val currentKhz: Long?,
    val governor: String?,
    val online: Boolean,
) {
    val loadFraction: Float?
        get() {
            if (!online) return 0f
            val min = minKhz ?: return null
            val max = maxKhz ?: return null
            val current = currentKhz ?: return null
            if (max <= min) return null
            return ((current - min).toFloat() / (max - min)).coerceIn(0f, 1f)
        }
}

/** One reading of CPU identity and state. Every card that shows the CPU is built from it. */
data class CpuSnapshot(
    val make: String?,
    val model: String?,
    val coreCount: Int,
    val abis: List<String>,
    val supports64Bit: Boolean,
    /** /proc/cpuinfo contents; read once per process, since they never change. */
    val parsed: ParsedCpuInfo,
    val cores: List<CoreState>,
    /** Whole-system utilisation since the previous reading, or null when /proc/stat is blocked. */
    val measuredLoad: Float?,
)

/**
 * CPU identity, topology and a live load figure. Polled once a second.
 *
 * True utilisation needs /proc/stat, which apps have not been able to read since Android 8.
 * Where it is blocked the load shown is an estimate: each core's current frequency as a share
 * of its min..max range.
 */
object CpuInfoProvider {
    private const val CPU_DIR = "/sys/devices/system/cpu"

    private val parsed: ParsedCpuInfo by lazy {
        CpuInfoParser.parse(SysFs.readTextOrNull("/proc/cpuinfo").orEmpty())
    }

    private val coreCount: Int by lazy {
        val fromSysfs = SysFs.listOrNull(CPU_DIR)?.count { it.matches(Regex("cpu\\d+")) } ?: 0
        maxOf(fromSysfs, Runtime.getRuntime().availableProcessors(), parsed.cores.size)
    }

    /** Previous /proc/stat sample as (total, idle) jiffies, for measured utilisation. */
    private var previousStat: Pair<Long, Long>? = null

    @Synchronized
    fun read(build: BuildInfo): CpuSnapshot = CpuSnapshot(
        make = build.socManufacturer
            ?: ArmCoreNames.implementer(parsed.cores.firstOrNull()?.implementer)
            ?: parsed.vendorId,
        model = build.socModel ?: parsed.hardware ?: parsed.cores.firstOrNull()?.modelName,
        coreCount = coreCount,
        abis = build.supportedAbis,
        supports64Bit = build.supports64Bit,
        parsed = parsed,
        cores = (0 until coreCount).map(::readCore),
        measuredLoad = measuredLoad(),
    )

    fun section(cpu: CpuSnapshot): InfoSection = InfoSection(
        id = "cpu",
        title = "CPU",
        groups = listOf(identityGroup(cpu), loadGroup(cpu), coresGroup(cpu)),
    )

    private fun readCore(index: Int): CoreState {
        val base = "$CPU_DIR/cpu$index"
        return CoreState(
            index = index,
            minKhz = readFrequency("$base/cpufreq/cpuinfo_min_freq"),
            maxKhz = readFrequency("$base/cpufreq/cpuinfo_max_freq"),
            currentKhz = readFrequency("$base/cpufreq/scaling_cur_freq"),
            governor = SysFs.readTextOrNull("$base/cpufreq/scaling_governor"),
            // cpu0 often has no "online" node because it cannot be unplugged.
            online = SysFs.readTextOrNull("$base/online") != "0",
        )
    }

    /**
     * A cpufreq value in kHz, or null when unreadable or implausible. Emulators and some
     * virtualised kernels expose placeholder values such as 1 and 2 here.
     */
    private fun readFrequency(path: String): Long? =
        SysFs.readLongOrNull(path)?.takeIf { it in MIN_PLAUSIBLE_KHZ..MAX_PLAUSIBLE_KHZ }

    private const val MIN_PLAUSIBLE_KHZ = 10_000L // 10 MHz
    private const val MAX_PLAUSIBLE_KHZ = 20_000_000L // 20 GHz

    private fun identityGroup(cpu: CpuSnapshot): InfoGroup = group {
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
        row("Architecture") { System.getProperty("os.arch") }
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

    /** Whole-system utilisation since the previous poll, or null when /proc/stat is blocked. */
    private fun measuredLoad(): Float? {
        val fields = SysFs.readLinesOrNull("/proc/stat")
            ?.firstOrNull { it.startsWith("cpu ") }
            ?.split(Regex("\\s+"))?.drop(1)?.mapNotNull { it.toLongOrNull() }
        if (fields == null || fields.size < 5) {
            previousStat = null
            return null
        }
        val sample = fields.sum() to (fields[3] + fields[4]) // idle + iowait
        val previous = previousStat
        previousStat = sample
        if (previous == null) return null
        val total = sample.first - previous.first
        val idle = sample.second - previous.second
        return if (total > 0) (1f - idle.toFloat() / total).coerceIn(0f, 1f) else null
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
