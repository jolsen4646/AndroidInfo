package com.example.androidinfo

import com.example.androidinfo.data.InfoAction
import com.example.androidinfo.data.cards.SensorCard
import com.example.androidinfo.data.readers.SensorSnapshot
import com.example.androidinfo.tests.SensorValues
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SensorValuesTest {
    @Test
    fun knownSensorsHaveUnits() {
        assertEquals("x 0.00  y 9.81  z -0.12 m/s²", SensorValues.describe(1, listOf(-0.001f, 9.81f, -0.123f)))
        assertEquals("-1.00e+30 °C", SensorValues.describe(13, listOf(-1e30f)))
        assertEquals("120.00 lx", SensorValues.describe(5, listOf(120f, 0f, 0f)))
        assertEquals("4711 steps since the last restart", SensorValues.describe(19, listOf(4711f)))
    }

    @Test
    fun otherSensorsShowPlainNumbers() {
        assertEquals("1.00, 2.00", SensorValues.describe(65_536, listOf(1f, 2f)))
        assertEquals("1.00, 1.00, 1.00, 1.00, 1.00, 1.00, …", SensorValues.describe(65_536, List(9) { 1f }))
        assertEquals("Event without a value", SensorValues.describe(65_536, listOf()))
        assertEquals("3.00", SensorValues.describe(1, listOf(3f))) // An accelerometer that breaks the rules.
    }

    @Test
    fun stepsNeedAPermissionFromAndroid10() {
        assertFalse(SensorValues.needsPermission(19, 28))
        assertTrue(SensorValues.needsPermission(19, 29))
        assertFalse(SensorValues.needsPermission(5, 37))
    }

    @Test
    fun aDeviceWithoutSensorsHasNothingToTest() {
        fun actions(sensors: List<SensorSnapshot>) = SensorCard.section(sensors).groups.flatMap { it.items }.mapNotNull { it.action }
        assertTrue(actions(listOf()).isEmpty())
        assertEquals(listOf(InfoAction.TestSensors), actions(listOf(SensorSnapshot("Light", "X", "android.sensor.light", 1f, 1f, false))))
    }
}
