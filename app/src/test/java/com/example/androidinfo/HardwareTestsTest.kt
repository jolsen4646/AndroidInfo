package com.example.androidinfo

import com.example.androidinfo.data.InfoAction
import com.example.androidinfo.data.InfoGroup
import com.example.androidinfo.data.InfoItem
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.PrinterTarget
import com.example.androidinfo.data.cards.NfcCard
import com.example.androidinfo.data.cards.PrinterCard
import com.example.androidinfo.data.readers.BluetoothSnapshot
import com.example.androidinfo.data.readers.NfcSnapshot
import com.example.androidinfo.data.readers.PairedDeviceSnapshot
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

    @Test
    fun onlyPrintersThatCanBeReachedGetTests() {
        val printer = PairedDeviceSnapshot("InnerPrinter", 1, null, address = "ADDRESS-1")
        val rows = PrinterCard.testRows(bluetooth(printer, PairedDeviceSnapshot("Buds", 3, 0x0400, address = "ADDRESS-2")), null)
        assertEquals(listOf("Print text test", "Print image test", "Open cash drawer"), rows.map { it.label })
        assertEquals(PrinterTarget.Bluetooth("ADDRESS-1"), (rows[0].action as InfoAction.TestPrint).target)
        assertFalse(rows.any { "00:11" in it.value })
        // No Bluetooth access: no paired devices, so nothing to offer.
        assertTrue(PrinterCard.testRows(bluetooth().copy(pairedDevices = null), null).isEmpty())
    }

    @Test
    fun anNfcTestSaysWhenNfcIsOff() {
        val nfc = NfcSnapshot(adapterPresent = true, enabled = false, secureNfc = null, antenna = null)
        assertEquals("Switch NFC on first", NfcCard.testRow(nfc).value)
        assertEquals("Tap, then hold a card to the device", NfcCard.testRow(nfc.copy(enabled = true)).value)
    }

    @Test
    fun testsAreNotInTheReport() {
        val nfc = NfcCard.testRow(NfcSnapshot(adapterPresent = true, enabled = true, secureNfc = null, antenna = null))
        val section = InfoSection("basics", "Basics", listOf(InfoGroup(null, listOf(InfoItem("Device", "X"))), InfoGroup("Hardware tests", listOf(nfc))))
        val json = ReportExporter.toJson(listOf(section), "2026-12-24T00:00:00Z")
        assertTrue("\"Device\"" in json)
        assertFalse("Hardware tests" in json)
        assertFalse("Test NFC reader" in json)
    }
}
