package com.example.androidinfo.nfc

/** What the platform reports about NFC antennas, in millimetres. */
data class NfcAntennaData(
    val deviceWidthMm: Int,
    val deviceHeightMm: Int,
    val foldable: Boolean,
    /** (x, y) of each antenna; origin is the device's top-left corner, facing the screen in portrait. */
    val antennas: List<Pair<Int, Int>>,
    /** True for the built-in sample used to preview the overlay on devices that report nothing. */
    val sample: Boolean = false,
)

/** An antenna position in display pixels, origin top-left, in the display's current rotation. */
data class AntennaPlacement(
    val x: Float,
    val y: Float,
    /** True when the antenna lies outside the screen area and was pulled to the nearest edge. */
    val clamped: Boolean,
)

/**
 * Converts an antenna position from device millimetres to display pixels.
 *
 * The platform gives positions relative to the device body, not the screen, and does not say
 * where the screen sits within the body. This assumes the screen is centred, so each bezel is
 * half the difference between body size and screen size.
 */
object NfcAntennaMapper {
    private const val MM_PER_INCH = 25.4f

    /**
     * @param naturalWidthPx display width in its natural (portrait, rotation 0) orientation
     * @param naturalHeightPx display height in its natural orientation
     * @param rotation the display's current rotation in quarter turns (Surface.ROTATION_*: 0..3)
     */
    fun map(
        antennaXMm: Int,
        antennaYMm: Int,
        deviceWidthMm: Int,
        deviceHeightMm: Int,
        naturalWidthPx: Int,
        naturalHeightPx: Int,
        xdpi: Float,
        ydpi: Float,
        rotation: Int,
    ): AntennaPlacement {
        val screenWidthMm = naturalWidthPx / xdpi * MM_PER_INCH
        val screenHeightMm = naturalHeightPx / ydpi * MM_PER_INCH
        val bezelXMm = ((deviceWidthMm - screenWidthMm) / 2f).coerceAtLeast(0f)
        val bezelYMm = ((deviceHeightMm - screenHeightMm) / 2f).coerceAtLeast(0f)

        // Platform origin is the top-left of the device body, the same corner as the screen origin.
        // (The API 34 Javadoc said bottom-left; that was a documentation error, since corrected.)
        val rawX = (antennaXMm - bezelXMm) / MM_PER_INCH * xdpi
        val rawY = (antennaYMm - bezelYMm) / MM_PER_INCH * ydpi

        val x = rawX.coerceIn(0f, naturalWidthPx.toFloat())
        val y = rawY.coerceIn(0f, naturalHeightPx.toFloat())
        val clamped = x != rawX || y != rawY

        val w = naturalWidthPx.toFloat()
        val h = naturalHeightPx.toFloat()
        return when (rotation and 3) {
            1 -> AntennaPlacement(y, w - x, clamped) // natural top edge is on the left
            2 -> AntennaPlacement(w - x, h - y, clamped)
            3 -> AntennaPlacement(h - y, x, clamped) // natural top edge is on the right
            else -> AntennaPlacement(x, y, clamped)
        }
    }
}
