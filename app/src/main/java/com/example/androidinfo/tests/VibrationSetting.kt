package com.example.androidinfo.tests

import com.example.androidinfo.data.readers.FrequencyRange
import kotlin.math.roundToInt

/** What the vibration test repeats until it is stopped. */
enum class VibrationPattern(val title: String, val onMs: Long, val offMs: Long) {
    /** A minute at a time, because some devices leave a tiny gap where it starts over. */
    STEADY("Steady", 60_000, 0),
    SHORT("Short pulses", 100, 200),
    LONG("Long pulses", 600, 400),
}

/** What an app can change about a device's vibration. A motor with a [range] has strength control too. */
data class VibrationControls(val strength: Boolean, val range: FrequencyRange?)

/** One step on the way of a vibration: [strength] from 0 to 1, reached [ms] after the step before. */
data class VibrationStep(val strength: Float, val ms: Long)

/**
 * A point on the grid of the vibration test, from 0 to 1 each way: [x] is the strength, compared with
 * the most the motor can do at that frequency, and [y] goes from its lowest frequency to its highest.
 */
data class VibrationSetting(val x: Float, val y: Float) {
    fun hz(range: FrequencyRange): Float = range.low + (range.high - range.low) * y

    /** As Android takes it before version 16: 1 to 255. */
    val amplitude: Int get() = (x * 255).roundToInt().coerceIn(1, 255)

    fun moved(right: Float = 0f, up: Float = 0f) = at(x + right, y + up)

    /** "135 Hz · 50%", or null where nothing can be changed. */
    fun describe(controls: VibrationControls): String? {
        val strength = "${(x * 100).roundToInt()}%"
        return when {
            controls.range != null -> "${hz(controls.range).roundToInt()} Hz · $strength"
            controls.strength -> "Strength $strength"
            else -> null
        }
    }

    companion object {
        /** Below this there would be nothing to feel, and zero means off. */
        const val WEAKEST = 0.05f

        /** Medium strength, at the frequency the motor is built for. */
        fun center(range: FrequencyRange?) = VibrationSetting(0.5f, range?.let(::natural) ?: 0.5f)

        /** Where on the grid the motor's natural frequency is, or null when it is not reported. */
        fun natural(range: FrequencyRange): Float? =
            range.natural?.takeIf { range.high > range.low && it in range.low..range.high }?.let { (it - range.low) / (range.high - range.low) }

        /** The nearest point on the grid, for a finger that leaves it. */
        fun at(x: Float, y: Float) = VibrationSetting(x.coerceIn(WEAKEST, 1f), y.coerceIn(0f, 1f))

        /**
         * One round of [pattern] for a motor with frequency control. Every step has to last between
         * [shortest] and [longest] milliseconds, so the long ones are divided.
         */
        fun steps(pattern: VibrationPattern, strength: Float, shortest: Long, longest: Long): List<VibrationStep> = buildList {
            fun hold(level: Float, ms: Long) {
                val parts = ((ms + longest - 1) / longest).coerceAtLeast(1)
                repeat(parts.toInt()) { add(VibrationStep(level, (ms / parts).coerceIn(shortest, longest))) }
            }
            add(VibrationStep(strength, shortest))
            hold(strength, pattern.onMs - shortest)
            add(VibrationStep(0f, shortest))
            if (pattern.offMs > 0) hold(0f, pattern.offMs - shortest)
        }
    }
}
