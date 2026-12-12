package com.example.androidinfo.data

import java.io.IOException
import java.util.Collections

/**
 * The app's log. Readers swallow failures so that one refused reading never blanks a card;
 * this is where those failures are still recorded, so a wrong or "Unavailable" row can be
 * explained from `adb logcat -s AndroidInfo`.
 *
 * Rules:
 * - Never pass a value that was read from the device (position, numbers, names, addresses,
 *   identifiers). Log what was attempted, where, and the exception; nothing else.
 * - Failures repeat every second with the live readings, so each distinct one is logged once.
 *
 * It writes nowhere until [sink] is set (MainActivity points it at Android's log), which keeps
 * the pure formatting code and the unit tests free of Android.
 */
object AppLog {
    const val TAG = "AndroidInfo"

    enum class Level { DEBUG, INFO, WARN, ERROR }

    fun interface Sink {
        fun write(level: Level, message: String, error: Throwable?)
    }

    @Volatile
    var sink: Sink? = null

    /** Debug lines (expected refusals) are only worth having in a debuggable build. */
    @Volatile
    var debugEnabled: Boolean = false

    private val seen: MutableSet<String> = Collections.synchronizedSet(HashSet())
    private val ownPackage = AppLog::class.java.name.substringBeforeLast(".data.")

    fun debug(message: String) = write(Level.DEBUG, message, null)

    fun info(message: String) = write(Level.INFO, message, null)

    fun warn(message: String, error: Throwable? = null) = write(Level.WARN, message, error)

    fun error(message: String, error: Throwable? = null) = write(Level.ERROR, message, error)

    /** Like the plain calls, but only the first time [key] is seen in this process. */
    fun once(key: String, level: Level, message: String, error: Throwable? = null) {
        if (sink == null || !seen.add(key)) return
        write(level, message, error)
    }

    /**
     * A reading that failed and was swallowed. Refusals the app expects on many devices
     * (no permission, no such file) are debug lines; anything else is a warning with its trace.
     * [what] names the attempt when the caller knows it (a file path); otherwise the code
     * location is taken from the stack trace.
     */
    fun swallowed(error: Throwable, what: String? = null) {
        if (sink == null) return
        val where = what ?: location(error)
        // By name, because this file must not depend on Android: a package that is not installed.
        val expected = error is SecurityException || error is IOException ||
            error.javaClass.simpleName == "NameNotFoundException"
        if (expected && !debugEnabled) return
        val summary = "${error.javaClass.simpleName}: ${error.message}"
        if (expected) {
            once("$where|${error.javaClass.name}", Level.DEBUG, "Not readable at $where ($summary)")
        } else {
            once("$where|${error.javaClass.name}", Level.WARN, "Unexpected failure at $where ($summary)", error)
        }
    }

    /** The innermost frame of this app's own code, e.g. "SecurityReader.kt:57". */
    private fun location(error: Throwable): String {
        val frame = error.stackTrace.firstOrNull {
            it.className.startsWith(ownPackage) && it.className != AppLog::class.java.name
        }
        return if (frame == null) "unknown location" else "${frame.fileName ?: frame.className}:${frame.lineNumber}"
    }

    private fun write(level: Level, message: String, error: Throwable?) {
        if (level == Level.DEBUG && !debugEnabled) return
        sink?.write(level, message, error)
    }

    /** For tests: forget what has been logged. */
    fun reset() {
        seen.clear()
    }
}
