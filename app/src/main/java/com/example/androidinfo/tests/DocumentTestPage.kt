package com.example.androidinfo.tests

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.graphics.Paint
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.print.pdf.PrintedPdfDocument
import com.example.androidinfo.R
import java.io.FileOutputStream

/** Opens Android's print dialog with a one-page document: the logo and a few lines of text. */
class DocumentTestPage private constructor(private val context: Context, private val lines: List<String>) : PrintDocumentAdapter() {
    private var attributes: PrintAttributes? = null

    override fun onLayout(
        oldAttributes: PrintAttributes?,
        newAttributes: PrintAttributes,
        cancellationSignal: CancellationSignal?,
        callback: LayoutResultCallback,
        extras: Bundle?,
    ) {
        attributes = newAttributes
        val info = PrintDocumentInfo.Builder(FILE_NAME).setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).setPageCount(1).build()
        callback.onLayoutFinished(info, newAttributes != oldAttributes)
    }

    @SuppressLint("UseCompatLoadingForDrawables") // Not worth the AppCompat dependency.
    override fun onWrite(
        pages: Array<out PageRange>?,
        destination: ParcelFileDescriptor,
        cancellationSignal: CancellationSignal?,
        callback: WriteResultCallback,
    ) {
        try {
            val document = PrintedPdfDocument(context, checkNotNull(attributes))
            try {
                val page = document.startPage(0)
                val area = document.pageContentRect
                val logo = checkNotNull(context.getDrawable(R.drawable.ic_android_head))
                val width = area.width() / 2
                val height = width * logo.intrinsicHeight / logo.intrinsicWidth
                val left = area.left + (area.width() - width) / 2
                val top = area.top + MARGIN
                logo.setBounds(left, top, left + width, top + height)
                logo.draw(page.canvas)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    textSize = TEXT_SIZE
                    textAlign = Paint.Align.CENTER
                }
                lines.forEachIndexed { index, line ->
                    page.canvas.drawText(line, area.exactCenterX(), top + height + TEXT_SIZE * 2 * (index + 1), paint)
                }
                document.finishPage(page)
                FileOutputStream(destination.fileDescriptor).use(document::writeTo)
            } finally {
                document.close()
            }
            callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
        } catch (e: Exception) {
            callback.onWriteFailed("The test page could not be drawn (${e.javaClass.simpleName})")
        }
    }

    companion object {
        private const val FILE_NAME = "androidinfo-test-page.pdf"

        // In points, 72 to the inch.
        private const val MARGIN = 36
        private const val TEXT_SIZE = 14f

        fun print(activity: Activity, lines: List<String>) {
            val manager = activity.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
            manager.print("AndroidInfo test page", DocumentTestPage(activity, lines), null)
        }
    }
}
