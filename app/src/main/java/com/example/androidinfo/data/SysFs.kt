package com.example.androidinfo.data

import java.io.File

/**
 * Reads of /proc and /sys. Many of these nodes are blocked by SELinux or simply absent on a
 * given device, so every read returns null on failure rather than throwing.
 */
object SysFs {
    fun readTextOrNull(path: String): String? = try {
        File(path).readText().trim().ifEmpty { null }
    } catch (t: Throwable) {
        AppLog.swallowed(t, path)
        null
    }

    fun readLinesOrNull(path: String): List<String>? = try {
        File(path).readLines()
    } catch (t: Throwable) {
        AppLog.swallowed(t, path)
        null
    }

    fun readLongOrNull(path: String): Long? = readTextOrNull(path)?.toLongOrNull()

    fun listOrNull(path: String): List<String>? = try {
        File(path).list()?.toList()
    } catch (t: Throwable) {
        AppLog.swallowed(t, path)
        null
    }
}
