package com.example.androidinfo.tests

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.TypedValue
import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import kotlin.math.roundToInt

/**
 * The look shared by everything that covers a whole screen: the display tests and the NFC antenna
 * locator. The text is small, white and at the bottom, the first line in the title font and the rest
 * in the body font. Identify displays and the locator leave what was there visible, dimmed; the
 * pattern and touch tests are opaque.
 */
object OverlayStyle {
    /** How much black covers what was on the screen. */
    const val DIM = 0.8f

    /** From the edges of the screen, and of cutouts, to the text at the bottom. */
    const val MARGIN_DP = 24

    /** Between two texts there. */
    const val LINE_GAP_DP = 6

    val dimColour = Color.argb((DIM * 255).roundToInt(), 0, 0, 0)

    /** Sizes in sp, since every display has its own density. */
    data class Font(val size: Float, val height: Float, val letterSpacing: Float, val medium: Boolean)

    data class Fonts(val title: Font, val body: Font)
}

/** Draws the text at the bottom of [view], an ordinary View, in the [OverlayStyle]. */
class OverlayText(private val view: View, private val fonts: OverlayStyle.Fonts) {
    private class Row(val text: String, val font: OverlayStyle.Font, val top: Float)

    private val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val panel = Paint().apply { color = Color.BLACK }
    private var bottomInset = 0

    init {
        ViewCompat.setOnApplyWindowInsetsListener(view) { _, insets ->
            bottomInset = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()).bottom
            view.invalidate()
            insets
        }
    }

    /**
     * Draws [texts], long ones wrapped, and returns where they begin. [onPanel] puts black
     * behind them, for a view whose background may be light.
     */
    fun draw(canvas: Canvas, texts: List<String>, onPanel: Boolean = false): Float {
        val margin = dp(OverlayStyle.MARGIN_DP)
        val end = view.height - bottomInset - margin
        val rows = mutableListOf<Row>()
        var top = end
        var widest = 0f
        for ((index, text) in texts.withIndex().reversed()) {
            val font = if (index == 0) fonts.title else fonts.body
            use(font)
            for (part in wrapped(text, (view.width - 2 * margin).toInt()).asReversed()) {
                top -= sp(font.height)
                rows += Row(part, font, top)
                widest = maxOf(widest, paint.measureText(part))
            }
            if (index > 0) top -= dp(OverlayStyle.LINE_GAP_DP)
        }
        val centre = view.width / 2f
        if (onPanel && rows.isNotEmpty()) {
            val padding = dp(OverlayStyle.LINE_GAP_DP)
            canvas.drawRect(centre - widest / 2 - padding, top - padding, centre + widest / 2 + padding, end + padding, panel)
        }
        for (row in rows) {
            use(row.font)
            canvas.drawText(row.text, centre, row.top + (sp(row.font.height) - paint.ascent() - paint.descent()) / 2, paint)
        }
        return top
    }

    private fun use(font: OverlayStyle.Font) {
        paint.color = Color.WHITE
        paint.typeface = if (font.medium) MEDIUM else Typeface.DEFAULT
        paint.textSize = sp(font.size)
        paint.letterSpacing = font.letterSpacing / font.size
    }

    private fun wrapped(text: String, width: Int): List<String> {
        val layout: Layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, maxOf(1, width)).build()
        return (0 until layout.lineCount).map { text.substring(layout.getLineStart(it), layout.getLineEnd(it)).trim() }
    }

    private fun dp(value: Int) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), view.resources.displayMetrics)

    private fun sp(value: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, value, view.resources.displayMetrics)

    private companion object {
        val MEDIUM: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
}
