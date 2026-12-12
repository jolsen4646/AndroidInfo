package com.example.androidinfo.data.cards

import com.example.androidinfo.data.Formatters
import com.example.androidinfo.data.InfoGroup
import com.example.androidinfo.data.InfoItem
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.NOT_EXPOSED
import com.example.androidinfo.data.UNAVAILABLE
import com.example.androidinfo.data.group
import com.example.androidinfo.data.yesNo
import com.example.androidinfo.data.readers.MemorySnapshot

object MemoryCard {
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
}
