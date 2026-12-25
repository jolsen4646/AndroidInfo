package com.example.androidinfo.data.cards

import android.content.pm.PackageManager
import com.example.androidinfo.data.Formatters
import com.example.androidinfo.data.Gates
import com.example.androidinfo.data.InfoAction
import com.example.androidinfo.data.InfoGroup
import com.example.androidinfo.data.InfoItem
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.PrintJob
import com.example.androidinfo.data.PrinterTarget
import com.example.androidinfo.data.group
import com.example.androidinfo.data.readers.BluetoothSnapshot
import com.example.androidinfo.data.readers.FeaturesSnapshot
import com.example.androidinfo.data.readers.PairedDeviceSnapshot
import com.example.androidinfo.data.readers.PrinterSnapshot
import com.example.androidinfo.data.readers.UsbSnapshot
import com.example.androidinfo.data.yesNo

/**
 * Printers an app can find. Android's document printing covers network printers; it has no
 * standard way to report a built-in receipt printer, but payment terminals commonly present
 * theirs as a paired Bluetooth device, so those are listed too.
 */
object PrinterCard {
    const val ID = "printers"
    const val TITLE = "Printers"

    /** `BluetoothClass`: the imaging major class, and the bit in it that means a printer. */
    private const val MAJOR_IMAGING = 0x0600
    private const val IMAGING_PRINTER = 0x0080
    private const val USB_CLASS_PRINTER = 0x07

    fun section(
        printers: PrinterSnapshot,
        usb: UsbSnapshot?,
        bluetooth: BluetoothSnapshot?,
        gates: Gates,
        features: FeaturesSnapshot?,
    ): InfoSection =
        InfoSection(
            id = ID,
            title = TITLE,
            groups = listOfNotNull(
                group("Document printing") {
                    row("Supported by Android here") { features?.has(PackageManager.FEATURE_PRINTING)?.let(::yesNo) }
                    row("Print services") {
                        printers.services?.let { services ->
                            services.joinToString("\n") { "${it.label} (${it.packageName})" }.ifEmpty { "None installed" }
                        }
                    }
                    if (features?.has(PackageManager.FEATURE_PRINTING) == true) {
                        item(InfoItem("Print a test page", "Opens Android's print dialog", action = InfoAction.PrintTestPage))
                    }
                },
                // Without an adapter there is nothing a permission could unlock.
                bluetooth?.let {
                    group("Paired Bluetooth printers, including built-in ones") {
                        val paired = bluetooth.pairedDevices?.filter(::isPrinter)
                        if (gates.bluetooth.open && !paired.isNullOrEmpty()) {
                            for (printer in paired) item(InfoItem(printer.name?.ifBlank { null } ?: "Unnamed printer", BluetoothCard.describe(printer)))
                        } else {
                            gatedRow("Bluetooth printers", gates.bluetooth) {
                                if (bluetooth.enabled == false) "Switch Bluetooth on to list them" else paired?.let { "None paired" }
                            }
                        }
                    }
                },
                group("USB printers") {
                    val usbPrinters = usb?.devices?.filter { it.hasClass(USB_CLASS_PRINTER) }
                    if (usbPrinters.isNullOrEmpty()) row("USB printers") { usbPrinters?.let { "None connected" } }
                    for (printer in usbPrinters.orEmpty()) {
                        item(
                            InfoItem(
                                listOfNotNull(printer.manufacturer, printer.product).joinToString(" ").ifBlank { "USB printer" },
                                "ID ${Formatters.usbId(printer.vendorId, printer.productId)}",
                            ),
                        )
                    }
                },
                testRows(bluetooth, usb).ifEmpty { null }?.let { InfoGroup("Tests", it) },
            ),
        )

    /** The tests for every receipt printer the app can reach. */
    fun testRows(bluetooth: BluetoothSnapshot?, usb: UsbSnapshot?): List<InfoItem> {
        val paired = bluetooth?.pairedDevices.orEmpty().filter(::isPrinter)
            .mapNotNull { device -> device.address?.let { (device.name?.ifBlank { null } ?: "Unnamed printer") to PrinterTarget.Bluetooth(it) } }
        val attached = usb?.devices.orEmpty().filter { it.hasClass(USB_CLASS_PRINTER) }
            .map { (it.product ?: it.manufacturer ?: "USB printer") to PrinterTarget.Usb(it.path) }
        return (paired + attached).flatMap { [name, target] ->
            listOf(
                row(name, target, PrintJob.TEXT, "logo in ASCII characters"),
                row(name, target, PrintJob.IMAGE, "logo as a raster image. A printer without raster support may print stray characters"),
                row(name, target, PrintJob.DRAWER, "for a drawer connected to this printer. Prints nothing"),
            )
        }
    }

    private fun row(name: String, target: PrinterTarget, job: PrintJob, detail: String) =
        InfoItem(job.title, "$name: $detail", action = InfoAction.TestPrint(name, target, job))

    /**
     * By its declared class, or by name: built-in printers often declare no useful class.
     *
     * Android has no API for built-in receipt printers. The devices seen so far (LANDI M20, SUNMI
     * D3 PRO and L3) list a virtual Bluetooth printer that a system service provides, and the two
     * SUNMI ones do so without having a printer. So a match means "listed", not "there".
     */
    fun isPrinter(device: PairedDeviceSnapshot): Boolean =
        (device.majorClass == MAJOR_IMAGING && (device.deviceClass ?: 0) and IMAGING_PRINTER != 0) ||
            device.name?.contains("printer", ignoreCase = true) == true
}
