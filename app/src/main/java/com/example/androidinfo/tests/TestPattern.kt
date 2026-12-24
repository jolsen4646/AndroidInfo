package com.example.androidinfo.tests

/** The full-screen patterns, in the order shown, and what each one reveals. */
enum class TestPattern(val title: String, val lookFor: String, val solid: Int? = null) {
    BLACK("Black", "Bright dots are stuck pixels; bright edges are light leaking in", 0xFF000000.toInt()),
    WHITE("White", "Dark dots are dead pixels; look for stains and uneven light", 0xFFFFFFFF.toInt()),
    RED("Red", "Dots of another colour are faulty pixels", 0xFFFF0000.toInt()),
    GREEN("Green", "Dots of another colour are faulty pixels", 0xFF00FF00.toInt()),
    BLUE("Blue", "Dots of another colour are faulty pixels", 0xFF0000FF.toInt()),
    GREY_GRADIENT("Grey gradient", "Even steps above, a smooth change below, no tint of colour"),
    COLOUR_GRADIENT("Colour gradient", "Smooth red, green and blue, without stripes"),
    GRID("Grid", "The red border shows on all four sides, and the circle is round"),
    FINE_LINES("Fine lines", "Lines one pixel wide are sharp, without colour or flicker"),
    ;

    /** The pattern after this one, or null after the last. */
    fun next(): TestPattern? = entries.getOrNull(ordinal + 1)

    companion object {
        const val GREY_STEPS = 16

        /** Brightness 0 to 255 at [position] of [size] pixels, reaching both ends exactly. */
        fun ramp(position: Int, size: Int): Int = if (size <= 1) 255 else (position * 255 + (size - 1) / 2) / (size - 1)

        /** The same in [GREY_STEPS] equal bands. */
        fun step(position: Int, size: Int): Int = position * GREY_STEPS / size * 255 / (GREY_STEPS - 1)
    }
}
