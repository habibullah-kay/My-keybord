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

    private val symbols = listOf(
        "১", "২", "৩", "৪", "৫", "৬", "৭", "৮", "৯", "০", "-", "/",
        "@", "#", "৳", "%", "&", "*", "(", ")", "\"",
        "!", "?", ":", ";", "'", "+", "=", "_", "~"
    )

    // mode: 0 = ছোট, 1 = শিফট, 2 = সংখ্যা/চিহ্ন
    private var mode = 0

    private val letterKeys = ArrayList<Button>()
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

    private fun row(keys: List<Button>): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            keys.forEach { addView(it) }
        }
    }

    private fun currentList(): List<String> = when (mode) {
        1 -> upper
        2 -> symbols
        else -> lower
    }

    private fun letterRow(range: IntRange): List<Button> {
        return range.map { i ->
            key(lower[i]) {
                type(currentList()[i])
                if (mode == 1) {
                    mode = 0
                    refreshKeys()
                }
            }.also { letterKeys.add(it) }
        }
    }

    override fun onCreateInputView(): View {
        letterKeys.clear()
        mode = 0
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFFE5E7EB.toInt())
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }

        // সারি ১ ও ২
        root.addView(row(letterRow(0 until 12)))
        root.addView(row(letterRow(12 until 21)))

        // সারি ৩: বামে শিফট, ডানে ব্যাকস্পেস
        val shift = key("⇧", 1.5f) {
            if (mode != 2) {
                mode = if (mode == 1) 0 else 1
                refreshKeys()
            }
        }
        root.addView(row(listOf(shift) + letterRow(21 until 30) + listOf(deleteKey())))

        // সারি ৪: ১২৩, কমা | স্পেস | দাড়ি, এন্টার
        val toggle = key("১২৩", 1.5f) {
            mode = if (mode == 2) 0 else 2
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
        val list = currentList()
        letterKeys.forEachIndexed { i, b -> b.text = list[i] }
        modeKey?.text = if (mode == 2) "অআ" else "১২৩"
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
