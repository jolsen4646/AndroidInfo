package com.example.androidinfo.data.cards

import android.content.pm.PackageManager
import com.example.androidinfo.data.Gates
import com.example.androidinfo.data.InfoAction
import com.example.androidinfo.data.InfoGroup
import com.example.androidinfo.data.InfoItem
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.PermissionGroup
import com.example.androidinfo.data.PrintJob
import com.example.androidinfo.data.PrinterTarget
import com.example.androidinfo.data.StaticReadings
import com.example.androidinfo.data.group
import com.example.androidinfo.data.readers.AudioDeviceSnapshot
import com.example.androidinfo.data.readers.BluetoothSnapshot
import com.example.androidinfo.data.readers.CameraSnapshot
import com.example.androidinfo.data.readers.DisplaySnapshot
import com.example.androidinfo.data.readers.FeaturesSnapshot
import com.example.androidinfo.data.readers.InputSnapshot
import com.example.androidinfo.data.readers.VibratorSnapshot
import com.example.androidinfo.data.readers.NfcSnapshot
import com.example.androidinfo.data.readers.SensorSnapshot
import com.example.androidinfo.data.readers.UsbSnapshot

/**
 * Every hardware test, in one place. A test is offered only where its hardware is there. The card
 * holds buttons, not information, so ReportExporter leaves it out of the report.
 */
object HardwareTestsCard {
    const val ID = "tests"
    const val TITLE = "Hardware tests"

    fun section(static: StaticReadings, gates: Gates): InfoSection {
        val features = static.features
        return InfoSection(
            id = ID,
            title = TITLE,
            groups = listOf(
                InfoGroup("Displays", displays(static.displays.orEmpty(), features)),
                InfoGroup("Input and haptics", input(static.input)),
                InfoGroup("Sound", sound(static.audio?.devices.orEmpty(), gates)),
                InfoGroup("Cameras", cameras(static.cameras.orEmpty(), gates)),
                InfoGroup("NFC", nfc(static.nfc)),
                InfoGroup("Printers", printers(static.bluetooth, static.usb, features, gates)),
                InfoGroup("Sensors", sensors(static.sensors.orEmpty())),
            ).filter { it.items.isNotEmpty() },
        )
    }

    fun displays(displays: List<DisplaySnapshot>, features: FeaturesSnapshot?): List<InfoItem> {
        if (displays.isEmpty()) return emptyList()
        val several = displays.size > 1
        val shared = listOf(
            InfoItem("Identify displays", "Shows each display's number on it", action = InfoAction.IdentifyDisplays),
            InfoItem(
                "Test patterns",
                "Colours, gradients, grid and fine lines" + if (several) ", on all displays at once" else "",
                action = InfoAction.TestPatterns,
            ),
        )
        return shared + displays.mapNotNull { display ->
            val detail = when {
                // Android does not say whether a second display has touch.
                !display.isDefault -> "If this display has touch"
                features?.has(PackageManager.FEATURE_TOUCHSCREEN) != false -> "Finds places that do not respond"
                else -> return@mapNotNull null
            }
            val name = if (several) "Display ${display.id} (${display.name}): " else ""
            InfoItem("Touch test", name + detail, action = InfoAction.TestTouch(display.id))
        }
    }

    private fun input(input: InputSnapshot?): List<InfoItem> = listOfNotNull(
        InfoItem("Key and scanner test", "Shows each key pressed and what a scanner types", action = InfoAction.TestKeys),
        input?.vibrator?.takeIf { it.present }?.let { InfoItem("Vibration test", "Vibrates; you choose ${choices(it)}", action = InfoAction.TestVibration) },
    )

    private fun choices(vibrator: VibratorSnapshot): String = when {
        vibrator.frequencyRange != null -> "pattern, strength and frequency"
        vibrator.amplitudeControl == true -> "pattern and strength"
        else -> "the pattern"
    }

    fun sound(devices: List<AudioDeviceSnapshot>, gates: Gates): List<InfoItem> {
        val access = gates.of(PermissionGroup.MICROPHONE)
        return listOfNotNull(
            InfoItem("Speaker test", "Plays a tone; you choose side, pitch and volume", action = InfoAction.TestSpeaker)
                .takeIf { devices.any { it.output } },
            InfoItem("Microphone test", if (access.open) "Shows how loud it is" else access.prompt, action = InfoAction.TestMicrophone)
                .takeIf { devices.any(AudioCard::isMicrophone) },
        )
    }

    fun cameras(cameras: List<CameraSnapshot>, gates: Gates): List<InfoItem> {
        val access = gates.of(PermissionGroup.CAMERA)
        return cameras.flatMap { camera ->
            val name = CameraCard.name(camera)
            listOfNotNull(
                InfoItem("Camera preview", "$name: ${if (access.open) "Shows the live picture" else access.prompt}", action = InfoAction.TestCamera(camera.id)),
                InfoItem("Flashlight test", "$name: Switches its light on and off", action = InfoAction.TestFlashlight(camera.id))
                    .takeIf { camera.flash == true },
            )
        }
    }

    fun nfc(nfc: NfcSnapshot?): List<InfoItem> {
        if (nfc?.adapterPresent != true) return emptyList()
        val value = if (nfc.enabled == false) "Switch NFC on first" else "Tap, then hold a card to the device"
        return listOf(InfoItem("Test NFC reader", value, action = InfoAction.TestNfc))
    }

    /** Three tests for every receipt printer the app can reach, and Android's own print dialog. */
    fun printers(bluetooth: BluetoothSnapshot?, usb: UsbSnapshot?, features: FeaturesSnapshot?, gates: Gates): List<InfoItem> {
        val paired = bluetooth?.pairedDevices.orEmpty().filter(PrinterCard::isPrinter)
            .mapNotNull { device -> device.address?.let { (device.name?.ifBlank { null } ?: "Unnamed printer") to PrinterTarget.Bluetooth(it) } }
        val attached = usb?.devices.orEmpty().filter(PrinterCard::isPrinter)
            .map { (it.product ?: it.manufacturer ?: "USB printer") to PrinterTarget.Usb(it.path) }
        return group {
            // Built-in printers are listed as Bluetooth ones, so without this their tests would seem to be missing.
            if (bluetooth != null && !gates.bluetooth.open) gatedRow("Bluetooth printer tests", gates.bluetooth) { null }
            for ([name, target] in paired + attached) {
                item(print(name, target, PrintJob.TEXT, "logo in ASCII characters"))
                item(print(name, target, PrintJob.IMAGE, "logo as a raster image. A printer without raster support may print stray characters"))
                item(print(name, target, PrintJob.DRAWER, "for a drawer connected to this printer. Prints nothing"))
            }
            if (features?.has(PackageManager.FEATURE_PRINTING) == true) {
                item(InfoItem("Print a test page", "Opens Android's print dialog", action = InfoAction.PrintTestPage))
            }
        }.items
    }

    private fun print(name: String, target: PrinterTarget, job: PrintJob, detail: String) =
        InfoItem(job.title, "$name: $detail", action = InfoAction.TestPrint(name, target, job))

    fun sensors(sensors: List<SensorSnapshot>): List<InfoItem> = listOfNotNull(
        InfoItem("Live sensor values", "Shows what each sensor reports now", action = InfoAction.TestSensors)
            .takeIf { sensors.isNotEmpty() },
    )
}
