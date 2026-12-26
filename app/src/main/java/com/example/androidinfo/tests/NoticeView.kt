package com.example.androidinfo.tests

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.view.View

/** Covers a display that is not being tested with black, and says so in [lines]. */
@SuppressLint("ViewConstructor")
class NoticeView(context: Context, fonts: OverlayStyle.Fonts, private val lines: List<String>) : View(context) {
    private val text = OverlayText(this, fonts)

    init {
        keepScreenOn = true
        contentDescription = lines.joinToString()
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(Color.BLACK)
        text.draw(canvas, lines)
    }
}
