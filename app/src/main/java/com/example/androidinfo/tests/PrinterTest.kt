package com.example.androidinfo.tests

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build
import com.example.androidinfo.R
import com.example.androidinfo.data.PrinterTarget
import com.example.androidinfo.data.guarded
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.IOException
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume

/** Why a test print did not go out, in words for the user. */
class PrintTestException(message: String) : Exception(message)

/** Sends a test print to a receipt printer. Only ever run in answer to a tap. */
object PrinterTest {
    /** The standard Bluetooth serial port service, which receipt printers offer. */
    private val SERIAL_PORT: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    private const val TIME_LIMIT_MS = 15_000L
    private const val CHUNK_BYTES = 1_024
    private const val USB_TRANSFER_MS = 5_000

    /** Closing at once can cut off what the printer has not yet taken. */
    private const val DRAIN_MS = 1_500L

    /** Half a second for each status query; the printers seen so far answer in about 25 ms. */
    private const val ANSWER_CHECKS = 10
    private const val ANSWER_CHECK_MS = 50L

    @SuppressLint("UseCompatLoadingForDrawables", "UseKtx") // Not worth two more dependencies.
    fun imageBytes(context: Context, lines: List<String>): ByteArray {
        val drawable = checkNotNull(context.getDrawable(R.drawable.ic_android_head))
        val height = EscPos.DOTS * drawable.intrinsicHeight / drawable.intrinsicWidth
        val bitmap = Bitmap.createBitmap(EscPos.DOTS, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        drawable.setBounds(0, 0, bitmap.width, height)
        drawable.draw(canvas)
        val pixels = IntArray(bitmap.width * height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, height)
        return EscPos.imageTest(height, lines) { x, y -> Color.green(pixels[y * EscPos.DOTS + x]) < 128 }
    }

    /**
     * Returns once everything is handed over; the printer itself confirms nothing. The result is
     * whether the printer said it has no paper, which is also what a printer service may answer
     * when the device has no printer. False if it did not say.
     */
    suspend fun send(context: Context, target: PrinterTarget, bytes: ByteArray, onConnected: () -> Unit): Boolean = when (target) {
        is PrinterTarget.Bluetooth -> sendBluetooth(context, target.address, bytes, onConnected)
        is PrinterTarget.Usb -> {
            sendUsb(context, target.path, bytes, onConnected)
            false
        }
    }

    @SuppressLint("MissingPermission") // A printer is only known once Bluetooth access is allowed.
    private suspend fun sendBluetooth(context: Context, address: String, bytes: ByteArray, onConnected: () -> Unit): Boolean {
        val adapter = (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
        if (adapter?.isEnabled != true) throw PrintTestException("Bluetooth is switched off")
        val socket = adapter.getRemoteDevice(address).createRfcommSocketToServiceRecord(SERIAL_PORT)
        var connected = false
        var noPaper = false
        limited(socket) {
            try {
                socket.connect()
                connected = true
                onConnected()
                noPaper = saysNoPaper(socket)
                for (start in bytes.indices step CHUNK_BYTES) {
                    socket.outputStream.write(bytes, start, minOf(CHUNK_BYTES, bytes.size - start))
                }
                socket.outputStream.flush()
                delay(DRAIN_MS)
            } catch (_: IOException) {
                throw PrintTestException(if (connected) "The connection was lost while sending" else "Could not connect to the printer")
            }
        }
        return noPaper
    }

    /** Printed regardless of the answer, since a printer may answer wrongly. */
    private suspend fun saysNoPaper(socket: BluetoothSocket): Boolean {
        for (query in EscPos.PaperQuery.entries) {
            socket.outputStream.write(query.command)
            socket.outputStream.flush()
            repeat(ANSWER_CHECKS) {
                delay(ANSWER_CHECK_MS)
                if (socket.inputStream.available() > 0) return query.saysNoPaper(socket.inputStream.read())
            }
        }
        return false
    }

    /** Runs blocking work, and closes [connection] after it or at the time limit, which ends the work. */
    private suspend fun limited(connection: Closeable, work: suspend CoroutineScope.() -> Unit) = coroutineScope {
        val expired = AtomicBoolean(false)
        val watchdog = launch(Dispatchers.Default) {
            delay(TIME_LIMIT_MS)
            expired.set(true)
            guarded { connection.close() }
        }
        try {
            withContext(Dispatchers.IO, work)
        } catch (e: PrintTestException) {
            throw if (expired.get()) PrintTestException("The printer did not answer in ${TIME_LIMIT_MS / 1000} seconds") else e
        } finally {
            watchdog.cancel()
            guarded { connection.close() }
        }
    }

    private suspend fun sendUsb(context: Context, path: String, bytes: ByteArray, onConnected: () -> Unit) {
        val manager = context.getSystemService(Context.USB_SERVICE) as UsbManager
        val device = manager.deviceList[path] ?: throw PrintTestException("The printer is no longer connected")
        if (!manager.hasPermission(device) && !askForUsb(context, manager, device)) {
            throw PrintTestException("Access to the printer was not allowed")
        }
        withContext(Dispatchers.IO) {
            val port = (0 until device.interfaceCount).map(device::getInterface)
                .firstOrNull { it.interfaceClass == UsbConstants.USB_CLASS_PRINTER }
            val output = port?.let { p ->
                (0 until p.endpointCount).map(p::getEndpoint)
                    .firstOrNull { it.type == UsbConstants.USB_ENDPOINT_XFER_BULK && it.direction == UsbConstants.USB_DIR_OUT }
            } ?: throw PrintTestException("The printer has no output Android can use")
            val connection = manager.openDevice(device) ?: throw PrintTestException("Could not connect to the printer")
            try {
                if (!connection.claimInterface(port, true)) throw PrintTestException("The printer is in use")
                onConnected()
                var sent = 0
                while (sent < bytes.size) {
                    val count = connection.bulkTransfer(output, bytes, sent, minOf(CHUNK_BYTES, bytes.size - sent), USB_TRANSFER_MS)
                    if (count <= 0) throw PrintTestException("The printer stopped accepting data")
                    sent += count
                }
                connection.releaseInterface(port)
            } finally {
                connection.close()
            }
        }
    }

    /** Android's own dialog for this one USB device. */
    @SuppressLint("UnspecifiedRegisterReceiverFlag") // The flag exists only from API 33.
    private suspend fun askForUsb(context: Context, manager: UsbManager, device: UsbDevice): Boolean =
        suspendCancellableCoroutine { continuation ->
            val action = "${context.packageName}.USB_PERMISSION"
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(c: Context, intent: Intent) {
                    guarded { context.unregisterReceiver(this) }
                    if (continuation.isActive) continuation.resume(manager.hasPermission(device))
                }
            }
            continuation.invokeOnCancellation { guarded { context.unregisterReceiver(receiver) } }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(receiver, IntentFilter(action), Context.RECEIVER_NOT_EXPORTED)
            } else {
                context.registerReceiver(receiver, IntentFilter(action))
            }
            // Mutable, because Android adds the answer to it; explicit, so only this app can receive it.
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
            manager.requestPermission(device, PendingIntent.getBroadcast(context, 0, Intent(action).setPackage(context.packageName), flags))
        }
}
