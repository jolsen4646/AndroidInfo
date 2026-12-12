package com.example.androidinfo.data.cards

import com.example.androidinfo.data.Api
import com.example.androidinfo.data.Gates
import com.example.androidinfo.data.InfoGroup
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.group
import com.example.androidinfo.data.readers.BuildInfo
import com.example.androidinfo.data.readers.NetworkLinkSnapshot
import com.example.androidinfo.data.readers.NetworkSnapshot
import com.example.androidinfo.data.readers.WifiLinkSnapshot
import com.example.androidinfo.data.yesNo
import java.util.Locale

object NetworkCard {
    fun section(network: NetworkSnapshot, gates: Gates, build: BuildInfo): InfoSection {
        val active = network.active
        return InfoSection(
            id = "network",
            title = "Network",
            groups = listOfNotNull(
                group("Active connection") {
                    row("Connection") { active?.let { transports(it.transports) } ?: "Not connected" }
                    if (active != null) {
                        row("Internet access") {
                            when {
                                active.validated == true -> "Yes, verified"
                                active.internet == true -> "Not verified"
                                else -> "No"
                            }
                        }
                        row("Metered") { network.activeMetered?.let(::yesNo) }
                        rowIfPresent("Advertised speed") { speed(active) }
                    }
                    if (build.apiLevel >= Api.N) {
                        row("Data saver") {
                            when (network.dataSaver) {
                                null -> null
                                1 -> "Off" // ConnectivityManager.RESTRICT_BACKGROUND_STATUS_DISABLED
                                2 -> "On, this app exempt" // ..._WHITELISTED
                                3 -> "On" // ..._ENABLED
                                else -> "Unknown"
                            }
                        }
                    }
                },
                network.wifi?.let { wifiGroup(it, gates) },
                active?.let { addressGroup(it, build) },
                network.others.takeIf { it.isNotEmpty() }?.let { others ->
                    group("Other networks") {
                        for (other in others) {
                            row(transports(other.transports)) {
                                listOfNotNull(other.interfaceName, other.addresses.firstOrNull()).joinToString(" · ")
                                    .ifEmpty { "Connected" }
                            }
                        }
                    }
                },
            ),
        )
    }

    private fun wifiGroup(wifi: WifiLinkSnapshot, gates: Gates): InfoGroup = group("Wi-Fi link") {
        gatedRow("Network name", gates.preciseLocation) { wifi.ssid ?: "Not reported (is Location switched on?)" }
        gatedRow("Access point address", gates.preciseLocation) { wifi.bssid ?: "Not reported" }
        row("Band") { wifi.frequencyMhz?.let { "${band(it)} ($it MHz)" } }
        wifi.standard?.let { standard -> rowIfPresent("Generation") { generation(standard) } }
        row("Link speed") { wifi.linkSpeedMbps?.let { "$it Mbps" } }
        if (wifi.maxTxMbps != null || wifi.maxRxMbps != null) {
            row("Maximum link speed") {
                "${wifi.maxRxMbps ?: "?"} Mbps down · ${wifi.maxTxMbps ?: "?"} Mbps up"
            }
        }
        row("Signal strength") { wifi.rssiDbm?.let { "$it dBm" } }
    }

    private fun addressGroup(link: NetworkLinkSnapshot, build: BuildInfo): InfoGroup = group("Addresses") {
        row("Interface") { link.interfaceName }
        row("IP addresses") { link.addresses.joinToString("\n") }
        rowIfPresent("Gateway") { link.gateways.joinToString("\n") }
        row("DNS servers") { link.dnsServers.joinToString("\n") }
        rowIfPresent("Search domains") { link.domains }
        if (build.apiLevel >= Api.P) {
            row("Private DNS") {
                when {
                    link.privateDnsActive == null -> null
                    link.privateDnsActive == false -> "Off"
                    link.privateDnsServer != null -> "On (${link.privateDnsServer})"
                    else -> "On (automatic)"
                }
            }
        }
        rowIfPresent("MTU") { link.mtu }
        rowIfPresent("Proxy") { link.proxy }
    }

    /** `NetworkCapabilities.TRANSPORT_*` values to names; a VPN lists what it runs over. */
    private fun transports(transports: List<Int>): String = transports.joinToString(" + ") {
        when (it) {
            0 -> "Cellular"
            1 -> "Wi-Fi"
            2 -> "Bluetooth"
            3 -> "Ethernet"
            4 -> "VPN"
            5 -> "Wi-Fi Aware"
            6 -> "LoWPAN"
            8 -> "USB"
            9 -> "Thread"
            10 -> "Satellite"
            else -> "Other"
        }
    }.ifEmpty { "Unknown" }

    private fun speed(link: NetworkLinkSnapshot): String? {
        if (link.downKbps == null && link.upKbps == null) return null
        return "${link.downKbps?.let(::mbps) ?: "?"} down · ${link.upKbps?.let(::mbps) ?: "?"} up"
    }

    private fun mbps(kbps: Int): String =
        if (kbps >= 1000) String.format(Locale.US, "%.1f Mbps", kbps / 1000.0).replace(".0 ", " ") else "$kbps kbps"

    private fun band(mhz: Int): String = when (mhz) {
        in 2400..2500 -> "2.4 GHz"
        in 4900..5900 -> "5 GHz"
        in 5925..7125 -> "6 GHz"
        in 57000..71000 -> "60 GHz"
        else -> "Unknown band"
    }

    /** `ScanResult.WIFI_STANDARD_*` values. */
    private fun generation(standard: Int): String? = when (standard) {
        1 -> "802.11a/b/g"
        4 -> "Wi-Fi 4 (802.11n)"
        5 -> "Wi-Fi 5 (802.11ac)"
        6 -> "Wi-Fi 6 (802.11ax)"
        7 -> "WiGig (802.11ad)"
        8 -> "Wi-Fi 7 (802.11be)"
        else -> null
    }
}
