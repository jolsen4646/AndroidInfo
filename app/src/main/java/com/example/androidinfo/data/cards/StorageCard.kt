package com.example.androidinfo.data.cards

import com.example.androidinfo.data.Formatters
import com.example.androidinfo.data.InfoGroup
import com.example.androidinfo.data.InfoItem
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.NOT_EXPOSED
import com.example.androidinfo.data.UNAVAILABLE
import com.example.androidinfo.data.group
import com.example.androidinfo.data.yesNo
import com.example.androidinfo.data.readers.SpaceUsage
import com.example.androidinfo.data.readers.StorageSnapshot
import com.example.androidinfo.data.readers.VolumeSnapshot

object StorageCard {
    fun section(storage: StorageSnapshot): InfoSection = InfoSection(
        id = "storage",
        title = "Storage",
        groups = listOf(
            group("Internal storage") {
                if (storage.deviceCapacitySupported) {
                    row("Capacity (device)") { storage.deviceCapacityBytes?.let(Formatters::storageBytes) }
                }
                storage.data?.let { item(usageItem("Data partition", it)) }
                storage.system?.let { item(usageItem("System partition", it)) }
                row("Filesystem (/data)") { storage.dataFilesystem }
                row("Encryption") { storage.encryption }
            },
            group("Storage hardware") {
                row("Make") { storage.hardwareMake ?: NOT_EXPOSED }
                row("Model") { storage.hardwareModel ?: NOT_EXPOSED }
                row("Type") { storage.hardwareType ?: NOT_EXPOSED }
            },
        ) + storage.volumes.map(::volumeGroup),
    )

    private fun volumeGroup(volume: VolumeSnapshot): InfoGroup = group("Volume: ${volume.title}") {
        volume.space?.let { item(usageItem("Space", it)) }
        rowIfPresent("Path") { volume.path }
        rowIfPresent("Filesystem") { volume.filesystem }
        row("State") { volume.state }
        row("Primary") { yesNo(volume.primary) }
        row("Removable") { yesNo(volume.removable) }
        row("Emulated") { yesNo(volume.emulated) }
        rowIfPresent("UUID") { volume.uuid }
    }

    private fun usageItem(label: String, space: SpaceUsage): InfoItem = InfoItem(
        label,
        "${Formatters.storageBytes(space.usedBytes)} used of ${Formatters.storageBytes(space.totalBytes)}\n" +
            "${Formatters.storageBytes(space.availableBytes)} free",
        space.usedFraction,
    )
}
