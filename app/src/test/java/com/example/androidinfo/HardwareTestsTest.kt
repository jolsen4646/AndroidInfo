package com.example.androidinfo

import com.example.androidinfo.data.Gates
import com.example.androidinfo.data.InfoAction
import com.example.androidinfo.data.InfoGroup
import com.example.androidinfo.data.InfoItem
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.PermissionGroup
import com.example.androidinfo.data.PermissionState
import com.example.androidinfo.data.PrinterTarget
import com.example.androidinfo.data.cards.HardwareTestsCard
import com.example.androidinfo.data.readers.BluetoothSnapshot
import com.example.androidinfo.data.readers.NfcSnapshot
import com.example.androidinfo.data.readers.PairedDeviceSnapshot
import com.example.androidinfo.data.readers.PermissionsSnapshot
import com.example.androidinfo.tests.EscPos
import com.example.androidinfo.tests.Ndef
import com.example.androidinfo.ui.ReportExporter
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HardwareTestsTest {
    private fun bytes(vararg values: Int) = ByteArray(values.size) { values[it].toByte() }

    @Test
    fun theTextLogoFitsNarrowPaperInPlainAscii() {
        for (line in EscPos.LOGO.lines()) {
            assertTrue(line, line.length <= EscPos.COLUMNS)
            assertTrue(line, line.all { it in ' '..'~' })
        }
        val sent = String(EscPos.textTest(listOf("Gerät", "x".repeat(50))), Charsets.ISO_8859_1)
        assertTrue(sent.startsWith("\u001B@"))
        assertTrue("\nGer?t\n${"x".repeat(32)}\n" in sent)
    }

    @Test
    fun rasterIsOneBitPerDotLeftmostFirst() {
        // 10 dots wide needs two bytes a row; the unused bits stay white.
        val sent = EscPos.raster(10, 2) { x, y -> if (y == 0) x == 0 || x == 9 else x == 7 }
        assertArrayEquals(bytes(0x1D, 0x76, 0x30, 0, 2, 0, 2, 0, 0x80, 0x40, 0x01, 0x00), sent)
    }

    @Test
    fun tallImagesGoOutInOnePiece() {
        val sent = EscPos.raster(EscPos.DOTS, 300) { _, _ -> true }
        assertEquals(8 + 48 * 300, sent.size)
        assertArrayEquals(bytes(0x1D, 0x76, 0x30, 0, 48, 0, 0x2C, 1), sent.copyOf(8))
    }

    @Test
    fun theDrawerCommandPulsesBothPinsAndPrintsNothing() {
        assertArrayEquals(bytes(0x1B, 0x40, 0x1B, 0x70, 0, 25, 250, 0x1B, 0x70, 1, 25, 250), EscPos.drawer())
    }

    @Test
    fun paperAnswersAreUnderstood() {
        // Seen on a LANDI M20 with paper, and on a SUNMI L3 and D3 PRO without a printer.
        assertFalse(EscPos.PaperQuery.REAL_TIME_STATUS.saysNoPaper(0x12))
        assertTrue(EscPos.PaperQuery.TRANSMIT_STATUS.saysNoPaper(0x60))
        // The standard's own "paper out" and "nearly out" answers.
        assertTrue(EscPos.PaperQuery.REAL_TIME_STATUS.saysNoPaper(0x72))
        assertTrue(EscPos.PaperQuery.TRANSMIT_STATUS.saysNoPaper(0x0C))
        assertFalse(EscPos.PaperQuery.REAL_TIME_STATUS.saysNoPaper(0x1E))
        assertFalse(EscPos.PaperQuery.TRANSMIT_STATUS.saysNoPaper(0x03))
    }

    @Test
    fun ndefRecordsAreShownAsText() {
        val type = "T".toByteArray()
        assertEquals("Hello", Ndef.describe(1, type, bytes(2) + "enHello".toByteArray(), null))
        assertEquals("Text record that cannot be read", Ndef.describe(1, type, bytes(9), null))
        assertEquals("https://example.com", Ndef.describe(1, "U".toByteArray(), bytes(4), "https://example.com"))
        assertEquals("note", Ndef.describe(2, "text/plain".toByteArray(), "note".toByteArray(), null))
        assertEquals("image/png record, 3 bytes", Ndef.describe(2, "image/png".toByteArray(), bytes(1, 2, 3), null))
        assertEquals("04:A2:1B", Ndef.hex(bytes(0x04, 0xA2, 0x1B)))
    }

    private fun bluetooth(vararg devices: PairedDeviceSnapshot) = BluetoothSnapshot(true, null, null, "Me", devices.toList())

    private fun printers(bluetooth: BluetoothSnapshot?, state: PermissionState) = HardwareTestsCard.printers(
        bluetooth, null, null, Gates(PermissionsSnapshot(mapOf(PermissionGroup.BLUETOOTH to state), state)),
    )

    @Test
    fun onlyPrintersThatCanBeReachedGetTests() {
        val printer = PairedDeviceSnapshot("InnerPrinter", 1, null, address = "ADDRESS-1")
        val rows = printers(bluetooth(printer, PairedDeviceSnapshot("Buds", 3, 0x0400, address = "ADDRESS-2")), PermissionState.GRANTED)
        assertEquals(listOf("Print text test", "Print image test", "Open cash drawer"), rows.map { it.label })
        assertEquals(PrinterTarget.Bluetooth("ADDRESS-1"), (rows[0].action as InfoAction.TestPrint).target)
        assertFalse(rows.any { "00:11" in it.value })
        // No Bluetooth access: no paired devices, so the row asks for it. No adapter: nothing to ask for.
        val locked = printers(bluetooth().copy(pairedDevices = null), PermissionState.NOT_GRANTED)
        assertEquals(InfoAction.RequestPermission(PermissionGroup.BLUETOOTH), locked.single().action)
        assertTrue(printers(null, PermissionState.NOT_GRANTED).isEmpty())
    }

    @Test
    fun anNfcTestSaysWhenNfcIsOff() {
        val nfc = NfcSnapshot(adapterPresent = true, enabled = false, secureNfc = null, antenna = null)
        assertEquals("Switch NFC on first", HardwareTestsCard.nfc(nfc).single().value)
        assertEquals("Tap, then hold a card to the device", HardwareTestsCard.nfc(nfc.copy(enabled = true)).single().value)
    }

    @Test
    fun testsAreNotInTheReport() {
        val basics = InfoSection("basics", "Basics", listOf(InfoGroup(null, listOf(InfoItem("Device", "X")))))
        // The row that waits for Bluetooth access would be reported in any other card.
        val rows = printers(bluetooth().copy(pairedDevices = null), PermissionState.NOT_GRANTED)
        val tests = InfoSection(HardwareTestsCard.ID, HardwareTestsCard.TITLE, listOf(InfoGroup("Printers", rows)))
        val time = "2026-12-24T00:00:00Z"
        assertEquals(ReportExporter.toJson(listOf(basics), time), ReportExporter.toJson(listOf(basics, tests), time))
    }
}
