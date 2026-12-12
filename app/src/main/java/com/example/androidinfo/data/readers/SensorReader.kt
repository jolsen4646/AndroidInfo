package com.example.androidinfo.data.readers

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorManager

data class SensorSnapshot(
    val name: String,
    val vendor: String,
    val type: String,
    val maximumRange: Float,
    val powerMa: Float,
    val wakeUp: Boolean,
)

object SensorReader {
    fun read(context: Context): List<SensorSnapshot> {
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        return manager.getSensorList(Sensor.TYPE_ALL).sortedBy { it.name.lowercase() }.map {
            SensorSnapshot(it.name, it.vendor, it.stringType, it.maximumRange, it.power, it.isWakeUpSensor)
        }
    }
}
