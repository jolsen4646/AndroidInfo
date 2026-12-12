package com.example.androidinfo.data.readers

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.InputDevice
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
        return VibratorSnapshot(
            present = vibrator.hasVibrator(),
            amplitudeControl = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) guarded { vibrator.hasAmplitudeControl() } else null,
            count = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) guarded { manager!!.vibratorIds.size } else null,
            effects = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) guarded { effects(vibrator) } else null,
            primitives = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) guarded { primitives(vibrator) } else null,
            resonantFrequency = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                guarded { vibrator.resonantFrequency }?.takeUnless { it.isNaN() }
            } else {
                null
            },
        )
    }

    private fun effects(vibrator: Vibrator): List<Pair<String, Boolean?>> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return emptyList()
        val effects = listOf(
            "Click" to VibrationEffect.EFFECT_CLICK,
            "Double click" to VibrationEffect.EFFECT_DOUBLE_CLICK,
            "Heavy click" to VibrationEffect.EFFECT_HEAVY_CLICK,
            "Tick" to VibrationEffect.EFFECT_TICK,
        )
        val support = vibrator.areEffectsSupported(*effects.map { it.second }.toIntArray())
        return effects.mapIndexed { index, (name, _) ->
            name to when (support[index]) {
                Vibrator.VIBRATION_EFFECT_SUPPORT_YES -> true
                Vibrator.VIBRATION_EFFECT_SUPPORT_NO -> false
                else -> null
            }
        }
    }

    private fun primitives(vibrator: Vibrator): List<Pair<String, Boolean>> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return emptyList()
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
        return primitives.mapIndexed { index, (name, _) -> name to support[index] }
    }
}
