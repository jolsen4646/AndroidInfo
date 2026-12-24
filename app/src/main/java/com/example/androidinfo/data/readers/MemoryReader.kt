package com.example.androidinfo.data.readers

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import com.example.androidinfo.data.SysFs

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

/** Reads RAM capacity and usage. Polled with the live readings. */
object MemoryReader {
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

    private fun readProcMeminfo(): Map<String, Long> =
        SysFs.readLinesOrNull("/proc/meminfo").orEmpty().mapNotNull { line ->
            val parts = line.split(Regex("[:\\s]+"))
            val kb = parts.getOrNull(1)?.toLongOrNull() ?: return@mapNotNull null
            parts[0] to kb * 1024
        }.toMap()
}
