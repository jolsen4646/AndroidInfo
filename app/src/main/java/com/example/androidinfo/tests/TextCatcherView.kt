package com.example.androidinfo.tests

import android.annotation.SuppressLint
import android.content.Context
import android.text.InputType
import android.view.View
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection

/**
 * An invisible text field for scanners that hand over the whole code as typed text instead of
 * pressing keys, which Android allows only while a text field has the focus.
 */
@SuppressLint("ViewConstructor")
class TextCatcherView(context: Context, private val onText: (String) -> Unit) : View(context) {
    init {
        isFocusable = true
        isFocusableInTouchMode = true
        keepScreenOn = true
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        requestFocus()
    }

    override fun onCheckIsTextEditor(): Boolean = true

    override fun onCreateInputConnection(attributes: EditorInfo): InputConnection {
        // Tells the on-screen keyboard to stay out of it: with a real text type it takes keys, and the first Back, for itself.
        attributes.inputType = InputType.TYPE_NULL
        attributes.imeOptions = EditorInfo.IME_FLAG_NO_EXTRACT_UI or EditorInfo.IME_FLAG_NO_FULLSCREEN
        return object : BaseInputConnection(this, false) {
            override fun commitText(text: CharSequence, newCursorPosition: Int): Boolean {
                onText(text.toString())
                return true
            }
        }
    }
}
