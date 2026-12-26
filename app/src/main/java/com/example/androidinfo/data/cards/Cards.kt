package com.example.androidinfo.data.cards

import com.example.androidinfo.data.AppLog
import com.example.androidinfo.data.DeviceReadings
import com.example.androidinfo.data.Gates
import com.example.androidinfo.data.InfoAction
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.PermissionGroup
import com.example.androidinfo.data.UNAVAILABLE
import com.example.androidinfo.data.group

/**
 * Builds every card, in display order, from one set of readings. Cards are pure formatting:
 * they never read the system themselves, so a value shown in several cards is read once and
 * cannot differ between them.
 */
object Cards {
    /**
     * The permission groups some row is still waiting for. The "Allow all" button asks for exactly
     * these, so it is there while any row prompts and gone once none does.
     */
    fun lockedGroups(sections: List<InfoSection>): Set<PermissionGroup> =
        sections.flatMapTo(LinkedHashSet()) { section ->
            section.groups.flatMap { it.items }.mapNotNull { (it.action as? InfoAction.RequestPermission)?.group }
        }

    fun build(r: DeviceReadings): List<InfoSection> {
        val build = r.build
        val live = r.live
        val static = r.static
        val gates = Gates(static.permissions)
        return listOfNotNull(
            safely("basics", "Basics") {
                BasicsCard.section(
                    build, live.cpu, live.memory, live.storage, live.battery, static.displays, static.nfc,
                    static.features, static.security,
                )
            },
            safely(HardwareTestsCard.ID, HardwareTestsCard.TITLE) { HardwareTestsCard.section(static, gates) },
            safely("device", "Device") { DeviceCard.section(build, static.system, live.uptimeMs) },
            // IDENTIFIERS-CARD: disabled, see the note in data/AppPermissions.kt.
            // card(r, "identifiers", IdentifiersCard.TITLE, static.identifiers, id = IdentifiersCard.ID) {
            //     IdentifiersCard.section(it, live.storage?.volumes, gates, build, live.uptimeMs, live.wallClockMs)
            // },
            safely("os", "Operating system") { OsCard.section(build, static.system) },
            card(r, "platform", "Platform components", static.platform) { PlatformCard.section(it, build) },
            card(r, "security", "Security", static.security) {
                SecurityCard.section(it, build, static.features, live.storage, live.wallClockMs)
            },
            card(r, "cpu", "CPU", live.cpu) { CpuCard.section(it, static.system) },
            card(r, "gpu", "GPU", static.gpu) { GpuCard.section(it, static.features, build) },
            card(r, "memory", "Memory", live.memory) { MemoryCard.section(it) },
            card(r, "storage", "Storage", live.storage) { StorageCard.section(it) },
            card(r, "displays", "Displays", static.displays) { DisplayCard.section(it) },
            card(r, "cameras", "Cameras", static.cameras) { CameraCard.section(it) },
            card(r, "audio", "Audio", static.audio) { AudioCard.section(it, static.features, build) },
            card(r, "codecs", "Media codecs", static.codecs) { CodecCard.section(it) },
            card(r, "input", "Input and haptics", static.input) { InputCard.section(it, static.features, build) },
            ScannerCard.section(static.features),
            card(r, PrinterCard.ID, PrinterCard.TITLE, static.printers) {
                PrinterCard.section(it, static.usb, static.bluetooth, gates, static.features)
            },
            card(r, UsbCard.ID, UsbCard.TITLE, static.usb) { UsbCard.section(it, static.features) },
            card(r, "biometrics", "Biometrics", static.biometrics) {
                BiometricCard.section(it, static.security, static.features, build)
            },
            card(r, "nfc", "NFC", static.nfc) { NfcCard.section(it, static.features, build) },
            // No adapter is an answer, not a failure; only a failed read is an error.
            r.error("bluetooth")?.let { errorSection(BluetoothCard.ID, BluetoothCard.TITLE, it) }
                ?: safely(BluetoothCard.ID, BluetoothCard.TITLE) {
                    BluetoothCard.section(static.bluetooth, gates, static.features, build)
                },
            card(r, "location", "Location", static.location) {
                LocationCard.section(it, live.sky, gates, static.features, build, live.wallClockMs)
            },
            card(r, "network", "Network", static.network) { NetworkCard.section(it, gates, build) },
            // No telephony service is an answer ("No"), not a failure; only a failed read is an error.
            r.error("cellular")?.let { errorSection(CellularCard.ID, CellularCard.TITLE, it) }
                ?: safely(CellularCard.ID, CellularCard.TITLE) {
                    CellularCard.section(static.cellular, gates, static.features, build)
                },
            card(r, "features", "Connectivity", static.features, id = "connectivity") {
                ConnectivityCard.section(it, static.wifi, static.satellite, static.network, build)
            },
            card(r, "battery", "Battery", live.battery) { BatteryCard.section(it, live.power) },
            card(r, "power", ThermalCard.TITLE, live.power, id = ThermalCard.ID) { ThermalCard.section(it, build) },
            card(r, "sensors", "Sensors", static.sensors) { SensorCard.section(it) },
            card(r, "features", "System features", static.features) { FeaturesCard.section(it) },
        )
    }

    /**
     * A card whose main reading failed still appears, carrying the reason, not a gap.
     * [reading] is the name the reading was taken under; [id] is the card's own id.
     */
    private inline fun <T : Any> card(
        r: DeviceReadings,
        reading: String,
        title: String,
        snapshot: T?,
        id: String = reading,
        crossinline section: (T) -> InfoSection,
    ): InfoSection =
        if (snapshot == null) errorSection(id, title, r.error(reading)) else safely(id, title) { section(snapshot) }

    private inline fun safely(id: String, title: String, section: () -> InfoSection): InfoSection = try {
        section()
    } catch (t: Throwable) {
        AppLog.once("card|$id|${t.javaClass.name}", AppLog.Level.ERROR, "Card '$id' could not be built", t)
        errorSection(id, title, "${t.javaClass.simpleName}: ${t.message}")
    }

    private fun errorSection(id: String, title: String, reason: String?): InfoSection =
        InfoSection(id, title, listOf(group { row("Error") { "$UNAVAILABLE: ${reason ?: "no reading"}" } }))
}
