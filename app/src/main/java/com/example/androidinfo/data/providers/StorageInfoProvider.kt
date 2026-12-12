package com.example.androidinfo.data.providers

import android.app.admin.DevicePolicyManager
import android.app.usage.StorageStatsManager
import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.storage.StorageManager
import android.os.storage.StorageVolume
import androidx.annotation.RequiresApi
import com.example.androidinfo.data.Formatters
import com.example.androidinfo.data.InfoGroup
import com.example.androidinfo.data.InfoItem
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.NOT_EXPOSED
import com.example.androidinfo.data.SysFs
import com.example.androidinfo.data.group
import com.example.androidinfo.data.guarded
import com.example.androidinfo.data.yesNo
import java.io.File

/** Size of one filesystem. */
data class SpaceUsage(val totalBytes: Long, val availableBytes: Long) {
    val usedBytes: Long get() = totalBytes - availableBytes
    val usedFraction: Float get() = (usedBytes.toFloat() / totalBytes).coerceIn(0f, 1f)
}

data class VolumeSnapshot(
    val title: String,
    /** Null when the volume is not mounted or its size could not be read. */
    val space: SpaceUsage?,
    val path: String?,
    val filesystem: String?,
    val state: String?,
    val primary: Boolean,
    val removable: Boolean,
    /** Emulated volumes are a view of the internal data partition, not separate storage. */
    val emulated: Boolean,
    val uuid: String?,
)

/**
 * Capacity summed over every physical storage device. [totalBytes] is measured, usable space;
 * [advertisedBytes] is the size the device is sold as, when Android reports one.
 */
data class StorageTotals(
    val totalBytes: Long,
    val freeBytes: Long,
    val advertisedBytes: Long?,
    val deviceCount: Int,
    val removableCount: Int,
) {
    val usedBytes: Long get() = totalBytes - freeBytes
    val usedFraction: Float get() = (usedBytes.toFloat() / totalBytes).coerceIn(0f, 1f)
}

/** One reading of storage state. Every card that shows storage is built from the same reading. */
data class StorageSnapshot(
    /** False before API 26, where the full device capacity cannot be queried. */
    val deviceCapacitySupported: Boolean,
    val deviceCapacityBytes: Long?,
    val data: SpaceUsage?,
    val system: SpaceUsage?,
    val dataFilesystem: String?,
    val encryption: String?,
    val hardwareMake: String?,
    val hardwareModel: String?,
    val hardwareType: String?,
    val volumes: List<VolumeSnapshot>,
) {
    /**
     * Internal storage plus every mounted volume that is separate hardware (SD card, USB
     * drive). Emulated volumes are skipped: they live on the internal data partition and
     * would be counted twice. Null when not even the internal size is known.
     */
    fun totals(): StorageTotals? {
        // Measured size of the user-data partition. The capacity Android reports for the whole
        // device is rounded up to a standard size, so it is kept apart as the advertised figure.
        val advertised = deviceCapacityBytes?.takeIf { it > 0 }
        val internalTotal = data?.totalBytes ?: advertised
        val separate = volumes.filter { !it.emulated }.mapNotNull { it.space }.filter { it.totalBytes > 0 }
        val internalCount = if (internalTotal != null) 1 else 0
        if (internalCount + separate.size == 0) return null
        return StorageTotals(
            totalBytes = (internalTotal ?: 0L) + separate.sumOf { it.totalBytes },
            freeBytes = (data?.availableBytes ?: 0L) + separate.sumOf { it.availableBytes },
            advertisedBytes = advertised?.let { it + separate.sumOf { volume -> volume.totalBytes } },
            deviceCount = internalCount + separate.size,
            removableCount = separate.size,
        )
    }
}

/** Storage devices and volumes. Polled once a second so hot-plugged media appears. */
object StorageInfoProvider {
    fun read(context: Context): StorageSnapshot {
        val capacitySupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
        val ufs = listOf("sda", "sdb", "sdc").firstOrNull { File("/sys/block/$it").exists() }
        val emmc = listOf("mmcblk0", "mmcblk1").firstOrNull { File("/sys/block/$it").exists() }
        val mounts = SysFs.readLinesOrNull("/proc/self/mounts").orEmpty().map { it.split(' ') }
        val appDirs = guarded { context.getExternalFilesDirs(null).filterNotNull() }.orEmpty()

        val volumes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            val storageManager = context.getSystemService(Context.STORAGE_SERVICE) as StorageManager
            guarded { storageManager.storageVolumes }.orEmpty().map { volume(context, it, appDirs, mounts) }
        } else {
            appDirs.mapIndexed { index, dir -> legacyVolume(dir, primary = index == 0, mounts) }
        }

