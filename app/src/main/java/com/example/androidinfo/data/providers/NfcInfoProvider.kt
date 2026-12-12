package com.example.androidinfo.data.providers

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.nfc.NfcAdapter
import android.os.Build
import com.example.androidinfo.data.InfoAction
import com.example.androidinfo.data.InfoItem
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.group
import com.example.androidinfo.data.guarded
import com.example.androidinfo.data.yesNo
import com.example.androidinfo.nfc.NfcAntennaData

/**
 * One reading of NFC state. Every card that shows NFC is built from the same reading.
 * Fields that need an adapter, or a newer Android version, are null without one.
 */
data class NfcSnapshot(
    /** A usable NFC adapter exists. */
    val adapterPresent: Boolean,
    /** The device declares the NFC feature; possible even with no adapter (e.g. emulators). */
    val featureDeclared: Boolean,
    val enabled: Boolean?,
    val hostCardEmulation: Boolean?,
    val hostCardEmulationNfcF: Boolean?,
    val offHostUicc: Boolean?,
    val offHostSecureElement: Boolean?,
    val secureNfc: String?,
    val antenna: NfcAntennaData?,
    val missingAntennaReason: String,
) {
    /** One-line presence and state, shared by the NFC card and the summary card. */
    val presence: String
        get() = when {
            adapterPresent -> "Yes"
            featureDeclared -> "Declared, but no NFC adapter is available"
            else -> "No"
        }
}

object NfcInfoProvider {
    fun read(context: Context): NfcSnapshot {
        val pm = context.packageManager
        val adapter = guarded { NfcAdapter.getDefaultAdapter(context) }
        val atLeastQ = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
        return NfcSnapshot(
            adapterPresent = adapter != null,
            featureDeclared = pm.hasSystemFeature(PackageManager.FEATURE_NFC),
            enabled = adapter?.let { guarded { it.isEnabled } },
            hostCardEmulation = adapter?.let { pm.hasSystemFeature(PackageManager.FEATURE_NFC_HOST_CARD_EMULATION) },
            hostCardEmulationNfcF = adapter?.takeIf { Build.VERSION.SDK_INT >= Build.VERSION_CODES.N }
                ?.let { pm.hasSystemFeature(PackageManager.FEATURE_NFC_HOST_CARD_EMULATION_NFCF) },
            offHostUicc = adapter?.takeIf { atLeastQ }
                ?.let { pm.hasSystemFeature(PackageManager.FEATURE_NFC_OFF_HOST_CARD_EMULATION_UICC) },
            offHostSecureElement = adapter?.takeIf { atLeastQ }
                ?.let { pm.hasSystemFeature(PackageManager.FEATURE_NFC_OFF_HOST_CARD_EMULATION_ESE) },
            secureNfc = if (adapter != null && atLeastQ) {
                guarded {
                    if (!adapter.isSecureNfcSupported) "Not supported"
                    else if (adapter.isSecureNfcEnabled) "Supported, on" else "Supported, off"
                }.orEmpty()
            } else {
                null
            },
            antenna = antennaData(context),
            missingAntennaReason = missingAntennaReason(adapter),
        )
    }

    fun section(nfc: NfcSnapshot): InfoSection = InfoSection(
        id = "nfc",
        title = "NFC",
        groups = listOf(
            group {
                row("Present") { nfc.presence }
                if (nfc.adapterPresent) {
                    row("Enabled") { nfc.enabled?.let(::yesNo) }
                    row("Host card emulation") { nfc.hostCardEmulation?.let(::yesNo) }
                    nfc.hostCardEmulationNfcF?.let { row("Host card emulation (NFC-F)") { yesNo(it) } }
                    nfc.offHostUicc?.let { row("Off-host emulation (SIM)") { yesNo(it) } }
                    nfc.offHostSecureElement?.let { row("Off-host emulation (secure element)") { yesNo(it) } }
                    nfc.secureNfc?.let { row("Secure NFC") { it } }
                }
            },
            group("Antenna") {
                val antenna = nfc.antenna
                when {
                    antenna != null && !antenna.sample -> {
                        row("Device size") { "${antenna.deviceWidthMm} × ${antenna.deviceHeightMm} mm" }
                        row("Foldable") { yesNo(antenna.foldable) }
                        antenna.antennas.forEachIndexed { index, (x, y) ->
                            row("Antenna ${index + 1}") { "$x mm from left, $y mm from top" }
                        }
                        item(InfoItem("Show antenna location", "Tap to show on screen", action = InfoAction.SHOW_NFC_ANTENNA))
                    }
                    else -> {
                        row("Position") { nfc.missingAntennaReason }
                        if (antenna != null) {
                            item(InfoItem("Preview antenna locator", "Debug build: tap to show a sample position", action = InfoAction.SHOW_NFC_ANTENNA))
                        }
                    }
                }
            },
        ),
    )

    private fun missingAntennaReason(adapter: NfcAdapter?): String = when {
        adapter == null -> "No NFC adapter available"
        Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE ->
            "Not reported: antenna position requires Android 14 or later"
        else -> "Not reported by this device (the manufacturer did not provide it)"
    }

    /**
     * Antenna positions from the platform (API 34+, and only where the OEM filled them in).
     * Debuggable builds fall back to a labelled sample so the locator can be exercised on
     * emulators and devices that report nothing; release builds return null.
     */
    private fun antennaData(context: Context): NfcAntennaData? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val info = guarded { NfcAdapter.getDefaultAdapter(context)?.nfcAntennaInfo }
            val antennas = info?.availableNfcAntennas.orEmpty()
            if (info != null && antennas.isNotEmpty()) {
                return NfcAntennaData(
                    deviceWidthMm = info.deviceWidth,
                    deviceHeightMm = info.deviceHeight,
                    foldable = info.isDeviceFoldable,
                    antennas = antennas.map { it.locationX to it.locationY },
                )
            }
        }
        val debuggable = context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
        return if (debuggable) sampleAntennaData(context) else null
    }

    /** A plausible phone: antenna centred horizontally, a quarter of the way down the back. */
    private fun sampleAntennaData(context: Context): NfcAntennaData {
        val metrics = context.resources.displayMetrics
        val shortPx = minOf(metrics.widthPixels, metrics.heightPixels)
        val longPx = maxOf(metrics.widthPixels, metrics.heightPixels)
        val widthMm = (shortPx / metrics.xdpi * 25.4f).toInt() + 4
        val heightMm = (longPx / metrics.ydpi * 25.4f).toInt() + 8
        return NfcAntennaData(
            deviceWidthMm = widthMm,
            deviceHeightMm = heightMm,
            foldable = false,
            antennas = listOf(widthMm / 2 to heightMm / 4),
            sample = true,
        )
    }
}
