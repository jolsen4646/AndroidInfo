package com.example.androidinfo

import com.example.androidinfo.data.readers.LocationProviderSnapshot
import com.example.androidinfo.data.readers.LocationReader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LocationSwitchTest {
    private fun switchedOn(vararg providers: Pair<String, Boolean?>) =
        LocationReader.switchedOn(providers.map { [name, on] -> LocationProviderSnapshot(name, on, null, null, null, null, null) })

    @Test
    fun oldVersionsShowTheSwitchInTheirProviders() {
        assertEquals(false, switchedOn("gps" to false, "passive" to true))
        assertEquals(true, switchedOn("gps" to false, "network" to true, "passive" to true))
        assertNull(switchedOn("passive" to true))
        assertNull(switchedOn("gps" to null))
    }
}
