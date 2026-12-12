package com.example.androidinfo.data.readers

import android.annotation.SuppressLint
import android.content.Context
import android.media.MediaDrm
import android.os.Build
import android.provider.Settings
import android.telephony.TelephonyManager
import com.example.androidinfo.data.PermissionGroup
import com.example.androidinfo.data.SysFs
import com.example.androidinfo.data.guarded
import java.net.NetworkInterface
import java.util.UUID

/**
 * Values that identify the device, a boot or this app's install. A field is null when this
 * device or Android version did not give it to the app; nothing here is derived or guessed.
 */
data class IdentifiersSnapshot(
    /** The name the user gave the device in Settings. */
    val deviceName: String?,
    /** Readable only before Android 8. */
    val serial: String?,
    /** Readable only before Android 10, and only with the Phone permission. */
    val imei: String?,
    /** Readable only before Android 10, and only with the Phone permission. */
    val simSerial: String?,
    /** Reported by the system only up to Android 10. */
    val wifiMac: String?,
    /** Present only where the kernel exposes it to apps. */
    val socSerial: String?,
    /** The kernel's ID for the current boot. */
    val bootId: String?,
    val bootCount: Int?,
    /** Different for every app (signing key) and user since Android 8. */
    val androidId: String?,
    /** Different for every app since Android 8. Hex. */
    val widevineId: String?,
)

// HardwareIds: showing identifiers is this reader's purpose; nothing is sent anywhere by the app.
@SuppressLint("HardwareIds")
object IdentifierReader {
    private val WIDEVINE = UUID.fromString("edef8ba9-79d6-4ace-a3c8-27dcd51d21ed")
    private const val PLACEHOLDER_MAC = "02:00:00:00:00:00"

    /** Opening a DRM session is slow and the value never changes, so it is read once. */
    private val widevineId: String? by lazy { readWidevineId() }

    fun read(context: Context): IdentifiersSnapshot {
        val resolver = context.contentResolver
        val phone = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q && PermissionReader.granted(context, PermissionGroup.PHONE)
        val telephony = if (phone) context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager else null
        return IdentifiersSnapshot(
            deviceName = text(guarded { Settings.Global.getString(resolver, "device_name") })
                ?: text(guarded { Settings.Secure.getString(resolver, "bluetooth_name") }),
            serial = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
                @Suppress("DEPRECATION") // The field is the only source on the versions that still report it.
                text(guarded { Build.SERIAL })?.takeIf { it != Build.UNKNOWN }
            } else {
                null
            },
            imei = telephony?.let { text(guarded { imei(it) }) },
            simSerial = telephony?.let { text(guarded { simSerial(it) }) },
            wifiMac = guarded { wifiMac() },
            socSerial = text(SysFs.readTextOrNull("/sys/devices/soc0/serial_number")),
            bootId = text(SysFs.readTextOrNull("/proc/sys/kernel/random/boot_id")),
            bootCount = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                guarded { Settings.Global.getInt(resolver, Settings.Global.BOOT_COUNT) }
            } else {
                null
            },
            androidId = text(guarded { Settings.Secure.getString(resolver, Settings.Secure.ANDROID_ID) }),
            widevineId = widevineId,
        )
    }

    private fun text(value: String?): String? = value?.trim()?.ifEmpty { null }

    @SuppressLint("MissingPermission") // Only called once the Phone permission is granted.
    @Suppress("DEPRECATION") // deviceId is the only call before API 26; both work only below Android 10.
    private fun imei(telephony: TelephonyManager): String? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) telephony.imei else telephony.deviceId

    // Lint names the privileged permission Android 10 demands; this runs only below Android 10,
    // where the ordinary Phone permission is enough, and only once that is granted.
    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    private fun simSerial(telephony: TelephonyManager): String? = telephony.simSerialNumber

    /** The hardware address of the Wi-Fi interface, or null where Android hides it (11 and later). */
    private fun wifiMac(): String? {
        val bytes = NetworkInterface.getByName("wlan0")?.hardwareAddress ?: return null
        return bytes.joinToString(":") { "%02x".format(it) }.takeIf { it != PLACEHOLDER_MAC }
    }

    private fun readWidevineId(): String? {
        if (guarded { MediaDrm.isCryptoSchemeSupported(WIDEVINE) } != true) return null
        val drm = guarded { MediaDrm(WIDEVINE) } ?: return null
        try {
            val bytes = guarded { drm.getPropertyByteArray(MediaDrm.PROPERTY_DEVICE_UNIQUE_ID) } ?: return null
            return bytes.joinToString("") { "%02x".format(it) }.ifEmpty { null }
        } finally {
            guarded {
                @Suppress("DEPRECATION") // release() is the only way to free it before API 28.
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) drm.close() else drm.release()
            }
        }
    }
}
