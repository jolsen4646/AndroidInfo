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

/** Storage devices and volumes. Polled once a second so hot-plugged media appears. */
object StorageInfoProvider {
    fun load(context: Context): InfoSection {
        val groups = mutableListOf(internalGroup(context), hardwareGroup())
        val appDirs = guarded { context.getExternalFilesDirs(null).filterNotNull() }.orEmpty()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            val storageManager = context.getSystemService(Context.STORAGE_SERVICE) as StorageManager
            val volumes = guarded { storageManager.storageVolumes }.orEmpty()
            volumes.mapTo(groups) { volumeGroup(context, it, appDirs) }
        } else {
            appDirs.mapIndexedTo(groups) { index, dir -> legacyVolumeGroup(dir, primary = index == 0) }
        }
        return InfoSection("storage", "Storage", groups)
    }

    /**
     * Android 6 has no public volume list. Each mounted shared or removable volume does give
     * this app a directory, so volumes are derived from those.
     */
    private fun legacyVolumeGroup(appDir: File, primary: Boolean): InfoGroup {
        val root = File(appDir.path.substringBefore("/Android/data/"))
        val removable = guarded { Environment.isExternalStorageRemovable(appDir) } ?: false
        return group("Volume: ${if (removable) "Removable storage" else "Shared storage"}") {
            usage("Space", root)?.let(::item)
            row("Path") { root.path }
            rowIfPresent("Filesystem") { filesystemOf(root.path) }
            row("State") { Environment.getExternalStorageState(appDir) }
            row("Primary") { yesNo(primary) }
            row("Removable") { yesNo(removable) }
            row("Emulated") { yesNo(Environment.isExternalStorageEmulated(appDir)) }
        }
    }

    private fun internalGroup(context: Context): InfoGroup = group("Internal storage") {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            row("Capacity (device)") {
                val stats = context.getSystemService(Context.STORAGE_STATS_SERVICE) as StorageStatsManager
                Formatters.bytes(stats.getTotalBytes(StorageManager.UUID_DEFAULT))
            }
        }
        usage("Data partition", Environment.getDataDirectory())?.let(::item)
        usage("System partition", Environment.getRootDirectory())?.let(::item)
        row("Filesystem (/data)") { filesystemOf("/data") }
        row("Encryption") { encryptionStatus(context) }
    }

    /** Make/model of the flash chip. sysfs is normally SELinux-blocked, hence best-effort. */
    private fun hardwareGroup(): InfoGroup = group("Storage hardware") {
        val ufs = listOf("sda", "sdb", "sdc").firstOrNull { File("/sys/block/$it").exists() }
        val emmc = listOf("mmcblk0", "mmcblk1").firstOrNull { File("/sys/block/$it").exists() }
        val vendor = ufs?.let { SysFs.readTextOrNull("/sys/block/$it/device/vendor") }
            ?: emmc?.let { SysFs.readTextOrNull("/sys/block/$it/device/manfid") }?.let { "Manufacturer ID $it" }
        val model = ufs?.let { SysFs.readTextOrNull("/sys/block/$it/device/model") }
            ?: emmc?.let { SysFs.readTextOrNull("/sys/block/$it/device/name") }

        row("Make") { vendor ?: NOT_EXPOSED }
        row("Model") { model ?: NOT_EXPOSED }
        row("Type") {
            when {
                ufs != null -> "UFS / SCSI ($ufs)"
                emmc != null -> "eMMC ($emmc)"
                else -> NOT_EXPOSED
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.N)
    private fun volumeGroup(context: Context, volume: StorageVolume, appDirs: List<File>): InfoGroup {
        val title = guarded { volume.getDescription(context) } ?: "Volume"
        return group("Volume: $title") {
            volumeDirectory(volume, appDirs)?.let { dir ->
                usage("Space", dir)?.let(::item)
                rowIfPresent("Path") { dir.path }
                rowIfPresent("Filesystem") { filesystemOf(dir.path) }
            }
            row("State") { volume.state }
            row("Primary") { yesNo(volume.isPrimary) }
            row("Removable") { yesNo(volume.isRemovable) }
            row("Emulated") { yesNo(volume.isEmulated) }
            rowIfPresent("UUID") { volume.uuid }
        }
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

    private fun usage(label: String, directory: File): InfoItem? = guarded {
        val stat = StatFs(directory.path)
        val total = stat.totalBytes
        if (total <= 0) return@guarded null
        val used = total - stat.availableBytes
        InfoItem(
            label,
            "${Formatters.bytes(used)} used of ${Formatters.bytes(total)}\n" +
                "${Formatters.bytes(stat.availableBytes)} free",
            (used.toFloat() / total).coerceIn(0f, 1f),
        )
    }

    /** Filesystem type of the longest mount point that contains [path]. */
    private fun filesystemOf(path: String): String? =
        SysFs.readLinesOrNull("/proc/self/mounts").orEmpty()
            .map { it.split(' ') }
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
