package com.example.androidinfo

import com.example.androidinfo.tests.KeyLog
import com.example.androidinfo.tests.KeyPress
import org.junit.Assert.assertEquals
import org.junit.Test

class KeyLogTest {
    private fun KeyLog.type(text: String, atMs: Long = 0) =
        text.foldIndexed(this) { i, log, c -> log.pressed(KeyPress("$c", "Scanner"), c, atMs + i * 10) }

    @Test
    fun aScannedCodeEndsWithEnter() {
        val log = KeyLog().type("0123456789012\nAB")
        assertEquals(listOf("0123456789012"), log.lines)
        assertEquals("AB", log.typing)
        assertEquals(listOf("CODE", "0123456789012"), KeyLog(lines = log.lines).type("CODE\r\n").lines)
    }

    @Test
    fun textThatArrivesWholeIsSplitIntoCodesToo() {
        assertEquals(KeyLog(lines = listOf("three", "two", "one")), KeyLog().received("one\ntwo\r\nthree", 0))
        assertEquals(listOf("CODE-2", "CODE-1"), KeyLog().received("CODE-1", 0).received("CODE-2", 10).lines)
        assertEquals(listOf("CODE-1"), KeyLog().received("CODE-1", 0).received("\n", 10).lines)
        assertEquals("AB", KeyLog().received("A", 0).received("B", 10).typing)
        assertEquals(KeyLog(), KeyLog().received("", 0))
    }

    @Test
    fun aPauseSeparatesCodesWithoutAnEnd() {
        val log = KeyLog().type("CODE-1", atMs = 5_000).type("CODE-2", atMs = 7_000)
        assertEquals(listOf("CODE-1"), log.lines)
        assertEquals("CODE-2", log.typing)
        assertEquals("CODE-1CODE-2", KeyLog().type("CODE-1", atMs = 5_000).type("CODE-2", atMs = 5_100).typing)
    }

    @Test
    fun aCopiedCodeIsAWholeLineAndSaysHowItCame() {
        val log = KeyLog().type("AB").copied("X1\n")
        assertEquals(listOf("X1 (via the clipboard)"), log.lines)
        assertEquals("AB", log.typing)
        assertEquals(KeyLog(), KeyLog().copied(" "))
    }

    @Test
    fun buttonsAreListedNewestFirstAndTypeNothing() {
        val log = (1..10).fold(KeyLog()) { log, i -> log.pressed(KeyPress("Key $i", "gpio-keys"), null, 0) }
        assertEquals("Key 10", log.keys.first().name)
        assertEquals(8, log.keys.size)
        assertEquals("", log.typing)
    }

    @Test
    fun keysHaveReadableNames() {
        assertEquals("Volume up", KeyLog.keyName("KEYCODE_VOLUME_UP"))
        assertEquals("A", KeyLog.keyName("KEYCODE_A"))
        assertEquals("Key code 523", KeyLog.keyName("523"))
    }
}
