package com.example.androidinfo.data.readers

import android.app.KeyguardManager
import android.content.Context
import android.media.MediaDrm
import android.os.Build
import android.provider.Settings
import com.example.androidinfo.data.AppLog
import com.example.androidinfo.data.guarded
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

/** Widevine properties as the DRM plugin reports them. Null means the plugin did not answer. */
data class WidevineSnapshot(
    val securityLevel: String?,
    val version: String?,
    val vendor: String?,
    val systemId: String?,
    val hdcpLevel: String?,
    val maxHdcpLevel: String?,
)

data class SecuritySnapshot(
    val deviceSecure: Boolean?,
    val developerOptions: Boolean?,
    val usbDebugging: Boolean?,
    /** Debugging over Wi-Fi; null before API 30, where it does not exist, or if the device will not say. */
    val wirelessDebugging: Boolean?,
    /** Null when the device has no Widevine DRM. */
    val widevine: WidevineSnapshot?,
    /** A `su` binary was found; a hint of root, not proof either way. */
    val suBinaryFound: Boolean,
    /** System properties and SELinux mode; null where the device will not tell an app. */
    val verifiedBootState: String?,
    val bootloaderLocked: String?,
    val selinuxMode: String?,
    /**
     * Whether the USB configuration includes ADB, from a system property. Some Android 17 builds
     * tell apps that developer options and USB debugging are off whatever their real state, so
     * this is the evidence that survives. Null where the property cannot be read.
     */
    val usbAdbActive: Boolean? = null,
)

object SecurityReader {
    private val WIDEVINE = UUID.fromString("edef8ba9-79d6-4ace-a3c8-27dcd51d21ed")
    private val suPaths = listOf("/system/bin/su", "/system/xbin/su", "/sbin/su", "/su/bin/su", "/vendor/bin/su")

    /** Fixed until reboot, and each costs a process launch or a DRM session, so read once. */
    private val widevine: WidevineSnapshot? by lazy { readWidevine() }
    private val verifiedBootState: String? by lazy { systemProperty("ro.boot.verifiedbootstate") }
    private val bootloaderLocked: String? by lazy { systemProperty("ro.boot.flash.locked") }
    private val selinuxMode: String? by lazy {
        // Where apps may not ask, the command prints an error instead; keep only a real answer.
        run("getenforce")?.takeIf { it in setOf("Enforcing", "Permissive", "Disabled") }
    }

    fun read(context: Context): SecuritySnapshot = snapshot(context).also { security ->
        // Seen on a Pixel 10: the build answers "off" to apps whatever the real setting.
        if (security.usbDebugging == false && security.usbAdbActive == true) {
            AppLog.once(
                "usb-debugging-hidden", AppLog.Level.WARN,
                "Settings report USB debugging off but the USB configuration includes adb: " +
                    "this Android build hides the setting from apps",
            )
        }
    }

    private fun snapshot(context: Context): SecuritySnapshot = SecuritySnapshot(
        deviceSecure = guarded {
            (context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager).isDeviceSecure
        },
        developerOptions = globalFlag(context, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED),
        usbDebugging = globalFlag(context, Settings.Global.ADB_ENABLED),
        // The key has no public constant, but is readable by name.
        wirelessDebugging = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) globalFlag(context, "adb_wifi_enabled") else null,
        widevine = widevine,
        suBinaryFound = suPaths.any { guarded { File(it).exists() } == true },
        verifiedBootState = verifiedBootState,
        bootloaderLocked = bootloaderLocked,
        selinuxMode = selinuxMode,
        usbAdbActive = usbConfig()?.split(',')?.contains("adb"),
    )

    private fun globalFlag(context: Context, name: String): Boolean? =
        guarded { Settings.Global.getInt(context.contentResolver, name, 0) }?.let { it != 0 } // Unset means off.

    /** The active USB functions, e.g. "mtp,adb"; the persisted setting where the live one is not readable. */
    private fun usbConfig(): String? =
        (run("getprop", "sys.usb.config") ?: run("getprop", "persist.sys.usb.config"))?.takeIf { " " !in it && it.length <= 64 }

    private fun readWidevine(): WidevineSnapshot? {
        if (guarded { MediaDrm.isCryptoSchemeSupported(WIDEVINE) } != true) return null
        val drm = guarded { MediaDrm(WIDEVINE) } ?: return null
        try {
            fun property(name: String) = guarded { drm.getPropertyString(name) }?.trim()?.ifEmpty { null }
            return WidevineSnapshot(
                securityLevel = property("securityLevel"),
                version = property(MediaDrm.PROPERTY_VERSION),
                vendor = property(MediaDrm.PROPERTY_VENDOR),
                systemId = property("systemId"),
                hdcpLevel = property("hdcpLevel"),
                maxHdcpLevel = property("maxHdcpLevel"),
            )
        } finally {
            guarded {
                @Suppress("DEPRECATION") // release() is the only way to free it before API 28.
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) drm.close() else drm.release()
            }
        }
    }

    private fun systemProperty(name: String): String? = run("getprop", name)?.takeIf { it.length <= 16 && " " !in it }

    /** First line of a command's output; null if it fails, prints nothing, or takes too long. */
    private fun run(vararg command: String): String? = guarded {
        val process = ProcessBuilder(*command).redirectErrorStream(true).start()
        try {
            val line = process.inputStream.bufferedReader().use { it.readLine() }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) process.waitFor(1, TimeUnit.SECONDS)
            line?.trim()?.ifEmpty { null }
        } finally {
            process.destroy()
        }
    }
}
