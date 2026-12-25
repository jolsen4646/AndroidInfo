package com.example.androidinfo

import com.example.androidinfo.tests.KeyLog
import com.example.androidinfo.tests.KeyPress
import org.junit.Assert.assertEquals
import org.junit.Test

class KeyLogTest {
    private fun KeyLog.type(text: String) = text.fold(this) { log, c -> log.pressed(KeyPress("$c", "Scanner"), c) }

    @Test
    fun aScannedCodeEndsWithEnter() {
        val log = KeyLog().type("0123456789012\nAB")
        assertEquals(listOf("0123456789012"), log.lines)
        assertEquals("AB", log.typing)
        assertEquals(listOf("CODE", "0123456789012"), KeyLog(lines = log.lines).type("CODE\r\n").lines)
    }

    @Test
    fun textThatArrivesWholeIsSplitIntoCodesToo() {
        assertEquals(KeyLog(lines = listOf("two", "one"), typing = "thr"), KeyLog().received("one\ntwo\nthr"))
        assertEquals("123", KeyLog().received("123").typing)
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
        val log = (1..10).fold(KeyLog()) { log, i -> log.pressed(KeyPress("Key $i", "gpio-keys"), null) }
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
