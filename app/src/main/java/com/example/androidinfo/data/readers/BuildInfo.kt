package com.example.androidinfo.data.readers

import android.os.Build

/**
 * The fixed facts about the device and its OS from `android.os.Build`, read in one place.
 * Every card that shows one of them takes it from here. Fields that need a newer Android
 * version are null on older ones.
 */
data class BuildInfo(
    val manufacturer: String?,
    val brand: String?,
    val model: String?,
    val device: String?,
    val product: String?,
    val board: String?,
    val hardware: String?,
    val socManufacturer: String?,
    val socModel: String?,
    val sku: String?,
    val supportedAbis: List<String>,
    val supports64Bit: Boolean,
    val androidVersion: String?,
    val displayVersion: String?,
    val apiLevel: Int,
    val codename: String?,
    val securityPatch: String?,
    /** Null before API 31; 0 when the device declares none. */
    val mediaPerformanceClass: Int?,
    val buildId: String?,
    val buildDisplay: String?,
    val incremental: String?,
    val type: String?,
    val tags: String?,
    val buildTimeMs: Long,
    val fingerprint: String?,
    val bootloader: String?,
) {
    /** Maker and model as one name, without repeating the maker. */
    val deviceName: String?
        get() {
            // The brand is the name a customer knows, so it wins where the two differ: the PAX A77
            // gives "PAX" as its brand and "lephone" as its manufacturer. Where they differ only in
            // case, the manufacturer is the better written one ("Google", not "google"). Some builds
            // (emulators, custom ROMs) leave placeholders in either.
            val made = manufacturer?.trim().orEmpty().takeUnless { it.lowercase() in PLACEHOLDERS }.orEmpty()
            val sold = brand?.trim().orEmpty().takeUnless { it.lowercase() in PLACEHOLDERS }.orEmpty()
            val maker = if (sold.isEmpty() || sold.equals(made, ignoreCase = true)) made else sold
            val name = model?.trim().orEmpty()
            return when {
                name.isEmpty() -> maker.ifEmpty { null }
                maker.isEmpty() || name.startsWith(maker, ignoreCase = true) -> name
                else -> "$maker $name"
            }
        }

    companion object {
        private const val UNKNOWN = "unknown" // Same value as android.os.Build.UNKNOWN.
        private val PLACEHOLDERS = setOf(UNKNOWN, "generic", "android")

        fun read(): BuildInfo {
            val atLeastS = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
            return BuildInfo(
                manufacturer = Build.MANUFACTURER,
                brand = Build.BRAND,
                model = Build.MODEL,
                device = Build.DEVICE,
                product = Build.PRODUCT,
                board = Build.BOARD,
                hardware = Build.HARDWARE,
                socManufacturer = if (atLeastS) known(Build.SOC_MANUFACTURER) else null,
                socModel = if (atLeastS) known(Build.SOC_MODEL) else null,
                sku = if (atLeastS) known(Build.SKU) else null,
                supportedAbis = Build.SUPPORTED_ABIS.toList(),
                supports64Bit = Build.SUPPORTED_64_BIT_ABIS.isNotEmpty(),
                androidVersion = Build.VERSION.RELEASE,
                displayVersion = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    Build.VERSION.RELEASE_OR_PREVIEW_DISPLAY
                } else {
                    null
                },
                apiLevel = Build.VERSION.SDK_INT,
                codename = Build.VERSION.CODENAME,
                securityPatch = Build.VERSION.SECURITY_PATCH,
                mediaPerformanceClass = if (atLeastS) Build.VERSION.MEDIA_PERFORMANCE_CLASS else null,
                buildId = Build.ID,
                buildDisplay = Build.DISPLAY,
                incremental = Build.VERSION.INCREMENTAL,
                type = Build.TYPE,
                tags = Build.TAGS,
                buildTimeMs = Build.TIME,
                fingerprint = Build.FINGERPRINT,
                bootloader = Build.BOOTLOADER,
            )
        }

        private fun known(value: String?): String? =
            value?.takeUnless { it.isBlank() || it == Build.UNKNOWN }
    }
}
