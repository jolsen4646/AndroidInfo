package com.example.androidinfo.data.readers

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import android.telephony.euicc.EuiccManager
import com.example.androidinfo.data.PermissionGroup
import com.example.androidinfo.data.guarded

/**
 * What the telephony service tells an app. Most needs no permission; the last fields need
 * phone access, which the user grants by tapping a row.
 */
data class CellularSnapshot(
    /** A `TelephonyManager.PHONE_TYPE_*` value. */
    val phoneType: Int?,
    val voiceCapable: Boolean?,
    val smsCapable: Boolean?,
    /** Null before API 31. */
    val dataCapable: Boolean?,
    /** Null before API 26. */
    val dataEnabled: Boolean?,
    val activeModems: Int?,
    /** Null before API 30. */
    val supportedModems: Int?,
    /** `TelephonyManager.SIM_STATE_*` per slot; a single entry before API 26. */
    val simStates: List<Int>,
    val simCarrier: String?,
    /** Null before API 28. */
    val simCarrierIdName: String?,
    /** Mobile country code plus network code, e.g. 00101. */
    val simOperatorCode: String?,
    val simCountry: String?,
    val networkOperator: String?,
    val networkOperatorCode: String?,
    val networkCountry: String?,
    val roaming: Boolean?,
    val worldPhone: Boolean?,
    val hearingAidCompatible: Boolean?,
    /** Real-time text; null before API 29. */
    val rttSupported: Boolean?,
    /** Null before API 28, or without an eSIM service. */
    val esimEnabled: Boolean?,
    /** Bars, 0 to 4; null before API 28 or when not reported. */
    val signalLevel: Int?,
    /** dBm of the serving cell, where reported. */
    val signalDbm: Int?,
    /**
     * A `TelephonyManager.NETWORK_TYPE_*` value. Needs phone access before Android 13; from
     * then it needs only an install-time permission. Null when not readable.
     */
    val dataNetworkType: Int?,
    /** The rest need phone access; null without it. */
    val phoneNumber: String?,
    val subscriptions: List<SubscriptionSnapshot>?,
    /** One per SIM slot. Always empty from Android 10, which closed it to ordinary apps. */
    val imeis: List<String> = emptyList(),
)

/** One active SIM, physical or eSIM. */
data class SubscriptionSnapshot(
    val slot: Int,
    val name: String?,
    val carrier: String?,
    val country: String?,
    /** Null before API 28. */
    val embedded: Boolean?,
    val number: String?,
)

/** Every gated call is made only after its permission is checked; lint cannot follow that through `phone`. */
@SuppressLint("MissingPermission")
object CellularReader {
    private const val IMEI_LENGTH = 15

    /** Null when the device has no telephony service at all. */
    fun read(context: Context): CellularSnapshot? {
        val telephony = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager ?: return null
        val phone = PermissionReader.granted(context, PermissionGroup.PHONE)
        val subscriptions = if (phone) subscriptions(context) else null
        @Suppress("DEPRECATION") // phoneCount is the only count before API 30.
        val modems = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) guarded { telephony.activeModemCount } else guarded { telephony.phoneCount }
        return CellularSnapshot(
            phoneType = guarded { telephony.phoneType },
            voiceCapable = guarded { telephony.isVoiceCapable },
            smsCapable = guarded { telephony.isSmsCapable },
            dataCapable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) guarded { telephony.isDataCapable } else null,
            dataEnabled = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) guarded { telephony.isDataEnabled } else null,
            activeModems = modems,
            supportedModems = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) guarded { telephony.supportedModemCount } else null,
            simStates = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && modems != null && modems > 0) {
                (0 until modems).mapNotNull { slot -> guarded { telephony.getSimState(slot) } }
            } else {
                listOfNotNull(guarded { telephony.simState })
            },
            simCarrier = guarded { telephony.simOperatorName },
            simCarrierIdName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) guarded { telephony.simCarrierIdName?.toString() } else null,
            simOperatorCode = guarded { telephony.simOperator },
            simCountry = guarded { telephony.simCountryIso },
            networkOperator = guarded { telephony.networkOperatorName },
            networkOperatorCode = guarded { telephony.networkOperator },
            networkCountry = guarded { telephony.networkCountryIso },
            roaming = guarded { telephony.isNetworkRoaming },
            worldPhone = guarded { telephony.isWorldPhone },
            hearingAidCompatible = guarded { telephony.isHearingAidCompatibilitySupported },
            rttSupported = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) guarded { telephony.isRttSupported } else null,
            esimEnabled = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                guarded { (context.getSystemService(Context.EUICC_SERVICE) as? EuiccManager)?.isEnabled }
            } else {
                null
            },
            signalLevel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) guarded { telephony.signalStrength?.level } else null,
            signalDbm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                guarded { telephony.signalStrength?.cellSignalStrengths?.firstOrNull()?.dbm }?.takeIf { it in -160..-1 }
            } else {
                null
            },
            dataNetworkType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && (phone || Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)) {
                guarded { telephony.dataNetworkType }?.takeIf { it != TelephonyManager.NETWORK_TYPE_UNKNOWN }
            } else {
                null
            },
            phoneNumber = if (phone) subscriptions?.firstNotNullOfOrNull { it.number } ?: guarded { lineNumber(telephony) } else null,
            subscriptions = subscriptions,
            imeis = if (phone) imeis(telephony, modems) else emptyList(),
        )
    }

    /** The IMEI of each SIM slot. Needs phone access, and works only before Android 10. */
    // HardwareIds: shown only after the user taps the row and allows phone access; never logged.
    @SuppressLint("HardwareIds")
    @Suppress("DEPRECATION") // getDeviceId is the only call before API 26.
    fun imeis(telephony: TelephonyManager, slots: Int?): List<String> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) return emptyList()
        return (0 until (slots ?: 1).coerceAtLeast(1)).mapNotNull { slot ->
            guarded { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) telephony.getImei(slot) else telephony.getDeviceId(slot) }
        }.filter { it.length == IMEI_LENGTH }.distinct() // A CDMA phone's getDeviceId is a 14-character MEID instead.
    }

    // HardwareIds: the number is shown only after the user taps the row and allows phone access.
    @SuppressLint("HardwareIds")
    @Suppress("DEPRECATION") // The per-subscription call that replaces it is used first, above.
    private fun lineNumber(telephony: TelephonyManager): String? = telephony.line1Number?.takeIf { it.isNotBlank() }

    private fun subscriptions(context: Context): List<SubscriptionSnapshot>? {
        val manager = context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as? SubscriptionManager ?: return null
        // Some versions return null instead of an empty list when there is no SIM (seen on the PAX A77,
        // Android 8.1). Null can also mean "not known", so the count decides.
        val active = guarded { manager.activeSubscriptionInfoList }
            ?: guarded { manager.activeSubscriptionInfoCount }?.takeIf { it == 0 }?.let { emptyList() }
        return active?.map { info ->
            @Suppress("DEPRECATION") // info.number is the only source before API 33.
            val number = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                guarded { manager.getPhoneNumber(info.subscriptionId) }
            } else {
                guarded { info.number }
            }
            SubscriptionSnapshot(
                slot = info.simSlotIndex,
                name = info.displayName?.toString(),
                carrier = info.carrierName?.toString(),
                country = info.countryIso,
                embedded = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.isEmbedded else null,
                number = number?.takeIf { it.isNotBlank() },
            )
        }?.sortedBy { it.slot }
    }
}
