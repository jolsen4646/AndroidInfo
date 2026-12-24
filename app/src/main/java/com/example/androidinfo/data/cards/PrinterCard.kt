package com.example.androidinfo.data.cards

import android.content.pm.PackageManager
import com.example.androidinfo.data.Gates
import com.example.androidinfo.data.InfoItem
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.group
import com.example.androidinfo.data.readers.BluetoothSnapshot
import com.example.androidinfo.data.readers.FeaturesSnapshot
import com.example.androidinfo.data.readers.PairedDeviceSnapshot
import com.example.androidinfo.data.readers.PrinterSnapshot
import com.example.androidinfo.data.yesNo
import java.util.Locale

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

    fun section(printers: PrinterSnapshot, bluetooth: BluetoothSnapshot?, gates: Gates, features: FeaturesSnapshot?): InfoSection =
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
                    val usb = printers.usbPrinters
                    if (usb.isNullOrEmpty()) row("USB printers") { usb?.let { "None connected" } }
                    for (printer in usb.orEmpty()) {
                        item(
                            InfoItem(
                                listOfNotNull(printer.manufacturer, printer.product).joinToString(" ").ifBlank { "USB printer" },
                                String.format(Locale.US, "ID %04x:%04x", printer.vendorId, printer.productId),
                            ),
                        )
                    }
                },
            ),
        )

    /** By its declared class, or by name: built-in printers often declare no useful class. */
    fun isPrinter(device: PairedDeviceSnapshot): Boolean =
        (device.majorClass == MAJOR_IMAGING && (device.deviceClass ?: 0) and IMAGING_PRINTER != 0) ||
            device.name?.contains("printer", ignoreCase = true) == true
}
