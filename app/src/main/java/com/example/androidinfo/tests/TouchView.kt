package com.example.androidinfo.tests

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import kotlin.math.hypot

/**
 * Squares that fill in as they are touched, with a trail for each finger.
 *
 * An ordinary View, not Compose, so that it works both on the main screen and on a second one.
 */
@SuppressLint("ViewConstructor")
class TouchView(
    context: Context,
    private val caption: String,
    private val onChange: (String) -> Unit,
    /** One finger held still for [HOLD_MS]: a way out that needs no Back, which edge swipes would trigger. */
    private val onHold: () -> Unit,
) : View(context) {
    private var grid = TouchGrid(1, 1, 1)
    private val trails = mutableMapOf<Int, Path>()
    private val fill = Paint().apply { color = Color.rgb(0x1B, 0x7F, 0x3B) }
    private val line = Paint().apply {
        color = Color.GRAY
        style = Paint.Style.STROKE
    }
    private val trail = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
    }

    init {
        keepScreenOn = true
        contentDescription = "Touch test"
    }

    private val hold = Runnable { onHold() }
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f

    override fun onSizeChanged(w: Int, h: Int, oldW: Int, oldH: Int) {
        val side = minOf(w, h)
        grid = TouchGrid(w, h, side / 10)
        trails.clear()
        trail.strokeWidth = side / 100f
        text.textSize = side / 24f
        // The edges are to be tested too, so a swipe there must not count as Back, as it does with
        // gesture navigation (SUNMI L3).
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) systemGestureExclusionRects = listOf(Rect(0, 0, w, h))
        onChange(grid.summary())
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(Color.BLACK)
        val cellWidth = width.toFloat() / grid.columns
        val cellHeight = height.toFloat() / grid.rows
        for (row in 0 until grid.rows) {
            for (column in 0 until grid.columns) {
                val left = column * cellWidth
                val top = row * cellHeight
                if (grid.isTouched(column, row)) canvas.drawRect(left, top, left + cellWidth, top + cellHeight, fill)
                canvas.drawRect(left, top, left + cellWidth, top + cellHeight, line)
            }
        }
        for ([id, path] in trails) {
            trail.color = TRAIL_COLOURS[id % TRAIL_COLOURS.size]
            canvas.drawPath(path, trail)
        }
        canvas.drawText(grid.summary(), width / 2f, height / 2f - text.textSize, text)
        canvas.drawText(if (grid.complete) "Every square responds" else caption, width / 2f, height / 2f + text.textSize, text)
        canvas.drawText("Hold one finger still for 2 seconds to close", width / 2f, height / 2f + text.textSize * 2.5f, text)
    }

    @SuppressLint("ClickableViewAccessibility") // It measures touches; there is nothing to click.
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val index = event.actionIndex
        watchForHold(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val id = event.getPointerId(index)
                if (grid.fingers == 0) trails.clear()
                grid.fingerDown(id)
                grid.touch(event.getX(index), event.getY(index))
                trails[id] = Path().apply { moveTo(event.getX(index), event.getY(index)) }
            }
            MotionEvent.ACTION_MOVE -> for (pointer in 0 until event.pointerCount) {
                val path = trails[event.getPointerId(pointer)]
                for (past in 0 until event.historySize) {
                    move(path, event.getHistoricalX(pointer, past), event.getHistoricalY(pointer, past))
                }
                move(path, event.getX(pointer), event.getY(pointer))
            }
            MotionEvent.ACTION_POINTER_UP -> grid.fingerUp(event.getPointerId(index))
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> grid.allUp()
        }
        onChange(grid.summary())
        invalidate()
        return true
    }

    private fun watchForHold(event: MotionEvent) {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                postDelayed(hold, HOLD_MS)
            }
            MotionEvent.ACTION_MOVE -> if (hypot(event.x - downX, event.y - downY) > slop) removeCallbacks(hold)
            else -> removeCallbacks(hold)
        }
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(hold)
        super.onDetachedFromWindow()
    }

    private fun move(path: Path?, x: Float, y: Float) {
        grid.touch(x, y)
        path?.lineTo(x, y)
    }

    private companion object {
        const val HOLD_MS = 2_000L
        val TRAIL_COLOURS = listOf(Color.YELLOW, Color.CYAN, Color.MAGENTA, Color.WHITE, Color.RED)
    }
}
