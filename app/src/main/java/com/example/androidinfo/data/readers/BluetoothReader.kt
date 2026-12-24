package com.example.androidinfo.data.readers

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.os.Build
import com.example.androidinfo.data.PermissionGroup
import com.example.androidinfo.data.guarded

data class PairedDeviceSnapshot(
    val name: String?,
    /** `BluetoothDevice.DEVICE_TYPE_*` (classic, LE or both). */
    val type: Int?,
    /** `BluetoothClass.Device.Major.*`: what kind of thing it is. */
    val majorClass: Int?,
    /** `BluetoothClass.getDeviceClass()`: the major class plus the details within it. */
    val deviceClass: Int? = null,
    /** For connecting to a printer only: never shown or logged. */
    val address: String? = null,
)

data class BluetoothSnapshot(
    val enabled: Boolean?,
    /** LE feature name to supported; null before API 26. */
    val leFeatures: List<Pair<String, Boolean>>?,
    /** Null before API 33, or when the device does not say. */
    val leAudio: Boolean?,
    /** These need the Nearby devices permission on Android 12+; null without it. */
    val name: String?,
    val pairedDevices: List<PairedDeviceSnapshot>?,
)

/** Every gated call is made only when the permission is held; lint cannot follow that through `allowed`. */
@SuppressLint("MissingPermission")
object BluetoothReader {
    /** Null when the device has no Bluetooth adapter. */
    fun read(context: Context): BluetoothSnapshot? {
        val adapter = (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter ?: return null
        val allowed = PermissionReader.granted(context, PermissionGroup.BLUETOOTH)
        return BluetoothSnapshot(
            enabled = guarded { adapter.isEnabled },
            leFeatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) guarded { leFeatures(adapter) } else null,
            leAudio = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                when (guarded { adapter.isLeAudioSupported }) {
                    BluetoothStatusCodes.FEATURE_SUPPORTED -> true
                    BluetoothStatusCodes.FEATURE_NOT_SUPPORTED -> false
                    else -> null
                }
            } else {
                null
            },
            name = if (allowed) guarded { adapter.name } else null,
            pairedDevices = if (allowed) {
                guarded {
                    adapter.bondedDevices?.map { device ->
                        PairedDeviceSnapshot(
                            name = guarded { device.name },
                            type = guarded { device.type },
                            majorClass = guarded { device.bluetoothClass?.majorDeviceClass },
                            deviceClass = guarded { device.bluetoothClass?.deviceClass },
                            address = guarded { device.address },
                        )
                    }?.sortedBy { it.name?.lowercase().orEmpty() }
                }
            } else {
                null
            },
        )
    }

    private fun leFeatures(adapter: BluetoothAdapter): List<Pair<String, Boolean>> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return emptyList()
        return listOf(
            "LE 2M PHY (faster)" to adapter.isLe2MPhySupported,
            "LE Coded PHY (long range)" to adapter.isLeCodedPhySupported,
            "LE extended advertising" to adapter.isLeExtendedAdvertisingSupported,
            "LE periodic advertising" to adapter.isLePeriodicAdvertisingSupported,
        )
    }

    /** `BluetoothStatusCodes` values, which are API 31+ as constants. */
    private object BluetoothStatusCodes {
        const val FEATURE_SUPPORTED = 10
        const val FEATURE_NOT_SUPPORTED = 11
    }
}
