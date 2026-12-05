package com.example.mykeyboard

import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.inputmethodservice.InputMethodService
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

class MyKeyboardService : InputMethodService() {

    private val lower = listOf(
        "দ", "ূ", "ী", "র", "ট", "এ", "ু", "ি", "ও", "প", "ে", "ো",
        "া", "স", "ড", "ত", "গ", "হ", "জ", "ক", "ল",
        "য়", "শ", "চ", "আ", "ব", "ন", "ম", "ৃ", "্"
    )

    // লং প্রেসে যে অক্ষর আসবে
    private val upper = listOf(
        "ধ", "ঊ", "ঈ", "ড়", "ঠ", "ঐ", "উ", "ই", "ঔ", "ফ", "ৈ", "ৌ",
        "অ", "ষ", "ঢ", "থ", "ঘ", "ঃ", "ঝ", "খ", "ং",
        "্য", "ঢ়", "ছ", "ঋ", "ভ", "ণ", "ঙ", "ৃ", "ঁ"
    )

    private val symbols = listOf(
        "১", "২", "৩", "৪", "৫", "৬", "৭", "৮", "৯", "০", "-", "/",
        "@", "#", "৳", "%", "&", "*", "(", ")", "\"",
        "!", "?", ":", ";", "'", "+", "=", "_", "~"
    )

    private class LetterKey(val main: TextView, val hint: TextView)

    private var symbolMode = false
    private val letterKeys = ArrayList<LetterKey>()
    private var modeKey: Button? = null

    private val handler = Handler(Looper.getMainLooper())
    private var deleting = false

    private val deleteRunnable = object : Runnable {
        override fun run() {
            if (!deleting) return
            deleteOne()
            handler.postDelayed(this, 60)
        }
    }

    private fun stopDelete() {
        deleting = false
        handler.removeCallbacks(deleteRunnable)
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

    private fun keyBackground(): StateListDrawable {
        fun shape(color: Int) = GradientDrawable().apply {
            cornerRadius = dp(6).toFloat()
            setColor(color)
        }
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), shape(0xFFBFC5CE.toInt()))
            addState(intArrayOf(), shape(0xFFFFFFFF.toInt()))
        }
    }

    private fun letterKey(i: Int): FrameLayout {
        val main = TextView(this).apply {
            text = lower[i]
            textSize = 18f
            setTextColor(0xFF111827.toInt())
            gravity = Gravity.CENTER
        }
        val hint = TextView(this).apply {
            text = if (upper[i] == lower[i]) "" else upper[i]
            textSize = 10f
            setTextColor(0xFF9CA3AF.toInt())
        }
        letterKeys.add(LetterKey(main, hint))

        return FrameLayout(this).apply {
            background = keyBackground()
            isClickable = true
            layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f).apply {
                setMargins(dp(2), dp(2), dp(2), dp(2))
            }
            addView(
                main,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )
            addView(
                hint,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP or Gravity.END
                ).apply { setMargins(0, dp(2), dp(4), 0) }
            )
            setOnClickListener {
                type(if (symbolMode) symbols[i] else lower[i])
            }
            setOnLongClickListener {
                if (!symbolMode) {
                    type(upper[i])
                    true
                } else {
                    false
                }
            }
        }
    }

    private fun deleteKey(): Button {
        return key("⌫", 1.5f) {}.apply {
            setOnClickListener(null)
            setOnTouchListener { v, e ->
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        v.parent?.requestDisallowInterceptTouchEvent(true)
                        v.isPressed = true
                        deleteOne()
                        deleting = true
                        handler.postDelayed(deleteRunnable, 400)
                    }
                    MotionEvent.ACTION_UP,
                    MotionEvent.ACTION_CANCEL,
                    MotionEvent.ACTION_OUTSIDE -> {
                        v.isPressed = false
                        stopDelete()
                    }
                    MotionEvent.ACTION_MOVE -> {
                        if (e.x < 0 || e.y < 0 || e.x > v.width || e.y > v.height) {
                            v.isPressed = false
                            stopDelete()
                        }
                    }
                }
                true
            }
        }
    }

    private fun row(keys: List<View>): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            keys.forEach { addView(it) }
        }
    }

    override fun onCreateInputView(): View {
        letterKeys.clear()
        symbolMode = false
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFFE5E7EB.toInt())
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }

        root.addView(row((0 until 12).map { letterKey(it) }))
        root.addView(row((12 until 21).map { letterKey(it) }))
        root.addView(row((21 until 30).map { letterKey(it) } + deleteKey()))

        val toggle = key("১২৩", 1.5f) {
            symbolMode = !symbolMode
            refreshKeys()
        }
        modeKey = toggle

        root.addView(
            row(
                listOf(
                    toggle,
                    key(",", 1f) { type(",") },
                    key("প্রভাত", 6f) { type(" ") },
                    key("।", 1f) { type("।") },
                    key("↵", 1.5f) { enter() }
                )
            )
        )
        return root
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        stopDelete()
        super.onFinishInputView(finishingInput)
    }

    private fun refreshKeys() {
        letterKeys.forEachIndexed { i, k ->
            if (symbolMode) {
                k.main.text = symbols[i]
                k.hint.text = ""
            } else {
                k.main.text = lower[i]
                k.hint.text = if (upper[i] == lower[i]) "" else upper[i]
            }
        }
        modeKey?.text = if (symbolMode) "অআ" else "১২৩"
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
