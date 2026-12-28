package com.example.androidinfo.tests

/** The full-screen patterns, in the order shown. What to look for in each is in `README.md`. */
enum class TestPattern(val title: String, val solid: Int? = null) {
    BLACK("Black", 0xFF000000.toInt()),
    WHITE("White", 0xFFFFFFFF.toInt()),
    RED("Red", 0xFFFF0000.toInt()),
    GREEN("Green", 0xFF00FF00.toInt()),
    BLUE("Blue", 0xFF0000FF.toInt()),
    GREY_GRADIENT("Grey gradient"),
    COLOUR_GRADIENT("Colour gradient"),
    GRID("Grid"),
    FINE_LINES("Fine lines"),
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
