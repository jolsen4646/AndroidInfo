package com.example.androidinfo.data.cards

import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.telephony.TelephonyManager
import com.example.androidinfo.data.Api
import com.example.androidinfo.data.Gates
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.group
import com.example.androidinfo.data.readers.BuildInfo
import com.example.androidinfo.data.readers.CellularSnapshot
import com.example.androidinfo.data.readers.FeaturesSnapshot
import com.example.androidinfo.data.readers.SubscriptionSnapshot
import com.example.androidinfo.data.yesNo
import java.util.Locale

/** InlinedApi: newer feature names are plain strings, safe to look up on platforms that do not declare them. */
@SuppressLint("InlinedApi")
object CellularCard {
    const val ID = "cellular"
    const val TITLE = "Cellular / SIM"

    fun section(cellular: CellularSnapshot?, gates: Gates, features: FeaturesSnapshot?, build: BuildInfo): InfoSection {
        fun has(feature: String) = features?.has(feature)?.let(::yesNo)
        val hasRadio = features?.has(PackageManager.FEATURE_TELEPHONY) == true
        if (cellular == null || (!hasRadio && features != null)) {
            return InfoSection(ID, TITLE, listOf(
                group {
                    row("Cellular radio") { "No" }
                    row("IMEI") { "None: only devices with a cellular radio have one" }
                },
            ))
        }
        return InfoSection(
            id = ID,
            title = TITLE,
            groups = listOf(
                group("Capabilities") {
                    row("Cellular radio") { has(PackageManager.FEATURE_TELEPHONY) }
                    row("Phone type") {
                        when (cellular.phoneType) {
                            null -> null
                            TelephonyManager.PHONE_TYPE_GSM -> "GSM (includes LTE and 5G)"
                            TelephonyManager.PHONE_TYPE_CDMA -> "CDMA"
                            TelephonyManager.PHONE_TYPE_SIP -> "SIP"
                            else -> "None"
                        }
                    }
                    row("Voice calls") { cellular.voiceCapable?.let(::yesNo) }
                    row("SMS") { cellular.smsCapable?.let(::yesNo) }
                    if (build.apiLevel >= Api.S) row("Mobile data") { cellular.dataCapable?.let(::yesNo) }
                    row("Active SIM slots") { cellular.activeModems }
                    if (build.apiLevel >= Api.R) row("Supported SIM slots") { cellular.supportedModems }
                    if (build.apiLevel >= Api.P) {
                        row("eSIM") {
                            when {
                                features?.has(PackageManager.FEATURE_TELEPHONY_EUICC) == false -> "Not supported"
                                cellular.esimEnabled == true -> "Supported, enabled"
                                cellular.esimEnabled == false -> "Supported, not enabled"
                                else -> "Supported"
                            }
                        }
                    }
                },
                group("SIM") {
                    cellular.simStates.forEachIndexed { slot, state ->
                        row(if (cellular.simStates.size > 1) "SIM ${slot + 1} state" else "SIM state") { simState(state) }
                    }
                    rowIfPresent("Carrier") { cellular.simCarrier }
                    rowIfPresent("Carrier (by ID)") { cellular.simCarrierIdName?.takeIf { it != cellular.simCarrier } }
                    rowIfPresent("Country") { cellular.simCountry?.uppercase(Locale.US) }
                    rowIfPresent("Operator code") { operatorCode(cellular.simOperatorCode) }
                    gatedRow("Phone number", gates.phone) { cellular.phoneNumber ?: "Not stored on the SIM" }
                    val subscriptions = cellular.subscriptions
                    if (gates.phone.open && !subscriptions.isNullOrEmpty()) {
                        for (sim in subscriptions) row("SIM ${sim.slot + 1} details") { describe(sim) }
                    } else {
                        gatedRow("SIM details", gates.phone) { subscriptions?.let { "No active SIM" } }
                    }
                },
                group("Registered network") {
                    row("Operator") { cellular.networkOperator?.ifBlank { null } ?: "Not registered" }
                    rowIfPresent("Country") { cellular.networkCountry?.uppercase(Locale.US) }
                    rowIfPresent("Operator code") { operatorCode(cellular.networkOperatorCode) }
                    when {
                        // From Android 13 the network type needs only an install-time permission.
                        build.apiLevel >= Api.T -> row("Network type") { networkType(cellular.dataNetworkType) }
                        build.apiLevel >= Api.N -> gatedRow("Network type", gates.phone) { networkType(cellular.dataNetworkType) }
                    }
                    if (build.apiLevel >= Api.P) {
                        row("Signal strength") {
                            cellular.signalLevel?.let { level ->
                                listOfNotNull("$level of 4 bars", cellular.signalDbm?.let { "$it dBm" }).joinToString(" · ")
                            } ?: "Not reported"
                        }
                    }
                    row("Roaming") { cellular.roaming?.let(::yesNo) }
                    if (build.apiLevel >= Api.O) row("Mobile data switched on") { cellular.dataEnabled?.let(::yesNo) }
                },
                group("Radio features") {
                    row("GSM radio") { has(PackageManager.FEATURE_TELEPHONY_GSM) }
                    row("CDMA radio") { has(PackageManager.FEATURE_TELEPHONY_CDMA) }
                    if (build.apiLevel >= Api.Q) row("IMS (VoLTE / Wi-Fi calling)") { has(PackageManager.FEATURE_TELEPHONY_IMS) }
                    row("World phone") { cellular.worldPhone?.let(::yesNo) }
                    row("Hearing aid compatible") { cellular.hearingAidCompatible?.let(::yesNo) }
                    if (build.apiLevel >= Api.Q) row("Real-time text") { cellular.rttSupported?.let(::yesNo) }
                },
                group("Identifiers") {
                    if (build.apiLevel >= Api.Q) {
                        row("IMEI") { "Not available: since Android 10 only system, carrier and device-management apps may read it" }
                    } else {
                        gatedRow("IMEI", gates.phone) {
                            cellular.imeis.joinToString("\n").ifEmpty { "Not reported by this device" }
                        }
                    }
                },
            ),
        )
    }

