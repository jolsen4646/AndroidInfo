package com.example.androidinfo.data.cards

import com.example.androidinfo.data.Api
import com.example.androidinfo.data.Formatters
import com.example.androidinfo.data.InfoGroup
import com.example.androidinfo.data.InfoItem
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.group
import com.example.androidinfo.data.readers.BatterySnapshot
import com.example.androidinfo.data.readers.BluetoothSnapshot
import com.example.androidinfo.data.readers.BuildInfo
import com.example.androidinfo.data.readers.CpuSnapshot
import com.example.androidinfo.data.readers.DisplaySnapshot
import com.example.androidinfo.data.readers.FeaturesSnapshot
import com.example.androidinfo.data.readers.MemorySnapshot
import com.example.androidinfo.data.readers.NfcSnapshot
import com.example.androidinfo.data.readers.SecuritySnapshot
import com.example.androidinfo.data.readers.StorageSnapshot
import com.example.androidinfo.data.readers.StorageTotals
import com.example.androidinfo.data.readers.UsbSnapshot

/**
 * The headline facts, shown in the first card.
 *
 * This makes no system calls of its own: it is built only from the readings that also feed
 * the detail cards, so the two can never disagree. A null reading shows as "Unavailable".
 */
object BasicsCard {
    fun section(
        build: BuildInfo,
        cpu: CpuSnapshot?,
        memory: MemorySnapshot?,
        storage: StorageSnapshot?,
        battery: BatterySnapshot?,
        displays: List<DisplaySnapshot>?,
        nfc: NfcSnapshot?,
        features: FeaturesSnapshot?,
        security: SecuritySnapshot?,
        bluetooth: BluetoothSnapshot? = null,
        usb: UsbSnapshot? = null,
    ): InfoSection = InfoSection(
        id = "basics",
        title = "Basics",
        groups = listOfNotNull(
            group {
                row("Device") { build.deviceName }
                row("Android version") { build.androidVersion }
                row("API level") { build.apiLevel }
                row("Processor") { cpu?.let(::processor) }

                if (memory != null) {
                    item(
                        InfoItem(
                            "Memory",
                            "${Formatters.bytes(memory.usedBytes)} used of ${Formatters.bytes(memory.totalBytes)}\n" +
                                "${Formatters.bytes(memory.availableBytes)} available",
                            memory.usedFraction?.coerceIn(0f, 1f),
                        ),
                    )
                } else {
                    row("Memory") { null }
                }

                val totals = storage?.totals()
                if (totals != null) {
                    item(
                        InfoItem(
                            "Storage",
                            "${Formatters.storageBytes(totals.usedBytes)} used of ${Formatters.storageBytes(totals.totalBytes)}\n" +
                                "${Formatters.storageBytes(totals.freeBytes)} free" + advertisedNote(totals),
                            totals.usedFraction,
                        ),
                    )
                    if (totals.deviceCount > 1) {
                        row("Storage devices") {
                            "${totals.deviceCount} (internal + ${totals.removableCount} removable)"
                        }
                    }
                } else {
                    row("Storage") { null }
                }

                row("Display") {
                    val display = displays?.firstOrNull { it.isDefault } ?: displays?.firstOrNull()
                    display?.let {
                        "${it.widthPx} × ${it.heightPx} px\n" + (DisplayCard.physicalSize(it) ?: "Physical size not known")
                    }
                }

                val percent = battery?.percent
                if (battery?.present == false) {
                    row("Battery") { "Not present" }
                } else if (percent != null) {
                    val status = BatteryCard.statusName(battery.status)
                    item(InfoItem("Battery", listOfNotNull("$percent%", status).joinToString(" · "), battery.fraction))
                } else {
                    row("Battery") { null }
                }

                row("NFC") { nfc?.let { nfcState(it, features) } }
                row("Developer options") { security?.let { SecurityCard.developerOptions(it, build.apiLevel) } }
                row("USB debugging") { security?.let(SecurityCard::usbDebugging) }
                if (build.apiLevel >= Api.R) {
                    row("Wireless debugging") { security?.let(SecurityCard::wirelessDebugging) }
                }
            },
            // Only for hardware that is there and ready; the NFC and Printers cards explain the rest.
            (listOfNotNull(nfc?.takeIf { it.adapterPresent && it.enabled == true }?.let(NfcCard::testRow)) + PrinterCard.testRows(bluetooth, usb))
                .ifEmpty { null }?.let { InfoGroup("Hardware tests", it) },
        ),
    )

    /** Mentions the sold-as size when it differs from what was measured. */
    private fun advertisedNote(totals: StorageTotals): String {
        val advertised = totals.advertisedBytes ?: return ""
        return if (advertised == totals.totalBytes) "" else "\n${Formatters.storageBytes(advertised)} advertised"
    }

    private fun nfcState(nfc: NfcSnapshot, features: FeaturesSnapshot?): String = when {
        !nfc.adapterPresent && NfcCard.presence(nfc, features) != "No" -> NfcCard.presence(nfc, features)
        !nfc.adapterPresent -> "Not present"
        nfc.enabled == true -> "Present, enabled"
        nfc.enabled == false -> "Present, disabled"
        else -> "Present"
    }

    private fun processor(cpu: CpuSnapshot): String {
        val make = cpu.make?.trim().orEmpty()
        val model = cpu.model?.trim().orEmpty()
        val name = when {
            model.isEmpty() -> make
            make.isEmpty() || model.startsWith(make, ignoreCase = true) -> model
            else -> "$make $model"
        }
        val cores = if (cpu.coreCount == 1) "1 core" else "${cpu.coreCount} cores"
        return if (name.isEmpty()) cores else "$name · $cores"
    }
}
