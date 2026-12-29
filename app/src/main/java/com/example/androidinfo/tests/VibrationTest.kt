package com.example.androidinfo.tests

import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.annotation.RequiresApi
import com.example.androidinfo.data.AppLog
import com.example.androidinfo.data.guarded
import com.example.androidinfo.data.readers.BuiltInEffect
import com.example.androidinfo.data.readers.FrequencyRange
import com.example.androidinfo.data.readers.VibratorSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class VibrationState(
    val controls: VibrationControls,
    val setting: VibrationSetting,
    val pattern: VibrationPattern = VibrationPattern.STEADY,
    val builtInEffects: List<BuiltInEffect> = emptyList(),
    val running: Boolean = false,
    val failed: Boolean = false,
)

/**
 * Vibrates until it is stopped, with as much control as the motor allows. Android takes a vibration
 * as a finished piece, so a change while it runs replaces the piece.
 */
class VibrationTest(context: Context, motor: VibratorSnapshot?) {
    @Suppress("DEPRECATION") // The replacement needs API 31, and gives the same vibrator.
    private val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
    private val _state = MutableStateFlow(
        VibrationState(
            controls = VibrationControls(strength = motor?.amplitudeControl == true, range = motor?.frequencyRange),
            setting = VibrationSetting.center(motor?.frequencyRange),
            builtInEffects = motor?.builtInEffects.orEmpty(),
        ),
    )
    val state: StateFlow<VibrationState> = _state.asStateFlow()

    private val handler = Handler(Looper.getMainLooper())
    private val replace = Runnable { play() }
    private var replaced = 0L

    /** Whether the vibration sent last is one that repeats. */
    private var repeating = false

    fun start() {
        _state.update { it.copy(running = true, failed = false) }
        AppLog.info("Vibration test: started")
        play()
    }

    fun stop() {
        if (!state.value.running) return
        _state.update { it.copy(running = false) }
        silence()
        AppLog.info("Vibration test: stopped")
    }

    fun move(setting: VibrationSetting) = change { it.copy(setting = setting) }

    fun choose(pattern: VibrationPattern) = change { it.copy(pattern = pattern) }

    fun center() = move(VibrationSetting.center(state.value.controls.range))

    /** Once, at its own strength. It takes the place of a running vibration. */
    fun play(effect: BuiltInEffect) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        stop()
        _state.update { it.copy(failed = false) }
        attempt {
            vibrate(
                if (effect.primitive) {
                    VibrationEffect.startComposition().addPrimitive(effect.id).compose()
                } else {
                    VibrationEffect.createPredefined(effect.id)
                },
            )
            AppLog.info("Vibration test: built-in effect")
        }
    }

    fun close() = stop()

    /** The newest change always gets through, but not more often than the motor can follow. */
    private fun change(next: (VibrationState) -> VibrationState) {
        val before = state.value
        _state.update(next)
        if (state.value == before || !before.running) return
        handler.removeCallbacks(replace)
        handler.postDelayed(replace, (replaced + REPLACE_MS - SystemClock.uptimeMillis()).coerceAtLeast(0))
    }

    private fun silence() {
        handler.removeCallbacks(replace)
        repeating = false
        guarded { vibrator.cancel() }
    }

    private fun play() {
        val now = state.value
        if (!now.running) return
        handler.removeCallbacks(replace)
        replaced = SystemClock.uptimeMillis()
        attempt {
            val range = now.controls.range
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA && range != null -> {
                    val effect = envelope(now, range)
                    val wasRepeating = repeating
                    repeating = now.pattern.offMs > 0
                    if (repeating) {
                        vibrate(VibrationEffect.createRepeatingEffect(effect))
                    } else {
                        // The Pixel 10 (Android 17) accepts a minute in one piece, but refuses to repeat
                        // anything of 10 seconds or more (5 seconds work), and an app is not told. Shorter
                        // rounds would be felt as a dip each time, so a new minute is sent instead.
                        // Android ignores a vibration that ends while a repeating one runs.
                        if (wasRepeating) vibrator.cancel()
                        vibrate(effect)
                        handler.postDelayed(replace, now.pattern.onMs)
                    }
                }
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O -> vibrate(waveform(now))
                else -> {
                    @Suppress("DEPRECATION") // VibrationEffect needs API 26.
                    vibrator.vibrate(longArrayOf(0, now.pattern.onMs, now.pattern.offMs), 0)
                }
            }
        }
    }

    private fun attempt(vibration: () -> Unit) {
        try {
            vibration()
        } catch (e: Exception) {
            AppLog.info("Vibration test: failed, ${e.javaClass.simpleName}")
            silence()
            _state.update { it.copy(running = false, failed = true) }
        }
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun vibrate(effect: VibrationEffect) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            vibrator.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_MEDIA))
        } else {
            vibrator.vibrate(effect)
        }
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun waveform(now: VibrationState): VibrationEffect {
        val strength = if (now.controls.strength) now.setting.amplitude else VibrationEffect.DEFAULT_AMPLITUDE
        // Android leaves out a time of 0.
        return VibrationEffect.createWaveform(longArrayOf(now.pattern.onMs, now.pattern.offMs), intArrayOf(strength, 0), 0)
    }

    @RequiresApi(Build.VERSION_CODES.BAKLAVA)
    private fun envelope(now: VibrationState, range: FrequencyRange): VibrationEffect {
        val hz = now.setting.hz(range)
        val limits = vibrator.envelopeEffectInfo
        val builder = VibrationEffect.WaveformEnvelopeBuilder().setInitialFrequencyHz(hz)
        for (step in VibrationSetting.steps(now.pattern, now.setting.x, limits.minControlPointDurationMillis, limits.maxControlPointDurationMillis)) {
            builder.addControlPoint(step.strength, hz, step.ms)
        }
        return builder.build()
    }

    private companion object {
        /** The shortest time between two changes while a finger moves. */
        const val REPLACE_MS = 100L
    }
}
