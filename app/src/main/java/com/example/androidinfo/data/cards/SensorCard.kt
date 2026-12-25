package com.example.androidinfo.data.cards

import com.example.androidinfo.data.InfoAction
import com.example.androidinfo.data.InfoItem
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.group
import com.example.androidinfo.data.readers.SensorSnapshot

object SensorCard {
    fun section(sensors: List<SensorSnapshot>): InfoSection = InfoSection(
        id = "sensors",
        title = "Sensors (${sensors.size})",
        groups = listOfNotNull(
            // First, because the list is long.
            group { item(InfoItem("Live sensor values", "Shows what each sensor reports now", action = InfoAction.TestSensors)) }
                .takeIf { sensors.isNotEmpty() },
            group {
                if (sensors.isEmpty()) row("Sensors") { "None reported" }
                for (sensor in sensors) {
                    item(
                        InfoItem(
                            sensor.name,
                            "${sensor.vendor}\n" +
                                "${sensor.type.removePrefix("android.sensor.")} · " +
                                "range ${sensor.maximumRange} · ${sensor.powerMa} mA" +
                                if (sensor.wakeUp) " · wake-up" else "",
                        ),
                    )
                }
            },
        ),
    )
}
