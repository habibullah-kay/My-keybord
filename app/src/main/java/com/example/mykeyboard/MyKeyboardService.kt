package com.example.mykeyboard

import android.inputmethodservice.InputMethodService
import android.view.KeyEvent
import android.view.View
import android.widget.Button
import android.widget.LinearLayout

class MyKeyboardService : InputMethodService() {

    private val rows = listOf(
        listOf("দ", "ূ", "ী", "র", "ট", "এ", "ু", "ি", "ও", "প", "ে", "ো"),
        listOf("া", "স", "ড", "ত", "গ", "হ", "জ", "ক", "ল"),
        listOf("য়", "শ", "চ", "আ", "ব", "ন", "ম", "ৃ", "্")
    )

    private fun dp(v: Int) = (resources.displayMetrics.density * v).toInt()

    private fun key(label: String, weight: Float = 1f, onTap: () -> Unit): Button {
        return Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 16f
            setPadding(0, 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(0, dp(48), weight).apply {
                setMargins(dp(2), dp(2), dp(2), dp(2))
            }
            setOnClickListener { onTap() }
        }
    }

    private fun row(vararg keys: Button): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            keys.forEach { addView(it) }
        }
    }

    override fun onCreateInputView(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFFE5E7EB.toInt())
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }

        for (letters in rows) {
            root.addView(row(*letters.map { c -> key(c) { type(c) } }.toTypedArray()))
        }

        root.addView(
            row(
                key("⌫", 1.5f) { currentInputConnection?.deleteSurroundingText(1, 0) },
                key("প্রভাত", 5f) { type(" ") },
                key("↵", 1.5f) { enter() }
            )
        )
        return root
    }

    private fun type(s: String) {
        currentInputConnection?.commitText(s, 1)
    }

    private fun enter() {
        val ic = currentInputConnection ?: return
        ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
        ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER))
    }
}
