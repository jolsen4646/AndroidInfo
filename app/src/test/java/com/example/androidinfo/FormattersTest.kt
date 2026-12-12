package com.example.androidinfo

import com.example.androidinfo.data.Formatters
import org.junit.Assert.assertEquals
import org.junit.Test

class FormattersTest {
    @Test
    fun bytes() {
        assertEquals("512 B", Formatters.bytes(512))
        assertEquals("1.00 KB", Formatters.bytes(1024))
        assertEquals("1.50 MB", Formatters.bytes(1024L * 1024 * 3 / 2))
        assertEquals("8.00 GB", Formatters.bytes(8L * 1024 * 1024 * 1024))
        assertEquals("2.00 TB", Formatters.bytes(2L * 1024 * 1024 * 1024 * 1024))
    }

    @Test
    fun storageBytes_usesDecimalUnits() {
        assertEquals("999 B", Formatters.storageBytes(999))
        assertEquals("16.00 GB", Formatters.storageBytes(16_000_000_000L))
        assertEquals("7.19 GB", Formatters.storageBytes(7_190_000_000L))
        assertEquals("128.00 GB", Formatters.storageBytes(128_000_000_000L))
        assertEquals("1.00 TB", Formatters.storageBytes(1_000_000_000_000L))
    }

    @Test
    fun frequency() {
        assertEquals("300 MHz", Formatters.frequencyKhz(300_000))
        assertEquals("1.80 GHz", Formatters.frequencyKhz(1_804_800))
        assertEquals("3.20 GHz", Formatters.frequencyKhz(3_200_000))
    }

    @Test
    fun percent() {
        assertEquals("0%", Formatters.percent(0f))
        assertEquals("43%", Formatters.percent(0.428f))
        assertEquals("100%", Formatters.percent(1.4f))
    }

    @Test
    fun duration() {
        assertEquals("0m 5s", Formatters.duration(5_000))
        assertEquals("1h 1m 1s", Formatters.duration(3_661_000))
        assertEquals("2d 0h 0m 0s", Formatters.duration(2 * 86_400_000L))
    }

    @Test
    fun physicalSize() {
        // 1080 × 2400 at 400 ppi: 68.58 × 152.4 mm, 6.58" diagonal.
        assertEquals("68.6 × 152.4 mm (6.58\" diagonal)", Formatters.physicalSize(1080, 2400, 400f, 400f))
    }
}
