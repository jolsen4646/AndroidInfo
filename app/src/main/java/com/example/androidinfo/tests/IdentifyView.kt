package com.example.androidinfo.tests

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.MotionEvent
import android.view.View

/**
 * Shows which display this is, over whatever is there, dimmed by 80%. Any touch calls [onTouched].
 *
 * An ordinary View, not Compose, so that it works both on the main screen and on a second one.
 */
@SuppressLint("ViewConstructor")
class IdentifyView(
    context: Context,
    private val number: String,
    private val lines: List<String>,
    private val onTouched: () -> Unit,
) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }

    init {
        keepScreenOn = true
        contentDescription = "Display $number"
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(DIM)
        val centre = width / 2f
        val side = minOf(width, height)
        paint.textSize = fitted(number, side * 0.45f)
        var baseline = height / 2f + paint.textSize * 0.2f
        canvas.drawText(number, centre, baseline, paint)
        for (line in lines) {
            paint.textSize = fitted(line, side * 0.06f)
            baseline += side * 0.09f
            canvas.drawText(line, centre, baseline, paint)
        }
    }

    /** [size], or as much of it as fits the width. */
    private fun fitted(text: String, size: Float): Float {
        paint.textSize = size
        return size * minOf(1f, width * 0.9f / paint.measureText(text).coerceAtLeast(1f))
    }

    @SuppressLint("ClickableViewAccessibility") // Closes on touching, not on letting go.
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) onTouched()
        return true
    }

    private companion object {
        val DIM = Color.argb(204, 0, 0, 0)
    }
}
