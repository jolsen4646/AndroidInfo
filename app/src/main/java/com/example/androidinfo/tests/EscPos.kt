package com.example.androidinfo.tests

/**
 * Builds the bytes of a test print in ESC/POS, the command language most receipt printers
 * understand. Pure, so all of it is unit tested. 32 characters and 384 dots fit the narrow
 * 58 mm paper, and so any wider one.
 */
object EscPos {
    const val COLUMNS = 32
    const val DOTS = 384

    /** Rows per raster command: small printers have small buffers. */
    private const val BAND_ROWS = 64

    private val INITIALISE = byteArrayOf(0x1B, 0x40)
    private val FEED = byteArrayOf(0x1B, 0x64, 4)

    /** Partial cut. A printer without a cutter ignores it. */
    private val CUT = byteArrayOf(0x1D, 0x56, 0x42, 0)

    val LOGO = """
          \           /
           \ _______ /
          .-'       '-.
         /   O     O   \
        |_______________|
    .-.  _______________  .-.
    | | |               | | |
    | | |               | | |
    | | |               | | |
    '-' |               | '-'
        |_______________|
           |  |   |  |
           |  |   |  |
           '--'   '--'
""".trim('\n')

    fun textTest(lines: List<String>): ByteArray = INITIALISE + text(LOGO + "\n\n") + caption(lines) + FEED + CUT

    /** [black] says whether the dot at x, y is printed, over [DOTS] by [height]. */
    fun imageTest(height: Int, lines: List<String>, black: (x: Int, y: Int) -> Boolean): ByteArray =
        INITIALISE + raster(DOTS, height, black) + text("\n") + caption(lines) + FEED + CUT

    /** `GS v 0` raster commands: a header, then one bit per dot, leftmost in the high bit. */
    fun raster(width: Int, height: Int, black: (x: Int, y: Int) -> Boolean): ByteArray {
        val rowBytes = (width + 7) / 8
        return (0 until height step BAND_ROWS).map { top ->
            val rows = minOf(BAND_ROWS, height - top)
            val header = byteArrayOf(0x1D, 0x76, 0x30, 0, low(rowBytes), high(rowBytes), low(rows), high(rows))
            header + ByteArray(rowBytes * rows) { index ->
                val y = top + index / rowBytes
                val left = index % rowBytes * 8
                (0 until 8).fold(0) { bits, bit ->
                    val x = left + bit
                    (bits shl 1) or (if (x < width && black(x, y)) 1 else 0)
                }.toByte()
            }
        }.fold(ByteArray(0)) { all, band -> all + band }
    }

    private fun caption(lines: List<String>) = text(lines.joinToString("") { it.take(COLUMNS) + "\n" })

    /** Plain ASCII only: what other characters print as depends on the printer's code page. */
    private fun text(text: String): ByteArray =
        text.map { if (it == '\n' || it in ' '..'~') it else '?' }.joinToString("").toByteArray(Charsets.US_ASCII)

    private fun low(value: Int) = (value and 0xFF).toByte()
    private fun high(value: Int) = (value shr 8).toByte()
}
