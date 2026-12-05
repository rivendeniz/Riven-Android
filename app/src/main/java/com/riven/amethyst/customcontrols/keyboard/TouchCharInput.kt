package com.riven.amethyst.customcontrols.keyboard

import android.content.Context
import android.graphics.Canvas
import android.util.AttributeSet
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputMethodManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class TouchCharInput @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var characterSender: CharacterSender? = null
    private var isEnabled = false
    private lateinit var imm: InputMethodManager

    init {
        imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        setFocusable(true)
        setFocusableInTouchMode(true)
    }

    interface CharacterSender {
        fun sendChar(c: Char)
        fun sendKey(keyCode: Int, action: Int)
        fun sendText(text: String)
    }

    fun setCharacterSender(sender: CharacterSender) {
        characterSender = sender
    }

    fun switchKeyboardState() {
        isEnabled = !isEnabled
        if (isEnabled) {
            requestFocus()
            imm.showSoftInput(this, InputMethodManager.SHOW_IMPLICIT)
        } else {
            imm.hideSoftInputFromWindow(windowToken, 0)
        }
    }

    fun isEnabled(): Boolean = isEnabled

    override fun onCreateInputConnection(editorInfo: EditorInfo): InputConnection {
        editorInfo.inputType = EditorInfo.TYPE_CLASS_TEXT or EditorInfo.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        editorInfo.imeOptions = EditorInfo.IME_FLAG_NO_FULLSCREEN or EditorInfo.IME_FLAG_NO_EXTRACT_UI
        return object : BaseInputConnection(this, true) {
            override fun sendKeyEvent(event: android.view.KeyEvent): Boolean {
                characterSender?.sendKey(event.keyCode, event.action)
                return super.sendKeyEvent(event)
            }

            override fun commitText(text: CharSequence, newCursorPosition: Int): Boolean {
                for (c in text) {
                    characterSender?.sendChar(c)
                }
                return super.commitText(text, newCursorPosition)
            }

            override fun deleteSurroundingText(beforeLength: Int, afterLength: Int): Boolean {
                if (beforeLength > 0) {
                    for (i in 0 until beforeLength) {
                        characterSender?.sendKey(android.view.KeyEvent.KEYCODE_DEL, android.view.KeyEvent.ACTION_DOWN)
                        characterSender?.sendKey(android.view.KeyEvent.KEYCODE_DEL, android.view.KeyEvent.ACTION_UP)
                    }
                }
                return true
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        // Draw keyboard overlay if needed
        super.onDraw(canvas)
    }
}

class LwjglCharSender : TouchCharInput.CharacterSender {
    override fun sendChar(c: Char) {
        // Send to LWJGL via JNI
        nativeSendChar(c.toInt())
    }

    override fun sendKey(keyCode: Int, action: Int) {
        // Send to LWJGL via JNI
        nativeSendKey(keyCode, action)
    }

    override fun sendText(text: String) {
        for (c in text) {
            sendChar(c)
        }
    }

    external fun nativeSendChar(charCode: Int)
    external fun nativeSendKey(keyCode: Int, action: Int)
}