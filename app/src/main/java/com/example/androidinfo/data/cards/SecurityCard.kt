package com.example.androidinfo.data.cards

import android.annotation.SuppressLint
import android.content.pm.PackageManager
import com.example.androidinfo.data.Api
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.Names
import com.example.androidinfo.data.group
import com.example.androidinfo.data.readers.BuildInfo
import com.example.androidinfo.data.readers.FeaturesSnapshot
import com.example.androidinfo.data.readers.SecuritySnapshot
import com.example.androidinfo.data.readers.StorageSnapshot
import com.example.androidinfo.data.yesNo

/** InlinedApi: newer feature names are plain strings, safe to look up on platforms that do not declare them. */
@SuppressLint("InlinedApi")
object SecurityCard {
    /** Shared with the summary card, so both describe the one reading the same way. */
    fun developerOptions(security: SecuritySnapshot): String? = security.developerOptions?.let { if (it) "On" else "Off" }

    fun usbDebugging(security: SecuritySnapshot): String? = security.usbDebugging?.let { if (it) "On" else "Off" }

    fun wirelessDebugging(security: SecuritySnapshot): String? =
        security.wirelessDebugging?.let { if (it) "On" else "Off" }

    /** [nowMs] is the wall-clock time of the reading, used only for the patch age. */
    fun section(
        security: SecuritySnapshot,
        build: BuildInfo,
        features: FeaturesSnapshot?,
        storage: StorageSnapshot?,
        nowMs: Long?,
    ): InfoSection {
        val widevine = security.widevine
        return InfoSection(
            id = "security",
            title = "Security",
            groups = listOf(
                group("Device state") {
                    row("Security patch") {
                        val age = nowMs?.let { Names.patchAgeMonths(build.securityPatch, it) }
                        build.securityPatch?.let { patch -> if (age != null) "$patch (${Names.patchAge(age)})" else patch }
                    }
                    row("Screen lock set") { security.deviceSecure?.let(::yesNo) }
                    row("Storage encryption") { storage?.encryption }
                    rowIfPresent("Verified boot") {
                        when (security.verifiedBootState?.lowercase()) {
                            null -> null
                            "green" -> "Verified (green)"
                            "yellow" -> "Verified, custom key (yellow)"
                            "orange" -> "Unlocked, not verified (orange)"
                            "red" -> "Failed (red)"
                            else -> security.verifiedBootState
                        }
                    }
                    rowIfPresent("Bootloader") {
                        when (security.bootloaderLocked) {
                            "1" -> "Locked"
                            "0" -> "Unlocked"
                            else -> null
                        }
                    }
                    rowIfPresent("SELinux") { security.selinuxMode }
                },
                group("Keystore") {
                    if (build.apiLevel >= Api.S) {
                        row("Hardware keystore") {
                            features?.let { f ->
                                f.version(PackageManager.FEATURE_HARDWARE_KEYSTORE)
                                    ?.let { if (it > 0) "Yes (version $it)" else "Yes" } ?: "Not declared"
                            }
                        }
                    }
                    if (build.apiLevel >= Api.P) {
                        row("StrongBox") { features?.has(PackageManager.FEATURE_STRONGBOX_KEYSTORE)?.let(::yesNo) }
                    }
                    if (build.apiLevel >= Api.O) {
                        row("Device ID attestation") {
                            features?.has(PackageManager.FEATURE_DEVICE_ID_ATTESTATION)?.let(::yesNo)
                        }
                    }
                    if (build.apiLevel < Api.O) row("Keystore details") { "Reported from Android 8 only" }
                },
                group("Widevine DRM") {
                    if (widevine == null) {
                        row("Widevine") { "Not supported" }
                    } else {
                        row("Security level") {
                            when (widevine.securityLevel) {
                                null -> null
                                "L1" -> "L1 (hardware-backed; HD streaming)"
                                "L3" -> "L3 (software; SD streaming)"
                                else -> widevine.securityLevel
                            }
                        }
                        row("Version") { widevine.version }
                        rowIfPresent("Vendor") { widevine.vendor }
                        rowIfPresent("System ID") { widevine.systemId }
                        rowIfPresent("HDCP now") { widevine.hdcpLevel }
                        rowIfPresent("HDCP maximum") { widevine.maxHdcpLevel }
                    }
                },
                group("Integrity indicators") {
                    row("Developer options") { developerOptions(security) }
                    row("USB debugging") { usbDebugging(security) }
                    if (build.apiLevel >= Api.R) row("Wireless debugging") { wirelessDebugging(security) }
                    row("Build signing") {
                        build.tags?.let { if ("test-keys" in it) "Test keys (not an official build)" else "Release keys" }
                    }
                    row("su binary") { if (security.suBinaryFound) "Found (device may be rooted)" else "Not found" }
                },
            ),
        )
    }
}
