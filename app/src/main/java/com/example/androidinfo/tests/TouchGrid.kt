package com.example.androidinfo.tests

/**
 * Which squares of a screen have been touched, and by how many fingers at once. Only reported
 * points count: joining them up would hide a dead zone that a finger crossed.
 */
class TouchGrid(private val width: Int, private val height: Int, cellSize: Int) {
    val columns = maxOf(1, width / maxOf(1, cellSize))
    val rows = maxOf(1, height / maxOf(1, cellSize))
    private val touched = BooleanArray(columns * rows)
    private val down = mutableSetOf<Int>()

    val total: Int get() = touched.size
    var touchedCount = 0
        private set
    val fingers: Int get() = down.size
    var mostFingers = 0
        private set
    val complete: Boolean get() = touchedCount == total

    fun isTouched(column: Int, row: Int): Boolean = touched[row * columns + column]

    fun fingerDown(id: Int) {
        down += id
        mostFingers = maxOf(mostFingers, down.size)
    }

    fun fingerUp(id: Int) {
        down -= id
    }

    fun allUp() = down.clear()

    fun touch(x: Float, y: Float) {
        if (x < 0 || y < 0 || x > width || y > height) return
        val column = (x * columns / width).toInt().coerceAtMost(columns - 1)
        val row = (y * rows / height).toInt().coerceAtMost(rows - 1)
        val index = row * columns + column
        if (!touched[index]) {
            touched[index] = true
            touchedCount++
        }
    }

    /** The squares, then the fingers. */
    fun summary(): List<String> = listOf("$touchedCount of $total squares", "Fingers: $fingers now, $mostFingers at most")
}
