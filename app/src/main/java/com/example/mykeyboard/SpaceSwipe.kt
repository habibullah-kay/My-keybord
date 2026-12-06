package com.example.mykeyboard

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.PopupWindow
import android.widget.TextView

// স্পেস বারে ডানে-বামে সোয়াইপ করলে লেআউট বদলায়
class SpaceSwipe(
    private val context: Context,
    private val getCurrent: () -> KeyboardLayout,      // এখন কোন লেআউট চলছে
    private val onSpace: () -> Unit,                   // সাধারণ চাপে স্পেস বসাতে
    private val onPick: (KeyboardLayout) -> Unit       // সোয়াইপ শেষে নতুন লেআউট চালু করতে
) {

    // =====================================================
    //  মাপ (এখানের সংখ্যা বদলে ঠিক করুন)
    // =====================================================
    private val stepFraction = 0.25f   // স্পেস বারের কতটা অংশ সোয়াইপ করলে লেআউট বদলাবে
    private val minStepDp = 36         // সর্বনিম্ন সোয়াইপের দূরত্ব
    private val textSizeSp = 18f       // বক্সের লেখার সাইজ
    private val boxGapDp = 4           // স্পেস বার ও বক্সের মাঝের ফাঁক
    // =====================================================

    private var downX = 0f
    private var baseIndex = 0
    private var swiping = false
    private var selected: KeyboardLayout? = null
    private var popup: PopupWindow? = null
    private var label: TextView? = null

    private fun dp(v: Int) = (context.resources.displayMetrics.density * v + 0.5f).toInt()

    // ---------- ভাসমান বক্স ----------

    private fun showBox(anchor: View, text: String) {
        hideBox()
        val w = anchor.width
        val h = anchor.height
        val tv = TextView(context).apply {
            this.text = text
            textSize = textSizeSp
            gravity = Gravity.CENTER
            setTextColor(0xFF111827.toInt())
            background = GradientDrawable().apply {
                cornerRadius = dp(6).toFloat()
                setColor(0xFFFFFFFF.toInt())
                setStroke(dp(1), 0xFFB0B7C3.toInt())
            }
        }
        label = tv
        val pw = PopupWindow(tv, w, h)
        pw.isClippingEnabled = false
        pw.isTouchable = false
        pw.elevation = dp(6).toFloat()
        try {
            pw.showAsDropDown(anchor, 0, -(anchor.height + h + dp(boxGapDp)))
            popup = pw
        } catch (_: Exception) {
            popup = null
        }
    }

    private fun hideBox() {
        try {
            popup?.dismiss()
        } catch (_: Exception) {
        }
        popup = null
        label = null
    }

    private fun reset() {
        swiping = false
        selected = null
    }

    // কিবোর্ড বন্ধ হওয়ার সময় ডাকুন
    fun dismiss() {
        hideBox()
        reset()
    }

    // ---------- আঙুলের নড়াচড়া ----------

    // স্পেস বারের ভিউতে এটা জুড়ে দিন
    fun attach(v: View) {
        v.isClickable = true
        v.setOnTouchListener { view, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    view.parent?.requestDisallowInterceptTouchEvent(true)
                    view.isPressed = true
                    downX = e.rawX
                    reset()
                    baseIndex = Layouts.all.indexOf(getCurrent()).coerceAtLeast(0)
                }

                MotionEvent.ACTION_MOVE -> {
                    val step = maxOf(view.width * stepFraction, dp(minStepDp).toFloat())
                    // ডানে সরালে পরের লেআউট, বামে সরালে আগের লেআউট
                    val steps = ((e.rawX - downX) / step).toInt()
                    if (steps != 0 || swiping) {
                        val n = Layouts.all.size
                        val idx = ((baseIndex + steps) % n + n) % n
                        val target = Layouts.all[idx]
                        if (!swiping) {
                            swiping = true
                            showBox(view, target.name)
                        }
                        if (target !== selected) {
                            selected = target
                            label?.text = target.name
                        }
                    }
                }

                MotionEvent.ACTION_UP -> {
                    view.isPressed = false
                    hideBox()
                    if (swiping) {
                        val t = selected
                        if (t != null && t !== getCurrent()) onPick(t)
                    } else {
                        onSpace()
                    }
                    reset()
                }

                MotionEvent.ACTION_CANCEL -> {
                    view.isPressed = false
                    hideBox()
                    reset()
                }
            }
            true
        }
    }
}
