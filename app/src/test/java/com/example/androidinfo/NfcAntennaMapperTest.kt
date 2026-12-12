package com.example.androidinfo

import com.example.androidinfo.nfc.AntennaPlacement
import com.example.androidinfo.nfc.NfcAntennaMapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NfcAntennaMapperTest {
    // 254 dpi means exactly 10 px per mm. Screen 600 × 1400 px = 60 × 140 mm,
    // in a 70 × 160 mm body: 5 mm side bezels, 10 mm top and bottom bezels.
    private fun map(xMm: Int, yMm: Int, rotation: Int = 0): AntennaPlacement = NfcAntennaMapper.map(
        antennaXMm = xMm,
        antennaYMm = yMm,
        deviceWidthMm = 70,
        deviceHeightMm = 160,
        naturalWidthPx = 600,
        naturalHeightPx = 1400,
        xdpi = 254f,
        ydpi = 254f,
        rotation = rotation,
    )

    private fun assertAt(expectedX: Float, expectedY: Float, actual: AntennaPlacement) {
        assertEquals(expectedX, actual.x, 0.01f)
        assertEquals(expectedY, actual.y, 0.01f)
    }

    @Test
    fun centreOfDeviceIsCentreOfScreen() {
        val placement = map(35, 80)
        assertAt(300f, 700f, placement)
        assertFalse(placement.clamped)
    }

    @Test
    fun yIsMeasuredFromTheTopOfTheDevice() {
        // 40 mm from the top of the body is 30 mm below the 10 mm top bezel.
        assertAt(300f, 300f, map(35, 40))
    }

    @Test
    fun bezelsAreSubtracted() {
        // 15 mm from the left edge is 10 mm into the screen.
        assertAt(100f, 700f, map(15, 80))
    }

    @Test
    fun antennaUnderTheBezelIsClampedToTheScreenEdge() {
        val placement = map(35, 2) // 2 mm from the top of the body: inside the top bezel.
        assertAt(300f, 0f, placement)
        assertTrue(placement.clamped)
    }

    @Test
    fun antennaBeyondTheCornerIsClampedOnBothAxes() {
        val placement = map(0, 0)
        assertAt(0f, 0f, placement)
        assertTrue(placement.clamped)
    }

    @Test
    fun rotationsKeepTheMarkerOverTheSamePhysicalPoint() {
        // A point near the natural top-left: (100, 300) px in portrait.
        assertAt(100f, 300f, map(15, 40, rotation = 0))
        // Rotation 90: natural top edge is on the left, natural left edge is at the bottom.
        assertAt(300f, 500f, map(15, 40, rotation = 1))
        // Rotation 180: upside down.
        assertAt(500f, 1100f, map(15, 40, rotation = 2))
        // Rotation 270: natural top edge is on the right, natural left edge is at the top.
        assertAt(1100f, 100f, map(15, 40, rotation = 3))
    }

    @Test
    fun bodySmallerThanScreenMeansNoBezel() {
        // Bad OEM data (body reported smaller than the panel) must not produce negative bezels.
        val placement = NfcAntennaMapper.map(30, 70, 50, 120, 600, 1400, 254f, 254f, 0)
        assertAt(300f, 700f, placement)
    }
}
