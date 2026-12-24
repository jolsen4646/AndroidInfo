package com.example.androidinfo.data.cards

import android.annotation.SuppressLint
import android.content.pm.PackageManager
import com.example.androidinfo.data.Api
import com.example.androidinfo.data.InfoAction
import com.example.androidinfo.data.InfoItem
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.group
import com.example.androidinfo.data.readers.BuildInfo
import com.example.androidinfo.data.readers.FeaturesSnapshot
import com.example.androidinfo.data.readers.NfcSnapshot
import com.example.androidinfo.data.yesNo

/** InlinedApi: newer feature names are plain strings, safe to look up on platforms that do not declare them. */
@SuppressLint("InlinedApi")
object NfcCard {
    /** One-line presence, shared by the NFC card and the summary card. */
    fun presence(nfc: NfcSnapshot, features: FeaturesSnapshot?): String = when {
        nfc.adapterPresent -> "Yes"
        features?.has(PackageManager.FEATURE_NFC) == true -> "Declared, but no NFC adapter is available"
        else -> "No"
    }

    fun section(nfc: NfcSnapshot, features: FeaturesSnapshot?, build: BuildInfo): InfoSection {
        fun has(feature: String) = features?.has(feature)?.let(::yesNo)
        return InfoSection(
            id = "nfc",
            title = "NFC",
            groups = listOf(
                group {
                    row("Present") { presence(nfc, features) }
                    if (nfc.adapterPresent) {
                        row("Enabled") { nfc.enabled?.let(::yesNo) }
                        row("Host card emulation") { has(PackageManager.FEATURE_NFC_HOST_CARD_EMULATION) }
                        if (build.apiLevel >= Api.N) {
                            row("Host card emulation (NFC-F)") { has(PackageManager.FEATURE_NFC_HOST_CARD_EMULATION_NFCF) }
                        }
                        if (build.apiLevel >= Api.Q) {
                            row("Off-host emulation (SIM)") { has(PackageManager.FEATURE_NFC_OFF_HOST_CARD_EMULATION_UICC) }
                            row("Off-host emulation (secure element)") { has(PackageManager.FEATURE_NFC_OFF_HOST_CARD_EMULATION_ESE) }
                        }
                        nfc.secureNfc?.let { row("Secure NFC") { it } }
                        item(testRow(nfc))
                    }
                },
                group("Antenna") {
                    val antenna = nfc.antenna
                    when {
                        antenna != null && !antenna.sample -> {
                            row("Device size") { "${antenna.deviceWidthMm} × ${antenna.deviceHeightMm} mm" }
                            row("Foldable") { yesNo(antenna.foldable) }
                            antenna.antennas.forEachIndexed { index, [x, y] ->
                                row("Antenna ${index + 1}") { "$x mm from left, $y mm from top" }
                            }
                            item(InfoItem("Show antenna location", "Tap to show on screen", action = InfoAction.ShowNfcAntenna))
                        }
                        else -> {
                            row("Position") { missingAntennaReason(nfc, build) }
                            if (antenna != null) {
                                item(InfoItem("Preview antenna locator", "Debug build: tap to show a sample position", action = InfoAction.ShowNfcAntenna))
                            }
                        }
                    }
                },
            ),
        )
    }

    /** Shared with the Basics card. */
    fun testRow(nfc: NfcSnapshot) = InfoItem(
        "Test NFC reader",
        if (nfc.enabled == false) "Switch NFC on first" else "Tap, then hold a card to the device",
        action = InfoAction.TestNfc,
    )

    private fun missingAntennaReason(nfc: NfcSnapshot, build: BuildInfo): String = when {
        !nfc.adapterPresent -> "No NFC adapter available"
        build.apiLevel < Api.U -> "Not reported: antenna position requires Android 14 or later"
        else -> "Not reported by this device (the manufacturer did not provide it)"
    }
}
