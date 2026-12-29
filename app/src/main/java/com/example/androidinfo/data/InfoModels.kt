package com.example.androidinfo.data

/** Shown when Android has no public way for an app to read the value. */
const val NOT_EXPOSED = "Not exposed by Android"

/** Shown when the API exists but returned nothing (or failed) on this device. */
const val UNAVAILABLE = "Unavailable"

/** What tapping a row does. */
sealed interface InfoAction {
    /** True for actions that ask Android for a permission. */
    val permission: Boolean get() = this is RequestPermission

    data object ShowNfcAntenna : InfoAction

    /** Waits for an NFC card and shows what it says. */
    data object TestNfc : InfoAction

    /** Sends one of the tests to a receipt printer. */
    data class TestPrint(val name: String, val target: PrinterTarget, val job: PrintJob) : InfoAction

    /** A test that takes over the screen, or shows a dialog, until it is closed. One runs at a time. */
    sealed interface DeviceTest : InfoAction {
        /** For the log. */
        val kind: String

        /** What Android has to allow before the test can open. Asked for when it is tapped. */
        val needs: PermissionGroup? get() = null
    }

    /** Shows on every display which one it is. */
    data object IdentifyDisplays : DeviceTest {
        override val kind get() = "identify displays"
    }

    /** Shows one pattern after another, each on every display at once. */
    data object TestPatterns : DeviceTest {
        override val kind get() = "patterns"
    }

    data class TestTouch(val displayId: Int) : DeviceTest {
        override val kind get() = "touch"
    }

    /** Plays a tone whose side, pitch and volume can be changed while it sounds. */
    data object TestSpeaker : DeviceTest {
        override val kind get() = "speaker"
    }

    /** Shows how loud the microphone's sound is. */
    data object TestMicrophone : DeviceTest {
        override val kind get() = "microphone"
        override val needs get() = PermissionGroup.MICROPHONE
    }

    /** Shows the keys that are pressed and the text a scanner types. */
    data object TestKeys : DeviceTest {
        override val kind get() = "keys"
    }

    /** Shows the live picture of one camera. */
    data class TestCamera(val cameraId: String) : DeviceTest {
        override val kind get() = "camera"
        override val needs get() = PermissionGroup.CAMERA
    }

    /** Switches the light of one camera on and off. */
    data class TestFlashlight(val cameraId: String) : DeviceTest {
        override val kind get() = "flashlight"
    }

    /** Shows what every sensor reports, as it changes. */
    data object TestSensors : DeviceTest {
        override val kind get() = "sensors"
    }

    /** Vibrates in a pattern, strength and frequency that can be changed meanwhile, as far as the motor allows. */
    data object TestVibration : DeviceTest {
        override val kind get() = "vibration"
    }

    /** Opens Android's print dialog with a test page. */
    data object PrintTestPage : InfoAction

    /** Asks for one of the groups listed in AppPermissions.kt. */
    data class RequestPermission(val group: PermissionGroup) : InfoAction
}

/** What a receipt printer is sent: the logo as text or as a raster image, or the command that opens a cash drawer. */
enum class PrintJob(val title: String) {
    TEXT("Print text test"),
    IMAGE("Print image test"),
    DRAWER("Open cash drawer"),
}

/** How to reach a receipt printer. For connecting only: never shown or logged. */
sealed interface PrinterTarget {
    data class Bluetooth(val address: String) : PrinterTarget
    data class Usb(val path: String) : PrinterTarget
}

enum class PermissionState {
    GRANTED,
    NOT_GRANTED,

    /** Refused with "don't ask again": Android will not show the dialog, only Settings can allow it. */
    BLOCKED,
}

/**
 * What stands between a row and its value: the permission's [state], the [action] that asks
 * for it, and the [access] it is called in the prompt ("location", "phone").
 */
data class Gate(val state: PermissionState?, val action: InfoAction, val access: String) {
    val open: Boolean get() = state == PermissionState.GRANTED

    /** The text a row shows in place of its value until the permission is granted. */
    val prompt: String
        get() = if (state == PermissionState.BLOCKED) "Blocked in Settings — tap to open" else "Tap to allow $access access"
}

/**
 * One row. [fraction] (0..1) adds a usage bar under the row; [action] makes the row tappable.
 */
data class InfoItem(
    val label: String,
    val value: String,
    val fraction: Float? = null,
    val action: InfoAction? = null,
)

data class InfoGroup(val title: String?, val items: List<InfoItem>)

data class InfoSection(val id: String, val title: String, val groups: List<InfoGroup>)

/**
 * Collects rows for a group. Every value is computed inside its own guard so that a single
 * failing or missing API degrades to [UNAVAILABLE] instead of blanking the section.
 */
class GroupBuilder {
    val items = mutableListOf<InfoItem>()

    fun row(label: String, fraction: Float? = null, value: () -> Any?) {
        val text = guarded(value)?.toString()?.trim().orEmpty()
        items += InfoItem(label, text.ifEmpty { UNAVAILABLE }, fraction?.coerceIn(0f, 1f))
    }

    /** Adds the row only when the value is present; for optional, device-specific extras. */
    fun rowIfPresent(label: String, value: () -> Any?) {
        val text = guarded(value)?.toString()?.trim().orEmpty()
        if (text.isNotEmpty()) items += InfoItem(label, text)
    }

    /**
     * A row whose value needs a permission. Granted: an ordinary row with the real value.
     * Otherwise, the same label with a prompt, and tapping it asks for the permission. Every
     * gated row goes through here, so granting a permission turns all of its rows at once.
     */
    fun gatedRow(label: String, gate: Gate, value: () -> Any?) {
        if (gate.open) row(label, value = value) else items += InfoItem(label, gate.prompt, action = gate.action)
    }

    fun item(item: InfoItem) {
        items += item
    }
}

inline fun group(title: String? = null, build: GroupBuilder.() -> Unit): InfoGroup =
    InfoGroup(title, GroupBuilder().apply(build).items)

/** Runs [block], returning null on any failure (SecurityException, missing hidden API, ...). */
fun <T> guarded(block: () -> T?): T? = try {
    block()
} catch (t: Throwable) {
    AppLog.swallowed(t)
    null
}

fun yesNo(value: Boolean): String = if (value) "Yes" else "No"
