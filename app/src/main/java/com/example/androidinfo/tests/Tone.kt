package com.example.androidinfo.tests

import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * A point on the grid of the speaker test, from 0 to 1 each way: [x] goes from left to right, and
 * [y] from the lowest pitch to the highest.
 */
data class ToneSetting(val x: Float, val y: Float) {
    /** Equal steps on the grid sound like equal steps in pitch. */
    val hz: Double get() = LOW_HZ * (HIGH_HZ / LOW_HZ).pow(y.toDouble())

    // Equal power, so that it stays about as loud from one side to the other. cos and sin only come
    // close to zero, and at an edge the other side must be silent.
    val left: Double get() = if (x >= 1f) 0.0 else cos(x * PI / 2)
    val right: Double get() = if (x <= 0f) 0.0 else sin(x * PI / 2)

    fun moved(right: Float = 0f, up: Float = 0f) = at(x + right, y + up)

    /** "1.0 kHz · Center" */
    fun describe(): String {
        val pitch = if (hz < 999.5) "${hz.roundToInt()} Hz" else String.format(Locale.US, "%.1f kHz", hz / 1_000)
        val percent = (abs(x - 0.5f) * 200).roundToInt()
        val side = when {
            percent == 0 -> "Center"
            x <= 0f -> "Left only"
            x >= 1f -> "Right only"
            else -> "$percent% ${if (x < 0.5f) "left" else "right"}"
        }
        return "$pitch · $side"
    }

    companion object {
        // What people can hear, more or less, with 1 kHz exactly in the middle.
        const val LOW_HZ = 50.0
        const val HIGH_HZ = 20_000.0
        val CENTER = ToneSetting(0.5f, 0.5f)

        /** This close to the left or right edge counts as on it: a finger rarely ends exactly there. */
        private const val EDGE = 0.04f

        /** The nearest point on the grid, for a finger that leaves it. */
        fun at(x: Float, y: Float): ToneSetting {
            val side = if (x < EDGE) 0f else if (x > 1 - EDGE) 1f else x
            return ToneSetting(side, y.coerceIn(0f, 1f))
        }
    }
}

/**
 * The sound of the speaker test, as 16-bit stereo samples, left and right in turn. Each buffer goes
 * on where the last one ended and glides to the new setting, because a jump would be heard as a click.
 */
class ToneGenerator(private val sampleRate: Int) {
    private var phase = 0.0
    private var hz = 0.0
    private var left = 0.0
    private var right = 0.0

    /** Fills [samples] on the way to [setting], or fades out if that is null. */
    fun fill(samples: ShortArray, setting: ToneSetting?) {
        val frames = samples.size / 2
        // Out of silence there is no pitch to glide from.
        if (left == 0.0 && right == 0.0 && setting != null) hz = setting.hz
        val hzStep = ((setting?.hz ?: hz) - hz) / frames
        val leftStep = ((setting?.left ?: 0.0) - left) / frames
        val rightStep = ((setting?.right ?: 0.0) - right) / frames
        for (frame in 0 until frames) {
            hz += hzStep
            left += leftStep
            right += rightStep
            phase = (phase + hz / sampleRate) % 1.0
            val value = PEAK * sin(2 * PI * phase)
            samples[frame * 2] = (value * left).roundToInt().toShort()
            samples[frame * 2 + 1] = (value * right).roundToInt().toShort()
        }
        // Without the rounding errors of all those steps, so that silence is silence.
        hz = setting?.hz ?: hz
        left = setting?.left ?: 0.0
        right = setting?.right ?: 0.0
    }

    companion object {
        /** Half of full scale: clear, without the distortion a small speaker adds at its limit. */
        const val PEAK = 16_384
    }
}
