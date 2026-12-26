package com.example.androidinfo.tests

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import kotlin.math.roundToInt

/**
 * Shows which display this is, over whatever is there, dimmed: the number and name in the middle,
 * [lines] at the bottom. Any touch calls [onTouched].
 *
 * An ordinary View, not Compose, so that it works both on the main screen and on a second one.
 */
@SuppressLint("ViewConstructor")
class IdentifyView(
    context: Context,
    private val number: String,
    private val name: String,
    private val lines: List<OverlayStyle.Line>,
    private val onTouched: () -> Unit,
) : View(context) {
    private val large = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        isFakeBoldText = true
    }
    private val small = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
    }
    private val numberBounds = Rect()
    private val nameBounds = Rect()
    private var bottomInset = 0

    init {
        keepScreenOn = true
        contentDescription = "Display $number"
        ViewCompat.setOnApplyWindowInsetsListener(this) { _, insets ->
            bottomInset = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()).bottom
            invalidate()
            insets
        }
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(DIM)
        drawMiddle(canvas, drawLines(canvas))
    }

    /** Returns where the text begins. */
    private fun drawLines(canvas: Canvas): Float {
        val margin = px(TypedValue.COMPLEX_UNIT_DIP, OverlayStyle.MARGIN_DP.toFloat())
        var bottom = height - bottomInset - margin
        for (line in lines.asReversed()) {
            small.typeface = if (line.medium) MEDIUM else Typeface.DEFAULT
            small.letterSpacing = line.letterSpacing / line.size
            small.textSize = px(TypedValue.COMPLEX_UNIT_SP, line.size)
            small.textSize *= minOf(1f, (width - 2 * margin) / small.measureText(line.text).coerceAtLeast(1f))
            val top = bottom - px(TypedValue.COMPLEX_UNIT_SP, line.height)
            canvas.drawText(line.text, width / 2f, (top + bottom - small.ascent() - small.descent()) / 2, small)
            bottom = top - px(TypedValue.COMPLEX_UNIT_DIP, OverlayStyle.LINE_GAP_DP.toFloat())
        }
        return bottom
    }

    /** Number and name as one block, centred by what is drawn, not by the font's wider line height. */
    private fun drawMiddle(canvas: Canvas, limit: Float) {
        val side = minOf(width, height)
        var numberSize = fitted(number, side * 0.45f, numberBounds)
        var nameSize = fitted(name, side * 0.06f, nameBounds)
        var gap = side * 0.045f
        fun blockHeight() = numberBounds.height() + gap + nameBounds.height()
        // On a very low screen the block shrinks, so that it stays centred and clear of the text below.
        val scale = ((2 * limit - height) / blockHeight()).coerceIn(0.1f, 1f)
        if (scale < 1f) {
            numberSize = fitted(number, numberSize * scale, numberBounds)
            nameSize = fitted(name, nameSize * scale, nameBounds)
            gap *= scale
        }
        val top = (height - blockHeight()) / 2
        large.textSize = numberSize
        canvas.drawText(number, width / 2f - numberBounds.exactCenterX(), top - numberBounds.top, large)
        large.textSize = nameSize
        canvas.drawText(name, width / 2f - nameBounds.exactCenterX(), top + numberBounds.height() + gap - nameBounds.top, large)
    }

    /** [size], or as much of it as fits the width. Leaves the extent of the drawn text in [bounds]. */
    private fun fitted(text: String, size: Float, bounds: Rect): Float {
        large.textSize = size
        large.textSize = size * minOf(1f, width * 0.9f / large.measureText(text).coerceAtLeast(1f))
        large.getTextBounds(text, 0, text.length, bounds)
        return large.textSize
    }

    private fun px(unit: Int, value: Float) = TypedValue.applyDimension(unit, value, resources.displayMetrics)

    @SuppressLint("ClickableViewAccessibility") // Closes on touching, not on letting go.
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) onTouched()
        return true
    }

    private companion object {
        val DIM = Color.argb((OverlayStyle.DIM * 255).roundToInt(), 0, 0, 0)
        val MEDIUM: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
}
