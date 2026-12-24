package com.example.androidinfo.tests

import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/** The sound of the speaker test, as 16-bit stereo samples, left and right in turn. */
object Tone {
    const val HZ = 1_000

    /** Half of full scale: clear, without the distortion a small speaker adds at its limit. */
    private const val PEAK = 16_384

    /** Fading in and out over this long avoids a click at either end. */
    private const val FADE_MS = 10

    fun samples(sampleRate: Int, millis: Int, left: Boolean, right: Boolean): ShortArray {
        val frames = sampleRate * millis / 1_000
        val fade = sampleRate * FADE_MS / 1_000
        val samples = ShortArray(frames * 2)
        for (frame in 0 until frames) {
            val volume = minOf(1.0, frame / fade.toDouble(), (frames - 1 - frame) / fade.toDouble())
            val value = (PEAK * volume * sin(2 * PI * HZ * frame / sampleRate)).roundToInt().toShort()
            if (left) samples[frame * 2] = value
            if (right) samples[frame * 2 + 1] = value
        }
        return samples
    }
}
