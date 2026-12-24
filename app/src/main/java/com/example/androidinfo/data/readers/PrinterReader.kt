package com.example.androidinfo.data.readers

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build
import android.printservice.PrintService
import com.example.androidinfo.data.guarded

/** One installed print service: what lets Android's document printing reach a kind of printer. */
data class PrintServiceSnapshot(val label: String, val packageName: String)

data class UsbPrinterSnapshot(val manufacturer: String?, val product: String?, val vendorId: Int, val productId: Int)

/** Null lists could not be read. Bluetooth printers are among [BluetoothSnapshot.pairedDevices]. */
data class PrinterSnapshot(val services: List<PrintServiceSnapshot>?, val usbPrinters: List<UsbPrinterSnapshot>?)

object PrinterReader {
    fun read(context: Context): PrinterSnapshot = PrinterSnapshot(
        services = guarded { services(context.packageManager) },
        usbPrinters = guarded {
            (context.getSystemService(Context.USB_SERVICE) as? UsbManager)?.deviceList?.values.orEmpty()
                .filter(::isPrinter)
                .map { UsbPrinterSnapshot(guarded { it.manufacturerName }, guarded { it.productName }, it.vendorId, it.productId) }
        },
    )

    /** Print services are visible to the app through the matching `<queries>` entry in the manifest. */
    private fun services(packages: PackageManager): List<PrintServiceSnapshot> {
        val intent = Intent(PrintService.SERVICE_INTERFACE)
        val found: List<ResolveInfo> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packages.queryIntentServices(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            packages.queryIntentServices(intent, 0)
        }
        return found.map { PrintServiceSnapshot(it.loadLabel(packages).toString(), it.serviceInfo.packageName) }
            .distinct().sortedBy { it.label.lowercase() }
    }

    private fun isPrinter(device: UsbDevice): Boolean = device.deviceClass == UsbConstants.USB_CLASS_PRINTER ||
        (0 until device.interfaceCount).any { device.getInterface(it).interfaceClass == UsbConstants.USB_CLASS_PRINTER }
}
