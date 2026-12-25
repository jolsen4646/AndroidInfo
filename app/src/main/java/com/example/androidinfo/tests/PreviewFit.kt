package com.example.androidinfo.tests

/**
 * How to show a camera's picture upright and undistorted. Android stretches it to the view and turns it
 * for the way the device is naturally held, whichever way it is held now, so the rest is up to the app.
 * Scale first, then rotate, both about the centre of the view.
 */
data class PreviewFit(val scaleX: Float, val scaleY: Float, val degrees: Float) {
    companion object {
        /**
         * [width] by [height] is the camera's picture, [sensorOrientation] the turn it needs in degrees,
         * and [rotation] a `Surface.ROTATION_*` value.
         */
        fun of(viewWidth: Int, viewHeight: Int, width: Int, height: Int, sensorOrientation: Int, rotation: Int): PreviewFit {
            val onItsSide = sensorOrientation % 180 != 0
            val uprightWidth = (if (onItsSide) height else width).toFloat()
            val uprightHeight = (if (onItsSide) width else height).toFloat()
            val deviceTurned = rotation % 2 != 0
            val shownWidth = if (deviceTurned) uprightHeight else uprightWidth
            val shownHeight = if (deviceTurned) uprightWidth else uprightHeight
            val scale = minOf(viewWidth / shownWidth, viewHeight / shownHeight)
            return PreviewFit(scale * uprightWidth / viewWidth, scale * uprightHeight / viewHeight, -90f * rotation)
        }

        /** The largest size a preview handles smoothly, or else the smallest there is. */
        fun <T> chooseSize(sizes: List<T>, pixels: (T) -> Int): T? =
            sizes.filter { pixels(it) <= MAX_PIXELS }.maxByOrNull(pixels) ?: sizes.minByOrNull(pixels)

        private const val MAX_PIXELS = 1920 * 1080
    }
}
