package com.example.androidinfo.data.readers

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.InputDevice
import androidx.annotation.RequiresApi
import com.example.androidinfo.data.guarded

data class InputDeviceSnapshot(
    val name: String,
    /** The `InputDevice.SOURCE_*` bitmask. */
    val sources: Int,
    /** Null before API 29. */
    val external: Boolean?,
    val vendorId: Int,
    val productId: Int,
)

/** Hz. [natural] is where the motor is strongest; null when not reported. */
data class FrequencyRange(val low: Float, val high: Float, val natural: Float?)

/**
 * A short vibration that Android or the device brings along: a finished effect, or a [primitive],
 * from which apps put together their own. [id] is Android's number for it, within its kind.
 */
data class BuiltInEffect(val name: String, val id: Int, val primitive: Boolean)

data class VibratorSnapshot(
    val present: Boolean,
    /** Null before API 26. */
    val amplitudeControl: Boolean?,
    /** Null before API 31. */
    val count: Int?,
    /** Effect name to supported (null = the device does not say); null before API 30. */
    val effects: List<Pair<String, Boolean?>>?,
    /** Primitive name to supported; null before API 30. */
    val primitives: List<Pair<String, Boolean>>?,
    /** Hz; null before API 34 or when not reported. */
    val resonantFrequency: Float?,
    /** Whether an app can set the frequency; null before API 36. */
    val frequencyControl: Boolean?,
    /** What an app can set it to; null without frequency control. */
    val frequencyRange: FrequencyRange?,
    /** Only those that the device says it supports; empty before API 30, which cannot tell. */
    val builtInEffects: List<BuiltInEffect> = emptyList(),
)

data class InputSnapshot(val devices: List<InputDeviceSnapshot>, val vibrator: VibratorSnapshot?)

object InputReader {
    fun read(context: Context): InputSnapshot = InputSnapshot(
        devices = guarded { InputDevice.getDeviceIds().toList() }.orEmpty()
            .mapNotNull { id -> guarded { InputDevice.getDevice(id) } }
            .filterNot { it.isVirtual }
            .map {
                InputDeviceSnapshot(
                    name = it.name,
                    sources = it.sources,
                    external = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) it.isExternal else null,
                    vendorId = it.vendorId,
                    productId = it.productId,
                )
            }
            .sortedBy { it.name },
        vibrator = guarded { vibrator(context) },
    )

    private fun vibrator(context: Context): VibratorSnapshot {
        val manager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
        } else {
            null
        }
        @Suppress("DEPRECATION") // The manager above replaces this from API 31.
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            manager!!.defaultVibrator
        } else {
            context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        val frequencyControl = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) guarded { vibrator.areEnvelopeEffectsSupported() } else null
        val effects = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) guarded { effects(vibrator) } else null
        val primitives = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) guarded { primitives(vibrator) } else null
        return VibratorSnapshot(
            present = vibrator.hasVibrator(),
            amplitudeControl = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) guarded { vibrator.hasAmplitudeControl() } else null,
            count = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) guarded { manager!!.vibratorIds.size } else null,
            effects = effects?.map { [effect, supported] -> effect.name to supported },
            primitives = primitives?.map { [effect, supported] -> effect.name to supported },
            resonantFrequency = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                guarded { vibrator.resonantFrequency }?.takeUnless { it.isNaN() }
            } else {
                null
            },
            frequencyControl = frequencyControl,
            frequencyRange = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA && frequencyControl == true) guarded { range(vibrator) } else null,
            builtInEffects = (effects.orEmpty() + primitives.orEmpty()).filter { it.second == true }.map { it.first },
        )
    }

    @RequiresApi(Build.VERSION_CODES.BAKLAVA)
    private fun range(vibrator: Vibrator): FrequencyRange? = vibrator.frequencyProfile
        ?.takeIf { it.minFrequencyHz > 0 && it.maxFrequencyHz > it.minFrequencyHz }
        ?.let { FrequencyRange(it.minFrequencyHz, it.maxFrequencyHz, vibrator.resonantFrequency.takeUnless(Float::isNaN)) }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun effects(vibrator: Vibrator): List<Pair<BuiltInEffect, Boolean?>> {
        val effects = listOf(
            "Click" to VibrationEffect.EFFECT_CLICK,
            "Double click" to VibrationEffect.EFFECT_DOUBLE_CLICK,
            "Heavy click" to VibrationEffect.EFFECT_HEAVY_CLICK,
            "Tick" to VibrationEffect.EFFECT_TICK,
        )
        val support = vibrator.areEffectsSupported(*effects.map { it.second }.toIntArray())
        return effects.mapIndexed { index, [name, id] ->
            BuiltInEffect(name, id, primitive = false) to when (support[index]) {
                Vibrator.VIBRATION_EFFECT_SUPPORT_YES -> true
                Vibrator.VIBRATION_EFFECT_SUPPORT_NO -> false
                else -> null
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun primitives(vibrator: Vibrator): List<Pair<BuiltInEffect, Boolean>> {
        val primitives = buildList {
            add("Click" to VibrationEffect.Composition.PRIMITIVE_CLICK)
            add("Tick" to VibrationEffect.Composition.PRIMITIVE_TICK)
            add("Quick rise" to VibrationEffect.Composition.PRIMITIVE_QUICK_RISE)
            add("Slow rise" to VibrationEffect.Composition.PRIMITIVE_SLOW_RISE)
            add("Quick fall" to VibrationEffect.Composition.PRIMITIVE_QUICK_FALL)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add("Low tick" to VibrationEffect.Composition.PRIMITIVE_LOW_TICK)
                add("Spin" to VibrationEffect.Composition.PRIMITIVE_SPIN)
                add("Thud" to VibrationEffect.Composition.PRIMITIVE_THUD)
            }
        }
        val support = vibrator.arePrimitivesSupported(*primitives.map { it.second }.toIntArray())
        return primitives.mapIndexed { index, [name, id] -> BuiltInEffect(name, id, primitive = true) to support[index] }
    }
}
