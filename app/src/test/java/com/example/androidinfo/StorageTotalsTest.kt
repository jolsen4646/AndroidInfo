package com.example.androidinfo

import com.example.androidinfo.data.providers.SpaceUsage
import com.example.androidinfo.data.providers.StorageSnapshot
import com.example.androidinfo.data.providers.VolumeSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StorageTotalsTest {
    private val gb = 1024L * 1024 * 1024

    private fun snapshot(
        deviceCapacity: Long? = 128 * gb,
        data: SpaceUsage? = SpaceUsage(110 * gb, 40 * gb),
        volumes: List<VolumeSnapshot> = emptyList(),
    ) = StorageSnapshot(
        deviceCapacitySupported = deviceCapacity != null,
        deviceCapacityBytes = deviceCapacity,
        data = data,
        system = SpaceUsage(4 * gb, 1 * gb),
        dataFilesystem = "f2fs",
        encryption = "Encrypted",
        hardwareMake = null,
        hardwareModel = null,
        hardwareType = null,
        volumes = volumes,
    )

    private fun volume(space: SpaceUsage?, emulated: Boolean) = VolumeSnapshot(
        title = if (emulated) "Internal shared storage" else "SD card",
        space = space,
        path = "/storage/x",
        filesystem = null,
        state = if (space != null) "mounted" else "unmounted",
        primary = emulated,
        removable = !emulated,
        emulated = emulated,
        uuid = null,
    )

    @Test
    fun internalOnly_usesMeasuredDataPartition_andKeepsAdvertisedApart() {
        val totals = snapshot().totals()!!
        assertEquals(110 * gb, totals.totalBytes)
        assertEquals(40 * gb, totals.freeBytes)
        assertEquals(70 * gb, totals.usedBytes)
        assertEquals(128 * gb, totals.advertisedBytes)
        assertEquals(1, totals.deviceCount)
        assertEquals(0, totals.removableCount)
    }

    @Test
    fun withoutDeviceCapacity_thereIsNoAdvertisedFigure() {
        val totals = snapshot(deviceCapacity = null).totals()!!
        assertEquals(110 * gb, totals.totalBytes)
        assertNull(totals.advertisedBytes)
    }

    @Test
    fun unreadableDataPartition_fallsBackToDeviceCapacity() {
        val totals = snapshot(data = null).totals()!!
        assertEquals(128 * gb, totals.totalBytes)
        assertEquals(0L, totals.freeBytes)
    }

    @Test
    fun emulatedSharedStorage_isNotCountedTwice() {
        val shared = volume(SpaceUsage(110 * gb, 40 * gb), emulated = true)
        val totals = snapshot(volumes = listOf(shared)).totals()!!
        assertEquals(110 * gb, totals.totalBytes)
        assertEquals(40 * gb, totals.freeBytes)
        assertEquals(1, totals.deviceCount)
    }

    @Test
    fun removableVolumes_areAddedToInternal() {
        val totals = snapshot(
            volumes = listOf(
                volume(SpaceUsage(110 * gb, 40 * gb), emulated = true),
                volume(SpaceUsage(64 * gb, 10 * gb), emulated = false),
                volume(SpaceUsage(32 * gb, 32 * gb), emulated = false),
            ),
        ).totals()!!
        assertEquals((110 + 64 + 32) * gb, totals.totalBytes)
        assertEquals((40 + 10 + 32) * gb, totals.freeBytes)
        assertEquals((128 + 64 + 32) * gb, totals.advertisedBytes)
        assertEquals(3, totals.deviceCount)
        assertEquals(2, totals.removableCount)
    }

    @Test
    fun unmountedOrEmptyVolumes_areIgnored() {
        val totals = snapshot(
            volumes = listOf(volume(null, emulated = false), volume(SpaceUsage(0, 0), emulated = false)),
        ).totals()!!
        assertEquals(110 * gb, totals.totalBytes)
        assertEquals(1, totals.deviceCount)
    }

    @Test
    fun nothingReadable_givesNoTotals() {
        assertNull(snapshot(deviceCapacity = null, data = null).totals())
    }
}
