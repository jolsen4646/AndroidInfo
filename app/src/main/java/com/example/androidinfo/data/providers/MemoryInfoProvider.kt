package com.example.androidinfo.data.providers

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import com.example.androidinfo.data.Formatters
import com.example.androidinfo.data.InfoItem
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.SysFs
import com.example.androidinfo.data.group
import com.example.androidinfo.data.yesNo

/** One reading of RAM state. Every card that shows memory is built from the same reading. */
data class MemorySnapshot(
    val totalBytes: Long,
    val availableBytes: Long,
    /** Marketing capacity; null before API 34. */
    val advertisedBytes: Long?,
    val thresholdBytes: Long,
    val lowMemory: Boolean,
    /** /proc/meminfo values in bytes, keyed by field name. Empty when unreadable. */
    val procMeminfo: Map<String, Long>,
    val lowRamDevice: Boolean,
    val heapMb: Int,
    val largeHeapMb: Int,
) {
    val usedBytes: Long get() = totalBytes - availableBytes
    val usedFraction: Float? get() = if (totalBytes > 0) usedBytes.toFloat() / totalBytes else null
}

/** RAM capacity and usage. Polled once a second. */
object MemoryInfoProvider {
    fun read(context: Context): MemorySnapshot {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val info = ActivityManager.MemoryInfo().also(activityManager::getMemoryInfo)
        return MemorySnapshot(
            totalBytes = info.totalMem,
            availableBytes = info.availMem,
            advertisedBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) info.advertisedMem else null,
            thresholdBytes = info.threshold,
            lowMemory = info.lowMemory,
            procMeminfo = readProcMeminfo(),
            lowRamDevice = activityManager.isLowRamDevice,
            heapMb = activityManager.memoryClass,
            largeHeapMb = activityManager.largeMemoryClass,
        )
    }

    fun section(memory: MemorySnapshot): InfoSection = InfoSection(
        id = "memory",
        title = "Memory",
        groups = listOf(
            group("Usage") {
                item(
                    InfoItem(
                        "Used",
                        "${Formatters.bytes(memory.usedBytes)} of ${Formatters.bytes(memory.totalBytes)}",
                        memory.usedFraction,
                    ),
                )
                row("Available") { Formatters.bytes(memory.availableBytes) }
                row("Capacity (usable by Android)") { Formatters.bytes(memory.totalBytes) }
                memory.advertisedBytes?.let { advertised ->
                    row("Capacity (advertised)") { Formatters.bytes(advertised) }
                }
                rowIfPresent("Cached") { memory.procMeminfo["Cached"]?.let(Formatters::bytes) }
                row("Low-memory threshold") { Formatters.bytes(memory.thresholdBytes) }
                row("Low on memory now") { yesNo(memory.lowMemory) }
            },
            group("Swap / zRAM") {
                val swapTotal = memory.procMeminfo["SwapTotal"]
                val swapFree = memory.procMeminfo["SwapFree"]
                if (swapTotal != null && swapFree != null && swapTotal > 0) {
                    item(
                        InfoItem(
                            "Used",
                            "${Formatters.bytes(swapTotal - swapFree)} of ${Formatters.bytes(swapTotal)}",
                            (swapTotal - swapFree).toFloat() / swapTotal,
                        ),
                    )
                } else {
                    row("Swap") { if (swapTotal == 0L) "None configured" else null }
                }
            },
            group("Characteristics") {
                row("Low-RAM device") { yesNo(memory.lowRamDevice) }
                row("App heap limit") { "${memory.heapMb} MB" }
                row("App large-heap limit") { "${memory.largeHeapMb} MB" }
            },
        ),
    )

    private fun readProcMeminfo(): Map<String, Long> =
        SysFs.readLinesOrNull("/proc/meminfo").orEmpty().mapNotNull { line ->
            val parts = line.split(Regex("[:\\s]+"))
            val kb = parts.getOrNull(1)?.toLongOrNull() ?: return@mapNotNull null
            parts[0] to kb * 1024
        }.toMap()
}