        return StorageSnapshot(
            deviceCapacitySupported = capacitySupported,
            deviceCapacityBytes = if (capacitySupported) guarded { deviceCapacity(context) } else null,
            data = spaceOf(Environment.getDataDirectory()),
            system = spaceOf(Environment.getRootDirectory()),
            dataFilesystem = filesystemOf("/data", mounts),
            encryption = guarded { encryptionStatus(context) },
            // Make/model of the flash chip. sysfs is normally SELinux-blocked, hence best-effort.
            hardwareMake = ufs?.let { SysFs.readTextOrNull("/sys/block/$it/device/vendor") }
                ?: emmc?.let { SysFs.readTextOrNull("/sys/block/$it/device/manfid") }?.let { "Manufacturer ID $it" },
            hardwareModel = ufs?.let { SysFs.readTextOrNull("/sys/block/$it/device/model") }
                ?: emmc?.let { SysFs.readTextOrNull("/sys/block/$it/device/name") },
            hardwareType = when {
                ufs != null -> "UFS / SCSI ($ufs)"
                emmc != null -> "eMMC ($emmc)"
                else -> null
            },
            volumes = volumes,
        )
    }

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

    @RequiresApi(Build.VERSION_CODES.O)
    private fun deviceCapacity(context: Context): Long {
        val stats = context.getSystemService(Context.STORAGE_STATS_SERVICE) as StorageStatsManager
        return stats.getTotalBytes(StorageManager.UUID_DEFAULT)
    }

    @RequiresApi(Build.VERSION_CODES.N)
    private fun volume(
        context: Context,
        volume: StorageVolume,
        appDirs: List<File>,
        mounts: List<List<String>>,
    ): VolumeSnapshot {
        val directory = volumeDirectory(volume, appDirs)
        return VolumeSnapshot(
            title = guarded { volume.getDescription(context) } ?: "Volume",
            space = directory?.let(::spaceOf),
            path = directory?.path,
            filesystem = directory?.let { filesystemOf(it.path, mounts) },
            state = guarded { volume.state },
            primary = volume.isPrimary,
            removable = volume.isRemovable,
            emulated = volume.isEmulated,
            uuid = volume.uuid,
        )
    }

    /**
     * Android 6 has no public volume list. Each mounted shared or removable volume does give
     * this app a directory, so volumes are derived from those.
     */
    private fun legacyVolume(appDir: File, primary: Boolean, mounts: List<List<String>>): VolumeSnapshot {
        val root = File(appDir.path.substringBefore("/Android/data/"))
        val removable = guarded { Environment.isExternalStorageRemovable(appDir) } ?: false
        return VolumeSnapshot(
            title = if (removable) "Removable storage" else "Shared storage",
            space = spaceOf(root),
            path = root.path,
            filesystem = filesystemOf(root.path, mounts),
            state = guarded { Environment.getExternalStorageState(appDir) },
            primary = primary,
            removable = removable,
            emulated = guarded { Environment.isExternalStorageEmulated(appDir) } ?: false,
            uuid = null,
        )
    }

    @RequiresApi(Build.VERSION_CODES.N)
    private fun volumeDirectory(volume: StorageVolume, appDirs: List<File>): File? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            guarded { volume.directory }?.let { return it }
        }
        // Before API 30 there is no direct accessor: fall back to this app's directory on the
        // volume. The primary volume has no UUID and is always the first app directory.
        val uuid = volume.uuid
        val appDir = if (uuid == null) {
            appDirs.firstOrNull().takeIf { volume.isPrimary }
        } else {
            appDirs.firstOrNull { it.path.contains(uuid) }
        }
        // Report the volume root, not this app's private folder inside it.
        return appDir?.let { File(it.path.substringBefore("/Android/data/")) }
    }

    private fun spaceOf(directory: File): SpaceUsage? = guarded {
        val stat = StatFs(directory.path)
        val total = stat.totalBytes
        if (total <= 0) null else SpaceUsage(total, stat.availableBytes)
    }

    /** Filesystem type of the longest mount point that contains [path]. */
    private fun filesystemOf(path: String, mounts: List<List<String>>): String? =
        mounts
            .filter { it.size >= 3 && (path == it[1] || path.startsWith(it[1].trimEnd('/') + "/")) }
            .maxByOrNull { it[1].length }
            ?.get(2)

    private fun encryptionStatus(context: Context): String {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        return when (dpm.storageEncryptionStatus) {
            DevicePolicyManager.ENCRYPTION_STATUS_UNSUPPORTED -> "Unsupported"
            DevicePolicyManager.ENCRYPTION_STATUS_INACTIVE -> "Not encrypted"
            DevicePolicyManager.ENCRYPTION_STATUS_ACTIVATING -> "Encrypting"
            DevicePolicyManager.ENCRYPTION_STATUS_ACTIVE -> "Encrypted"
            DevicePolicyManager.ENCRYPTION_STATUS_ACTIVE_DEFAULT_KEY -> "Encrypted (default key)"
            DevicePolicyManager.ENCRYPTION_STATUS_ACTIVE_PER_USER -> "Encrypted (file-based, per user)"
            else -> "Unknown"
        }
    }
}
