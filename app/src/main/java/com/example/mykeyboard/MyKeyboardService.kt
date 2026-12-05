package com.example.mykeyboard

import android.inputmethodservice.InputMethodService
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.LinearLayout

class MyKeyboardService : InputMethodService() {

    private val lower = listOf(
        "দ", "ূ", "ী", "র", "ট", "এ", "ু", "ি", "ও", "প", "ে", "ো",
        "া", "স", "ড", "ত", "গ", "হ", "জ", "ক", "ল",
        "য়", "শ", "চ", "আ", "ব", "ন", "ম", "ৃ", "্"
    )

    private val upper = listOf(
        "ধ", "ঊ", "ঈ", "ড়", "ঠ", "ঐ", "উ", "ই", "ঔ", "ফ", "ৈ", "ৌ",
        "অ", "ষ", "ঢ", "থ", "ঘ", "ঃ", "ঝ", "খ", "ং",
        "্য", "ঢ়", "ছ", "ঋ", "ভ", "ণ", "ঙ", "ৃ", "ঁ"
    )

    private val letterKeys = ArrayList<Button>()
    private var isUpper = false

    private val handler = Handler(Looper.getMainLooper())
    private val deleteRunnable = object : Runnable {
        override fun run() {
            deleteOne()
            handler.postDelayed(this, 60)
        }
    }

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

    private fun deleteKey(): Button {
        return key("⌫", 1.5f) {}.apply {
            setOnClickListener(null)
            setOnTouchListener { v, e ->
                when (e.action) {
                    MotionEvent.ACTION_DOWN -> {
                        v.isPressed = true
                        deleteOne()
                        handler.postDelayed(deleteRunnable, 400)
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        v.isPressed = false
                        handler.removeCallbacks(deleteRunnable)
                    }
                }
                true
            }
        }
    }

    private fun row(keys: List<Button>): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            keys.forEach { addView(it) }
        }
    }

    override fun onCreateInputView(): View {
        letterKeys.clear()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFFE5E7EB.toInt())
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }

        val ranges = listOf(0 until 12, 12 until 21, 21 until 30)
        for (range in ranges) {
            val keys = range.map { i ->
                key(lower[i]) {
                    val list = if (isUpper) upper else lower
                    type(list[i])
                    if (isUpper) {
                        isUpper = false
                        refreshKeys()
                    }
                }.also { letterKeys.add(it) }
            }
            root.addView(row(keys))
        }

        root.addView(
            row(
                listOf(
                    key("⇧", 1.5f) {
                        isUpper = !isUpper
                        refreshKeys()
                    },
                    deleteKey(),
                    key(",", 1f) { type(",") },
                    key("প্রভাত", 3.5f) { type(" ") },
                    key("।", 1f) { type("।") },
                    key("↵", 1.5f) { enter() }
                )
            )
        )
        return root
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        handler.removeCallbacks(deleteRunnable)
        super.onFinishInputView(finishingInput)
    }

    private fun refreshKeys() {
        val list = if (isUpper) upper else lower
        letterKeys.forEachIndexed { i, b -> b.text = list[i] }
    }

    private fun type(s: String) {
        currentInputConnection?.commitText(s, 1)
    }

    private fun deleteOne() {
        val ic = currentInputConnection ?: return
        val sel = ic.getSelectedText(0)
        if (sel != null && sel.isNotEmpty()) {
            ic.commitText("", 1)
        } else {
            ic.deleteSurroundingText(1, 0)
        }
    }

    private fun enter() {
        val ic = currentInputConnection ?: return
        ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
        ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER))
    }
}
