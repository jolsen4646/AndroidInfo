package com.example.androidinfo.data.readers

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.Build
import com.example.androidinfo.data.guarded

/** One connected network. [transports] are `NetworkCapabilities.TRANSPORT_*` values. */
data class NetworkLinkSnapshot(
    val transports: List<Int>,
    val interfaceName: String?,
    val validated: Boolean?,
    val internet: Boolean?,
    val notMetered: Boolean?,
    val downKbps: Int?,
    val upKbps: Int?,
    val addresses: List<String>,
    val gateways: List<String>,
    val dnsServers: List<String>,
    val domains: String?,
    /** Null before API 28. */
    val privateDnsActive: Boolean?,
    val privateDnsServer: String?,
    /** Null before API 29 or when unset. */
    val mtu: Int?,
    val proxy: String?,
)

/** The current Wi-Fi link. */
data class WifiLinkSnapshot(
    val linkSpeedMbps: Int?,
    val frequencyMhz: Int?,
    val rssiDbm: Int?,
    /** A `ScanResult.WIFI_STANDARD_*` value; null before API 30. */
    val standard: Int?,
    /** Null before API 30. */
    val maxTxMbps: Int?,
    val maxRxMbps: Int?,
    /** Network name and access-point address; null without precise location, or when Android withholds them. */
    val ssid: String?,
    val bssid: String?,
)

data class NetworkSnapshot(
    /** Null when the device is offline. */
    val active: NetworkLinkSnapshot?,
    val others: List<NetworkLinkSnapshot>,
    val activeMetered: Boolean?,
    /** A `ConnectivityManager.RESTRICT_BACKGROUND_STATUS_*` value; null before API 24. */
    val dataSaver: Int?,
    /** Null unless the active network is Wi-Fi. */
    val wifi: WifiLinkSnapshot?,
)

/** Needs ACCESS_NETWORK_STATE and ACCESS_WIFI_STATE, both granted at install without a prompt. */
@SuppressLint("MissingPermission")
object NetworkReader {
    /** TRANSPORT_CELLULAR (0) to TRANSPORT_SATELLITE (10). */
    private val knownTransports = 0..10

    /** What Android reports in place of the real values when it withholds them. */
    private const val UNKNOWN_SSID = "<unknown ssid>"
    private const val PLACEHOLDER_ADDRESS = "02:00:00:00:00:00"

    fun read(context: Context): NetworkSnapshot {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val activeNetwork = guarded { manager.activeNetwork }
        val active = activeNetwork?.let { link(manager, it) }
        @Suppress("DEPRECATION") // The replacement is a callback, which does not fit a one-shot read.
        val others = guarded { manager.allNetworks.toList() }.orEmpty()
            .filter { it != activeNetwork }
            .mapNotNull { link(manager, it) }
        return NetworkSnapshot(
            active = active,
            others = others,
            activeMetered = guarded { manager.isActiveNetworkMetered },
            dataSaver = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                guarded { manager.restrictBackgroundStatus }
            } else {
                null
            },
            wifi = if (active != null && NetworkCapabilities.TRANSPORT_WIFI in active.transports) wifi(context) else null,
        )
    }

    private fun link(manager: ConnectivityManager, network: Network): NetworkLinkSnapshot? {
        val capabilities = guarded { manager.getNetworkCapabilities(network) } ?: return null
        val properties = guarded { manager.getLinkProperties(network) }
        return NetworkLinkSnapshot(
            transports = knownTransports.filter { guarded { capabilities.hasTransport(it) } == true },
            interfaceName = properties?.interfaceName,
            validated = guarded { capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) },
            internet = guarded { capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) },
            notMetered = guarded { capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) },
            downKbps = guarded { capabilities.linkDownstreamBandwidthKbps }?.takeIf { it > 0 },
            upKbps = guarded { capabilities.linkUpstreamBandwidthKbps }?.takeIf { it > 0 },
            addresses = guarded {
                properties?.linkAddresses?.map { "${it.address.hostAddress}/${it.prefixLength}" }
            }.orEmpty(),
            gateways = guarded {
                properties?.routes?.filter { it.isDefaultRoute }?.mapNotNull { it.gateway?.hostAddress }?.distinct()
            }.orEmpty(),
            dnsServers = guarded { properties?.dnsServers?.mapNotNull { it.hostAddress } }.orEmpty(),
            domains = guarded { properties?.domains },
            privateDnsActive = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) guarded { properties?.isPrivateDnsActive } else null,
            privateDnsServer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) guarded { properties?.privateDnsServerName } else null,
            mtu = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) guarded { properties?.mtu }?.takeIf { it > 0 } else null,
            proxy = guarded { properties?.httpProxy?.let { "${it.host}:${it.port}" } },
        )
    }

    private fun wifi(context: Context): WifiLinkSnapshot? {
        val manager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return null
        @Suppress("DEPRECATION") // Still the only one-shot way to read link speed and frequency.
        val info = guarded { manager.connectionInfo } ?: return null
        val atLeastR = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
        val precise = PermissionReader.granted(context, Manifest.permission.ACCESS_FINE_LOCATION)
        return WifiLinkSnapshot(
            linkSpeedMbps = guarded { info.linkSpeed }?.takeIf { it > 0 },
            frequencyMhz = guarded { info.frequency }?.takeIf { it > 0 },
            rssiDbm = guarded { info.rssi }?.takeIf { it in -126..0 },
            standard = if (atLeastR) guarded { info.wifiStandard } else null,
            maxTxMbps = if (atLeastR) guarded { info.maxSupportedTxLinkSpeedMbps }?.takeIf { it > 0 } else null,
            maxRxMbps = if (atLeastR) guarded { info.maxSupportedRxLinkSpeedMbps }?.takeIf { it > 0 } else null,
            ssid = if (precise) guarded { info.ssid }?.removeSurrounding("\"")?.takeUnless { it.isBlank() || it == UNKNOWN_SSID } else null,
            bssid = if (precise) guarded { info.bssid }?.takeUnless { it == PLACEHOLDER_ADDRESS } else null,
        )
    }
}
