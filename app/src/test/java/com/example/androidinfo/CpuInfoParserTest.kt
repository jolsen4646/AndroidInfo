package com.example.androidinfo

import com.example.androidinfo.data.providers.CpuInfoParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CpuInfoParserTest {
    private val arm64BigLittle = """
        processor	: 0
        BogoMIPS	: 38.40
        Features	: fp asimd evtstrm aes pmull sha1 sha2 crc32 atomics
        CPU implementer	: 0x41
        CPU architecture: 8
        CPU variant	: 0x1
        CPU part	: 0xd05
        CPU revision	: 0

        processor	: 1
        BogoMIPS	: 38.40
        Features	: fp asimd evtstrm aes pmull sha1 sha2 crc32 atomics
        CPU implementer	: 0x41
        CPU architecture: 8
        CPU variant	: 0x1
        CPU part	: 0xd05
        CPU revision	: 0

        processor	: 2
        BogoMIPS	: 38.40
        Features	: fp asimd evtstrm aes pmull sha1 sha2 crc32 atomics
        CPU implementer	: 0x41
        CPU architecture: 8
        CPU variant	: 0x1
        CPU part	: 0xd41
        CPU revision	: 0

        processor	: 3
        BogoMIPS	: 38.40
        Features	: fp asimd evtstrm aes pmull sha1 sha2 crc32 atomics
        CPU implementer	: 0x51
        CPU architecture: 8
        CPU variant	: 0x1
        CPU part	: 0xfff
        CPU revision	: 0

        Hardware	: Qualcomm Technologies, Inc SM8350
    """.trimIndent()

    private val x86 = """
        processor	: 0
        vendor_id	: GenuineIntel
        cpu family	: 6
        model		: 142
        model name	: Intel(R) Core(TM) i7-8650U CPU @ 1.90GHz
        flags		: fpu vme de pse sse sse2 avx2

        processor	: 1
        vendor_id	: GenuineIntel
        cpu family	: 6
        model		: 142
        model name	: Intel(R) Core(TM) i7-8650U CPU @ 1.90GHz
        flags		: fpu vme de pse sse sse2 avx2
    """.trimIndent()

    @Test
    fun arm64ReadsEveryCoreAndDecodesParts() {
        val info = CpuInfoParser.parse(arm64BigLittle)
        assertEquals(listOf(0, 1, 2, 3), info.cores.map { it.index })
        assertEquals("ARM Cortex-A55", info.cores[0].name)
        assertEquals("ARM Cortex-A78", info.cores[2].name)
    }

    @Test
    fun arm64UnknownPartFallsBackToVendorAndId() {
        val info = CpuInfoParser.parse(arm64BigLittle)
        assertEquals("Qualcomm core (part 0xfff)", info.cores[3].name)
    }

    @Test
    fun arm64HardwareLineIsNotAttributedToTheLastCore() {
        val info = CpuInfoParser.parse(arm64BigLittle)
        assertEquals("Qualcomm Technologies, Inc SM8350", info.hardware)
        assertEquals(0x51, info.cores.last().implementer)
    }

    @Test
    fun arm64Features() {
        val info = CpuInfoParser.parse(arm64BigLittle)
        assertEquals(9, info.features.size)
        assertTrue("aes" in info.features)
    }

    @Test
    fun x86UsesModelNameAndFlags() {
        val info = CpuInfoParser.parse(x86)
        assertEquals(2, info.cores.size)
        assertEquals("Intel(R) Core(TM) i7-8650U CPU @ 1.90GHz", info.cores[0].name)
        assertEquals("GenuineIntel", info.vendorId)
        assertEquals(listOf("fpu", "vme", "de", "pse", "sse", "sse2", "avx2"), info.features)
        assertNull(info.hardware)
    }

    @Test
    fun emptyInputYieldsNoCores() {
        val info = CpuInfoParser.parse("")
        assertTrue(info.cores.isEmpty())
        assertTrue(info.features.isEmpty())
        assertNull(info.hardware)
    }
}
