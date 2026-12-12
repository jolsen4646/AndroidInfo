package com.example.androidinfo.data.readers

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.telephony.TelephonyManager
import android.telephony.euicc.EuiccManager
import com.example.androidinfo.data.guarded

/**
 * What the telephony service tells an app that holds no phone permission. Signal strength,
 * network type (4G/5G), phone number and IMEI all need a prompt, so they are not read.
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
    /** Mobile country code plus network code, e.g. 310260. */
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
)

/** isDataEnabled accepts ACCESS_NETWORK_STATE, which the app holds; lint only knows the phone permissions. */
@SuppressLint("MissingPermission")
object CellularReader {
    /** Null when the device has no telephony service at all. */
    fun read(context: Context): CellularSnapshot? {
        val telephony = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager ?: return null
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
        )
    }
}
