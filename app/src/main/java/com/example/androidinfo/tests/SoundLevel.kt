package com.example.androidinfo.tests

import kotlin.math.log10
import kotlin.math.sqrt

/** How loud a piece of sound is, in decibels below the loudest a microphone can report (0 dB). Pure. */
object SoundLevel {
    /** Quieter than this is shown as an empty bar. */
    private const val QUIETEST_DB = -70f
    private const val FULL_SCALE = 32_768.0

    /** The average level, or null when every sample is zero, which no working microphone reports. */
    fun decibels(samples: ShortArray, count: Int): Float? {
        var sum = 0.0
        for (i in 0 until count) sum += samples[i].toDouble() * samples[i]
        if (sum == 0.0) return null
        return (20 * log10(sqrt(sum / count) / FULL_SCALE)).toFloat()
    }

    /** From 0 to 1, for the bar. */
    fun fraction(decibels: Float): Float = ((decibels - QUIETEST_DB) / -QUIETEST_DB).coerceIn(0f, 1f)
}
