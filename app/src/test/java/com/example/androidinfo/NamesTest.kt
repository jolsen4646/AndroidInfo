package com.example.androidinfo

import com.example.androidinfo.data.Names
import com.example.androidinfo.data.cards.ScannerCard
import com.example.androidinfo.data.readers.FeaturesSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.GregorianCalendar

class NamesTest {
    @Test
    fun gnssBandsAreNamedFromTheirCarrierFrequency() {
        assertEquals("L1", Names.gnssBand(1575.42))
        assertEquals("L5", Names.gnssBand(1176.45))
        assertEquals("L2", Names.gnssBand(1227.6))
        assertEquals("E5b", Names.gnssBand(1207.14))
        assertEquals("B1", Names.gnssBand(1561.098))
    }

    @Test
    fun glonassChannelsShareOneBandName() {
        assertEquals("G1", Names.gnssBand(1598.0625))
        assertEquals("G1", Names.gnssBand(1602.0))
        assertEquals("G1", Names.gnssBand(1605.375))
        assertEquals("G2", Names.gnssBand(1246.0))
    }

    @Test
    fun unknownFrequencyHasNoBandName() {
        assertNull(Names.gnssBand(900.0))
        assertNull(Names.gnssBand(1580.0))
    }

    @Test
    fun codecsGetCommonNames() {
        assertEquals("H.264", Names.codec("video/avc"))
        assertEquals("HEVC (H.265)", Names.codec("video/hevc"))
        assertEquals("AV1", Names.codec("video/av01"))
        assertEquals("AAC", Names.codec("audio/mp4a-latm"))
        assertEquals("VP9", Names.codec("VIDEO/X-VND.ON2.VP9"))
    }

    @Test
    fun unknownCodecFallsBackToItsSubtype() {
        assertEquals("x-future", Names.codec("video/x-future"))
    }

    @Test
    fun inputSourcesMapToKinds() {
        assertEquals(listOf("Touchscreen"), Names.inputKinds(0x1002))
        assertEquals(listOf("Keyboard"), Names.inputKinds(0x101))
        assertEquals(listOf("Keyboard", "Gamepad", "Joystick"), Names.inputKinds(0x101 or 0x401 or 0x01000010))
        assertEquals(listOf("Touchscreen", "Stylus"), Names.inputKinds(0x1002 or 0x4002))
        assertEquals(emptyList<String>(), Names.inputKinds(0))
    }

    @Test
    fun aMouseIsNotMistakenForATouchscreen() {
        // Both are pointer-class sources, so only the full value may match.
        assertEquals(listOf("Mouse"), Names.inputKinds(0x2002))
    }

    @Test
    fun bluetoothStylusIsNamedOnce() {
        assertEquals(listOf("Bluetooth stylus"), Names.inputKinds(0xc002))
    }

    @Test
    fun barcodeScannersAreFoundWhoeverDeclaresThem() {
        for ([feature, model] in listOf(
            "sunmi.hardware.scanner.zebra.se4710" to "Zebra SE4710",
            "com.acme.barcode.honeywell_n6703" to "Honeywell N6703",
        )) {
            assertEquals(listOf(model to feature), Names.barcodeScanners(listOf(feature)))
        }
    }

    @Test
    fun otherFeaturesAreNotTakenForBarcodeScanners() {
        val others = listOf(
            "sunmi.hardware.key.scanner", "android.hardware.fingerprint", "com.acme.fingerprint.scanner.v2",
            "android.hardware.camera", "android.hardware.nfc",
        )
        assertEquals(emptyList<Pair<String, String>>(), Names.barcodeScanners(others))
        assertNull(ScannerCard.section(FeaturesSnapshot(others.associateWith { 0 })))
    }

    @Test
    fun patchAgeCountsWholeMonths() {
        fun at(year: Int, month: Int, day: Int) = GregorianCalendar(year, month - 1, day, 12, 0).timeInMillis
        assertEquals(0, Names.patchAgeMonths("2026-12-05", at(2026, 12, 12)))
        assertEquals(1, Names.patchAgeMonths("2026-11-05", at(2026, 12, 12)))
        assertEquals(0, Names.patchAgeMonths("2026-11-20", at(2026, 12, 12)))
        assertEquals(14, Names.patchAgeMonths("2025-10-01", at(2026, 12, 12)))
    }

    @Test
    fun patchAgeIsNullWhenItCannotBeWorkedOut() {
        val now = GregorianCalendar(2026, 11, 12).timeInMillis
        assertNull(Names.patchAgeMonths(null, now))
        assertNull(Names.patchAgeMonths("unknown", now))
        assertNull(Names.patchAgeMonths("2026-13-01", now))
        assertNull(Names.patchAgeMonths("2027-01-01", now)) // In the future.
    }

    @Test
    fun patchAgeIsWordedByLength() {
        assertEquals("less than a month old", Names.patchAge(0))
        assertEquals("1 month old", Names.patchAge(1))
        assertEquals("14 months old", Names.patchAge(14))
        assertEquals("3 years old", Names.patchAge(40))
    }

    @Test
    fun usbClasses() {
        assertEquals("Printer", Names.usbClass(7, 1, 2))
        assertEquals("Serial port", Names.usbClass(2, 2, 1))
        assertEquals("Network adapter", Names.usbClass(2, 2, 0xFF))
        assertEquals("Bluetooth adapter", Names.usbClass(0xE0, 1, 1))
        assertEquals("Wireless controller", Names.usbClass(0xE0, 2, 0))
        assertEquals("Network adapter", Names.usbClass(2, 13, 0))
        assertEquals("Communications", Names.usbClass(2, 99, 0))
        assertEquals("Vendor-specific", Names.usbClass(0xFF, 0, 0))
        assertEquals("Class 0x42", Names.usbClass(0x42, 0, 0))
    }
}