    private fun simState(state: Int): String = when (state) {
        TelephonyManager.SIM_STATE_ABSENT -> "No SIM"
        TelephonyManager.SIM_STATE_PIN_REQUIRED -> "Locked: PIN required"
        TelephonyManager.SIM_STATE_PUK_REQUIRED -> "Locked: PUK required"
        TelephonyManager.SIM_STATE_NETWORK_LOCKED -> "Network locked"
        TelephonyManager.SIM_STATE_READY -> "Ready"
        TelephonyManager.SIM_STATE_NOT_READY -> "Not ready"
        TelephonyManager.SIM_STATE_PERM_DISABLED -> "Permanently disabled"
        TelephonyManager.SIM_STATE_CARD_IO_ERROR -> "Card error"
        TelephonyManager.SIM_STATE_CARD_RESTRICTED -> "Restricted"
        else -> "Unknown"
    }

    /** "310260" -> "310-260" (country code, network code). */
    private fun operatorCode(code: String?): String? =
        code?.takeIf { it.length >= 5 && it.all(Char::isDigit) }?.let { "${it.take(3)}-${it.drop(3)}" }

    private fun describe(sim: SubscriptionSnapshot): String = listOfNotNull(
        sim.carrier?.ifBlank { null } ?: sim.name?.ifBlank { null },
        sim.embedded?.let { if (it) "eSIM" else "Physical SIM" },
        sim.country?.ifBlank { null }?.uppercase(Locale.US),
        sim.number,
    ).joinToString(" · ").ifEmpty { "Active" }

    /** `TelephonyManager.NETWORK_TYPE_*` values. */
    private fun networkType(type: Int?): String = when (type) {
        null -> "Not connected"
        20 -> "5G (NR)"
        13, 19 -> "4G (LTE)"
        3, 8, 9, 10, 15, 17 -> "3G (UMTS / HSPA)"
        5, 6, 12, 14 -> "3G (EV-DO)"
        1, 2, 16 -> "2G (GSM / EDGE)"
        4, 7 -> "2G (CDMA)"
        18 -> "Wi-Fi calling"
        else -> "Other (type $type)"
    }
}
