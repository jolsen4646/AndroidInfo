package com.example.androidinfo.tests

/** The look shared by the full-screen overlays: Identify displays and the NFC antenna locator. */
object OverlayStyle {
    /** How much black covers what was on the screen. */
    const val DIM = 0.8f

    /** From the edges of the screen, and of cutouts, to the text at the bottom. */
    const val MARGIN_DP = 24

    /** Between two lines of that text. */
    const val LINE_GAP_DP = 6

    /** One line at the bottom. Sizes in sp, since every display has its own density. */
    data class Line(val text: String, val size: Float, val height: Float, val letterSpacing: Float, val medium: Boolean)
}
