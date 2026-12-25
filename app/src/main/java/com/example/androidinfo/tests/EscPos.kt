package com.example.androidinfo.tests

/**
 * Builds the bytes of a test print in ESC/POS, the command language most receipt printers
 * understand. Pure, so all of it is unit tested. 32 characters and 384 dots fit the narrow
 * 58 mm paper, and so any wider one.
 */
object EscPos {
    const val COLUMNS = 32
    const val DOTS = 384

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

    /**
     * `ESC p`, a pulse of 50 ms, on both of the wires a drawer may be connected to. Which one it
     * uses depends on the drawer, and the other does nothing.
     */
    fun drawer(): ByteArray = INITIALISE + byteArrayOf(0x1B, 0x70, 0, 25, 0xFA.toByte()) + byteArrayOf(0x1B, 0x70, 1, 25, 0xFA.toByte())

    /** [black] says whether the dot at x, y is printed, over [DOTS] by [height]. */
    fun imageTest(height: Int, lines: List<String>, black: (x: Int, y: Int) -> Boolean): ByteArray =
        INITIALISE + raster(DOTS, height, black) + text("\n") + caption(lines) + FEED + CUT

    /**
     * A `GS v 0` raster command: a header, then one bit per dot, leftmost in the high bit. The image
     * goes out in one piece, because some printers leave a gap after each command (LANDI M20).
     */
    fun raster(width: Int, height: Int, black: (x: Int, y: Int) -> Boolean): ByteArray {
        val rowBytes = (width + 7) / 8
        val header = byteArrayOf(0x1D, 0x76, 0x30, 0, low(rowBytes), high(rowBytes), low(height), high(height))
        return header + ByteArray(rowBytes * height) { index ->
            val y = index / rowBytes
            val left = index % rowBytes * 8
            (0 until 8).fold(0) { bits, bit ->
                val x = left + bit
                (bits shl 1) or (if (x < width && black(x, y)) 1 else 0)
            }.toByte()
        }
    }

    /**
     * The two standard ways to ask about paper. Printers may answer only one of them: `GS r 1` is
     * answered by SUNMI's, `DLE EOT 4` by the LANDI M20's.
     */
    enum class PaperQuery(vararg bytes: Byte) {
        TRANSMIT_STATUS(0x1D, 0x72, 1),
        REAL_TIME_STATUS(0x10, 0x04, 4);

        val command: ByteArray = bytes

        /**
         * Whether [answer] says there is no paper. SUNMI's service answers `GS r 1` with the bits
         * that the standard uses for `DLE EOT 4`, so those count for both.
         */
        fun saysNoPaper(answer: Int): Boolean =
            answer and 0x60 == 0x60 || (this == TRANSMIT_STATUS && answer and 0x0C == 0x0C)
    }

    private fun caption(lines: List<String>) = text(lines.joinToString("") { it.take(COLUMNS) + "\n" })

    /** Plain ASCII only: what other characters print as depends on the printer's code page. */
    private fun text(text: String): ByteArray =
        text.map { if (it == '\n' || it in ' '..'~') it else '?' }.joinToString("").toByteArray(Charsets.US_ASCII)

    private fun low(value: Int) = (value and 0xFF).toByte()
    private fun high(value: Int) = (value shr 8).toByte()
}
