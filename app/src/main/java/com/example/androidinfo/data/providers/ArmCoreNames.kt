package com.example.androidinfo.data.providers

/** Decodes the `CPU implementer` / `CPU part` IDs that ARM kernels print in /proc/cpuinfo. */
object ArmCoreNames {
    private val implementers = mapOf(
        0x41 to "ARM",
        0x42 to "Broadcom",
        0x43 to "Cavium",
        0x48 to "HiSilicon",
        0x4e to "Nvidia",
        0x51 to "Qualcomm",
        0x53 to "Samsung",
        0x61 to "Apple",
        0x69 to "Intel",
    )

    private val armParts = mapOf(
        0xd03 to "Cortex-A53", 0xd04 to "Cortex-A35", 0xd05 to "Cortex-A55",
        0xd06 to "Cortex-A65", 0xd07 to "Cortex-A57", 0xd08 to "Cortex-A72",
        0xd09 to "Cortex-A73", 0xd0a to "Cortex-A75", 0xd0b to "Cortex-A76",
        0xd0c to "Neoverse-N1", 0xd0d to "Cortex-A77", 0xd40 to "Neoverse-V1",
        0xd41 to "Cortex-A78", 0xd42 to "Cortex-A78AE", 0xd44 to "Cortex-X1",
        0xd46 to "Cortex-A510", 0xd47 to "Cortex-A710", 0xd48 to "Cortex-X2",
        0xd49 to "Neoverse-N2", 0xd4b to "Cortex-A78C", 0xd4c to "Cortex-X1C",
        0xd4d to "Cortex-A715", 0xd4e to "Cortex-X3", 0xd4f to "Neoverse-V2",
        0xd80 to "Cortex-A520", 0xd81 to "Cortex-A720", 0xd82 to "Cortex-X4",
        0xd85 to "Cortex-X925", 0xd87 to "Cortex-A725",
    )

    private val qualcommParts = mapOf(
        0x001 to "Oryon",
        0x800 to "Kryo 2xx Gold", 0x801 to "Kryo 2xx Silver",
        0x802 to "Kryo 3xx Gold", 0x803 to "Kryo 3xx Silver",
        0x804 to "Kryo 4xx Gold", 0x805 to "Kryo 4xx Silver",
    )

    fun implementer(id: Int?): String? = id?.let { implementers[it] }

    /** e.g. "ARM Cortex-A78"; falls back to the raw IDs when the part is not in the table. */
    fun coreName(implementerId: Int?, partId: Int?): String? {
        if (implementerId == null || partId == null) return null
        val vendor = implementers[implementerId]
        val part = when (implementerId) {
            0x41 -> armParts[partId]
            0x51 -> qualcommParts[partId]
            else -> null
        }
        return when {
            vendor != null && part != null -> "$vendor $part"
            vendor != null -> "$vendor core (part 0x${partId.toString(16)})"
            else -> "Implementer 0x${implementerId.toString(16)}, part 0x${partId.toString(16)}"
        }
    }
}
