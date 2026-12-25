package com.example.androidinfo.tests

import android.hardware.Sensor
import java.util.Locale

/** Turns a sensor's numbers into text. Pure; the `Sensor.TYPE_*` values are constants. */
object SensorValues {
    /** Sensors the maker has added start here, and nobody says what their numbers mean. */
    private const val FIRST_PRIVATE_TYPE = Sensor.TYPE_DEVICE_PRIVATE_BASE
    private const val VALUES_SHOWN = 6

    fun describe(type: Int, values: List<Float>): String = when (type) {
        Sensor.TYPE_ACCELEROMETER, Sensor.TYPE_GRAVITY, Sensor.TYPE_LINEAR_ACCELERATION -> axes(values, "m/s²")
        Sensor.TYPE_GYROSCOPE -> axes(values, "rad/s")
        Sensor.TYPE_MAGNETIC_FIELD -> axes(values, "µT")
        Sensor.TYPE_LIGHT -> single(values, "lx")
        Sensor.TYPE_PROXIMITY -> single(values, "cm")
        Sensor.TYPE_PRESSURE -> single(values, "hPa")
        Sensor.TYPE_AMBIENT_TEMPERATURE -> single(values, "°C")
        Sensor.TYPE_RELATIVE_HUMIDITY -> single(values, "%")
        Sensor.TYPE_HEART_RATE -> single(values, "beats per minute")
        Sensor.TYPE_HINGE_ANGLE -> single(values, "°")
        Sensor.TYPE_STEP_COUNTER -> values.firstOrNull()?.let { String.format(Locale.US, "%.0f steps since the last restart", it) }
        else -> null
    } ?: plain(values)

    /** Whether Android asks for a permission before it hands over this type, on API level [apiLevel]. */
    fun needsPermission(type: Int, apiLevel: Int): Boolean = when (type) {
        Sensor.TYPE_HEART_RATE, Sensor.TYPE_HEART_BEAT -> true
        Sensor.TYPE_STEP_COUNTER, Sensor.TYPE_STEP_DETECTOR -> apiLevel >= 29
        else -> false
    }

    private fun axes(values: List<Float>, unit: String): String? =
        if (values.size < 3) null else "x ${number(values[0])}  y ${number(values[1])}  z ${number(values[2])} $unit"

    private fun single(values: List<Float>, unit: String): String? = values.firstOrNull()?.let { "${number(it)} $unit" }

    private fun plain(values: List<Float>): String =
        values.take(VALUES_SHOWN).joinToString(", ", postfix = if (values.size > VALUES_SHOWN) ", …" else "", transform = ::number)
            .ifEmpty { "Event without a value" }

    /** Adding zero turns -0.0 into 0.0, which would otherwise flicker. */
    private fun number(value: Float): String = String.format(Locale.US, "%.2f", value).let { if (it == "-0.00") "0.00" else it }

    fun isPrivate(type: Int): Boolean = type >= FIRST_PRIVATE_TYPE
}
