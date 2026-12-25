package com.example.androidinfo.tests

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import com.example.androidinfo.data.AppLog
import com.example.androidinfo.data.guarded

/** Listens to every sensor at once. The values are for the screen only: never logged. */
class SensorTest(context: Context) : SensorEventListener {
    /** [value] is null until the sensor has sent something. */
    data class Reading(val name: String, val value: String)

    private val manager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    /** In the order of the Sensors card. */
    private val sensors: List<Sensor> = manager.getSensorList(Sensor.TYPE_ALL).sortedBy { it.name.lowercase() }
    private val latest = HashMap<Sensor, List<Float>>()
    private val refused = HashSet<Sensor>()

    fun start() {
        for (sensor in sensors) {
            if (sensor.reportingMode == Sensor.REPORTING_MODE_ONE_SHOT) continue
            if (guarded { manager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_UI) } != true) refused += sensor
        }
        AppLog.info("Sensor test: listening to ${sensors.size} sensors, ${refused.size} refused")
    }

    fun stop() {
        manager.unregisterListener(this)
        AppLog.info("Sensor test: stopped, ${latest.size} sensors sent values")
    }

    override fun onSensorChanged(event: SensorEvent) {
        latest[event.sensor] = event.values.toList() // Android reuses the array.
    }

    override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit

    fun readings(): List<Reading> = sensors.map { sensor ->
        val values = latest[sensor]
        Reading(
            sensor.name,
            when {
                values != null -> SensorValues.describe(sensor.type, values)
                sensor.reportingMode == Sensor.REPORTING_MODE_ONE_SHOT -> "Reports a single event, such as a wake gesture, so it has no value to show"
                SensorValues.needsPermission(sensor.type, Build.VERSION.SDK_INT) -> "Needs a permission this app does not ask for"
                sensor in refused -> "Android did not allow listening to it"
                else -> "Nothing sent yet"
            },
        )
    }
}
