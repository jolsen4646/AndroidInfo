package com.example.androidinfo

import com.example.androidinfo.data.AppLog
import com.example.androidinfo.data.AppLog.Level
import com.example.androidinfo.data.SysFs
import com.example.androidinfo.data.guarded
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

class AppLogTest {
    private data class Line(val level: Level, val message: String, val error: Throwable?)

    private val lines = mutableListOf<Line>()

    @Before
    fun capture() {
        AppLog.reset()
        AppLog.debugEnabled = true
        AppLog.sink = AppLog.Sink { level, message, error -> lines += Line(level, message, error) }
    }

    @After
    fun silence() {
        AppLog.sink = null
        AppLog.debugEnabled = false
        AppLog.reset()
    }

    private fun failing(secret: String): String? = guarded<String> { throw IllegalStateException("boom") }.also { secret.length }

    @Test
    fun aSwallowedFailureIsLoggedWithWhereAndWhatButNotTheData() {
        assertNull(failing("private value"))
        val line = lines.single()
        assertEquals(Level.WARN, line.level)
        assertTrue(line.message, "AppLogTest.kt:" in line.message)
        assertTrue(line.message, "IllegalStateException: boom" in line.message)
        assertFalse("private value" in line.message)
        assertTrue(line.error is IllegalStateException)
    }

    @Test
    fun theSameFailureIsLoggedOnlyOnce() {
        repeat(50) { failing("x") }
        assertEquals(1, lines.size)
    }

    @Test
    fun expectedRefusalsAreDebugLinesAndDroppedOutsideDebugBuilds() {
        guarded<Unit> { throw SecurityException("no permission") }
        guarded<Unit> { throw IOException("EACCES") }
        assertEquals(listOf(Level.DEBUG, Level.DEBUG), lines.map { it.level })
        assertTrue(lines.all { it.error == null })

        lines.clear()
        AppLog.reset()
        AppLog.debugEnabled = false
        guarded<Unit> { throw SecurityException("no permission") }
        AppLog.debug("detail")
        assertTrue(lines.isEmpty())
        AppLog.info("event")
        assertEquals(listOf("event"), lines.map { it.message })
    }

    @Test
    fun aFileThatCannotBeReadIsNamedByItsPath() {
        assertNull(SysFs.readTextOrNull("/no/such/file"))
        assertEquals(Level.DEBUG, lines.single().level)
        assertTrue(lines.single().message, "/no/such/file" in lines.single().message)
    }

    @Test
    fun onceRemembersItsKey() {
        AppLog.once("k", Level.WARN, "first")
        AppLog.once("k", Level.WARN, "second")
        AppLog.once("other", Level.WARN, "third")
        assertEquals(listOf("first", "third"), lines.map { it.message })
    }

    @Test
    fun withNoSinkNothingHappens() {
        AppLog.sink = null
        failing("x")
        AppLog.error("ignored")
        assertTrue(lines.isEmpty())
    }
}
