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

object NfcInfoProvider {
    fun load(context: Context): InfoSection {
        val pm = context.packageManager
        val adapter = guarded { NfcAdapter.getDefaultAdapter(context) }
        val antennaData = antennaData(context)

        return InfoSection(
            id = "nfc",
            title = "NFC",
            groups = listOf(
                group {
                    val declared = pm.hasSystemFeature(PackageManager.FEATURE_NFC)
                    row("Present") {
                        when {
                            adapter != null -> "Yes"
                            declared -> "Declared, but no NFC adapter is available"
                            else -> "No"
                        }
                    }
                    if (adapter != null) {
                        row("Enabled") { yesNo(adapter.isEnabled) }
                        row("Host card emulation") { yesNo(pm.hasSystemFeature(PackageManager.FEATURE_NFC_HOST_CARD_EMULATION)) }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                            row("Host card emulation (NFC-F)") { yesNo(pm.hasSystemFeature(PackageManager.FEATURE_NFC_HOST_CARD_EMULATION_NFCF)) }
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            row("Off-host emulation (SIM)") { yesNo(pm.hasSystemFeature(PackageManager.FEATURE_NFC_OFF_HOST_CARD_EMULATION_UICC)) }
                            row("Off-host emulation (secure element)") { yesNo(pm.hasSystemFeature(PackageManager.FEATURE_NFC_OFF_HOST_CARD_EMULATION_ESE)) }
                            row("Secure NFC") {
                                if (!adapter.isSecureNfcSupported) "Not supported"
                                else if (adapter.isSecureNfcEnabled) "Supported, on" else "Supported, off"
                            }
                        }
                    }
                },
                group("Antenna") {
                    when {
                        antennaData != null && !antennaData.sample -> {
                            row("Device size") { "${antennaData.deviceWidthMm} × ${antennaData.deviceHeightMm} mm" }
                            row("Foldable") { yesNo(antennaData.foldable) }
                            antennaData.antennas.forEachIndexed { index, (x, y) ->
                                row("Antenna ${index + 1}") { "$x mm from left, $y mm from top" }
                            }
                            item(InfoItem("Show antenna location", "Tap to show on screen", action = InfoAction.SHOW_NFC_ANTENNA))
                        }
                        else -> {
                            row("Position") { missingAntennaReason(adapter) }
                            if (antennaData != null) {
                                item(InfoItem("Preview antenna locator", "Debug build: tap to show a sample position", action = InfoAction.SHOW_NFC_ANTENNA))
                            }
                        }
                    }
                },
            ),
        )
    }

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
    fun antennaData(context: Context): NfcAntennaData? {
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
