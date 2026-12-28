package com.example.androidinfo.tests

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.view.MotionEvent
import android.view.View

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
    private val lines: List<String>,
    fonts: OverlayStyle.Fonts,
    private val onTouched: () -> Unit,
) : View(context) {
    private val large = Paint(Paint.ANTI_ALIAS_FLAG).apply { isFakeBoldText = true }
    private val text = OverlayText(this, fonts)
    private val numberBounds = Rect()
    private val nameBounds = Rect()

    init {
        keepScreenOn = true
        contentDescription = "Display $number"
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(OverlayStyle.dimColour)
        drawMiddle(canvas, text.draw(canvas, lines))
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
        val outline = OverlayStyle.OUTLINE_DP * resources.displayMetrics.density
        large.textSize = numberSize
        canvas.drawOutlined(number, width / 2f - numberBounds.exactCenterX(), top - numberBounds.top, large, outline)
        large.textSize = nameSize
        val nameTop = top + numberBounds.height() + gap
        canvas.drawOutlined(name, width / 2f - nameBounds.exactCenterX(), nameTop - nameBounds.top, large, outline)
    }

    /** [size], or as much of it as fits the width. Leaves the extent of the drawn text in [bounds]. */
    private fun fitted(text: String, size: Float, bounds: Rect): Float {
        large.textSize = size
        large.textSize = size * minOf(1f, width * 0.9f / large.measureText(text).coerceAtLeast(1f))
        large.getTextBounds(text, 0, text.length, bounds)
        return large.textSize
    }

    @SuppressLint("ClickableViewAccessibility") // Closes on touching, not on letting go.
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) onTouched()
        return true
    }
}
