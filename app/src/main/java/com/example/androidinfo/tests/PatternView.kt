package com.example.androidinfo.tests

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Shader
import android.view.View

/**
 * Fills the screen with one [pattern]. A tap calls [onTap].
 *
 * An ordinary View, not Compose, so that it works both on the main screen and on a second one.
 */
@SuppressLint("ViewConstructor")
class PatternView(context: Context, fonts: OverlayStyle.Fonts, onTap: () -> Unit) : View(context) {
    var pattern: TestPattern = TestPattern.BLACK
        set(value) {
            field = value
            contentDescription = value.title
            invalidate()
        }

    /** Shown over the pattern. The text gets a black background, so that it can be read on any pattern. */
    var hint: List<String> = emptyList()
        set(value) {
            field = value
            invalidate()
        }
    private val text = OverlayText(this, fonts)
    private val paint = Paint()

    init {
        keepScreenOn = true
        setOnClickListener { onTap() }
    }

    override fun onDraw(canvas: Canvas) {
        paint.reset()
        val solid = pattern.solid
        when {
            solid != null -> canvas.drawColor(solid)
            pattern == TestPattern.GREY_GRADIENT -> bands(canvas, 2) { band, x ->
                val v = if (band == 0) TestPattern.step(x, width) else TestPattern.ramp(x, width)
                Color.rgb(v, v, v)
            }
            pattern == TestPattern.COLOUR_GRADIENT -> bands(canvas, 3) { band, x ->
                val v = TestPattern.ramp(x, width)
                Color.rgb(if (band == 0) v else 0, if (band == 1) v else 0, if (band == 2) v else 0)
            }
            pattern == TestPattern.GRID -> grid(canvas)
            else -> fineLines(canvas)
        }
        text.draw(canvas, hint, onPanel = true)
    }

    /** Horizontal bands, each coloured column by column. */
    private fun bands(canvas: Canvas, count: Int, colour: (band: Int, x: Int) -> Int) {
        for (band in 0 until count) {
            val top = (height * band / count).toFloat()
            val bottom = (height * (band + 1) / count).toFloat()
            for (x in 0 until width) {
                paint.color = colour(band, x)
                canvas.drawRect(x.toFloat(), top, x + 1f, bottom, paint)
            }
        }
    }

    private fun grid(canvas: Canvas) {
        canvas.drawColor(Color.BLACK)
        val centreX = width / 2
        val centreY = height / 2
        val cell = maxOf(1, minOf(width, height) / 10)
        paint.color = Color.WHITE
        // From the centre outwards, so that it is symmetric.
        for (offset in 0..maxOf(centreX, centreY) step cell) {
            for (sign in intArrayOf(-1, 1)) {
                val x = (centreX + sign * offset).toFloat()
                val y = (centreY + sign * offset).toFloat()
                canvas.drawRect(x, 0f, x + 1, height.toFloat(), paint)
                canvas.drawRect(0f, y, width.toFloat(), y + 1, paint)
            }
        }
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        paint.isAntiAlias = true
        canvas.drawCircle(centreX.toFloat(), centreY.toFloat(), cell * 4f, paint)
        // The outermost pixels: missing on a side where the picture is cut off.
        paint.isAntiAlias = false
        paint.color = Color.RED
        canvas.drawRect(1f, 1f, width - 1f, height - 1f, paint)
    }

    /** Upright lines, level lines and a chequerboard, all one pixel fine. */
    private fun fineLines(canvas: Canvas) {
        val white = listOf<(Int, Int) -> Boolean>({ x, _ -> x == 0 }, { _, y -> y == 0 }, { x, y -> x == y })
        white.forEachIndexed { band, isWhite ->
            val colours = IntArray(4) { if (isWhite(it % 2, it / 2)) Color.WHITE else Color.BLACK }
            val tile = Bitmap.createBitmap(colours, 2, 2, Bitmap.Config.ARGB_8888)
            paint.shader = BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
            canvas.drawRect(0f, (height * band / 3).toFloat(), width.toFloat(), (height * (band + 1) / 3).toFloat(), paint)
        }
    }
}
