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

/** RAM capacity and usage. Polled once a second. */
object MemoryInfoProvider {
    fun load(context: Context): InfoSection {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val info = ActivityManager.MemoryInfo().also(activityManager::getMemoryInfo)
        val procMeminfo = readProcMeminfo()
        val used = info.totalMem - info.availMem

        return InfoSection(
            id = "memory",
            title = "Memory",
            groups = listOf(
                group("Usage") {
                    item(
                        InfoItem(
                            "Used",
                            "${Formatters.bytes(used)} of ${Formatters.bytes(info.totalMem)}",
                            if (info.totalMem > 0) used.toFloat() / info.totalMem else null,
                        ),
                    )
                    row("Available") { Formatters.bytes(info.availMem) }
                    row("Capacity (usable by Android)") { Formatters.bytes(info.totalMem) }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        row("Capacity (advertised)") { Formatters.bytes(info.advertisedMem) }
                    }
                    rowIfPresent("Cached") { procMeminfo["Cached"]?.let(Formatters::bytes) }
                    row("Low-memory threshold") { Formatters.bytes(info.threshold) }
                    row("Low on memory now") { yesNo(info.lowMemory) }
                },
                group("Swap / zRAM") {
                    val swapTotal = procMeminfo["SwapTotal"]
                    val swapFree = procMeminfo["SwapFree"]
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
                    row("Low-RAM device") { yesNo(activityManager.isLowRamDevice) }
                    row("App heap limit") { "${activityManager.memoryClass} MB" }
                    row("App large-heap limit") { "${activityManager.largeMemoryClass} MB" }
                },
            ),
        )
    }

    /** /proc/meminfo values in bytes, keyed by field name. Empty when unreadable. */
    private fun readProcMeminfo(): Map<String, Long> =
        SysFs.readLinesOrNull("/proc/meminfo").orEmpty().mapNotNull { line ->
            val parts = line.split(Regex("[:\\s]+"))
            val kb = parts.getOrNull(1)?.toLongOrNull() ?: return@mapNotNull null
            parts[0] to kb * 1024
        }.toMap()
}
