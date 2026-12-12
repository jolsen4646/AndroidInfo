package com.example.androidinfo.data.providers

/** One `processor` block of /proc/cpuinfo. */
data class CpuCore(
    val index: Int,
    val modelName: String?,
    val implementer: Int?,
    val part: Int?,
) {
    /** Human-readable core type: the x86 model string, or the decoded ARM core name. */
    val name: String? get() = modelName ?: ArmCoreNames.coreName(implementer, part)
}

data class ParsedCpuInfo(
    /** SoC/board line some ARM kernels print (`Hardware : Qualcomm Technologies, Inc SM8550`). */
    val hardware: String?,
    val vendorId: String?,
    val features: List<String>,
    val cores: List<CpuCore>,
)

object CpuInfoParser {
    fun parse(text: String): ParsedCpuInfo {
        val blocks = mutableListOf<MutableMap<String, String>>()
        var current: MutableMap<String, String>? = null
        var hardware: String? = null

        for (line in text.lineSequence()) {
            val separator = line.indexOf(':')
            if (separator < 0) continue
            val key = line.substring(0, separator).trim().lowercase()
            val value = line.substring(separator + 1).trim()
            when {
                key == "processor" && value.toIntOrNull() != null -> {
                    current = mutableMapOf("processor" to value)
                    blocks += current
                }
                // Printed once, after the per-core blocks, so it must not land in the last core.
                key == "hardware" -> hardware = value
                else -> current?.let { if (key !in it) it[key] = value }
            }
        }

        val cores = blocks.map { block ->
            CpuCore(
                index = block.getValue("processor").toInt(),
                modelName = block["model name"]?.ifBlank { null },
                implementer = parseNumber(block["cpu implementer"]),
                part = parseNumber(block["cpu part"]),
            )
        }
        val first = blocks.firstOrNull().orEmpty()
        val features = (first["features"] ?: first["flags"]).orEmpty()
            .split(' ').filter { it.isNotBlank() }

        return ParsedCpuInfo(
            hardware = hardware?.ifBlank { null },
            vendorId = first["vendor_id"]?.ifBlank { null },
            features = features,
            cores = cores,
        )
    }

    private fun parseNumber(raw: String?): Int? {
        val value = raw?.trim() ?: return null
        return if (value.startsWith("0x", ignoreCase = true)) {
            value.substring(2).toIntOrNull(16)
        } else {
            value.toIntOrNull()
        }
    }
}
