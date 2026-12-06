package com.example.mykeyboard

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.PopupWindow
import android.widget.TextView

// স্পেস বারে ডানে-বামে সোয়াইপ করলে লেআউট বদলায়
// আঙুল যেখানে পড়েছে সেটাই শুরুর জায়গা:
//   ডানে সরালে পরের লেআউট, বামে সরালে আগের লেআউট,
//   শুরুর জায়গার কাছে ফিরলে আগের লেআউটই থাকে
class SpaceSwipe(
    private val context: Context,
    private val getCurrent: () -> KeyboardLayout,      // এখন কোন লেআউট চলছে
    private val onSpace: () -> Unit,                   // সাধারণ চাপে স্পেস বসাতে
    private val onPick: (KeyboardLayout) -> Unit       // সোয়াইপ শেষে নতুন লেআউট চালু করতে
) {

    // =====================================================
    //  মাপ (এখানের সংখ্যা বদলে ঠিক করুন)
    // =====================================================
    private val stepFraction = 0.15f   // স্পেস বারের কতটা অংশ সরালে লেআউট বদলাবে
    private val minStepDp = 28         // সর্বনিম্ন সরার দূরত্ব
    private val textSizeSp = 18f       // বক্সের লেখার সাইজ
    private val boxGapDp = 4           // স্পেস বার ও বক্সের মাঝের ফাঁক
    // =====================================================

    private var downX = 0f
    private var base: KeyboardLayout? = null      // আঙুল পড়ার সময় যে লেআউট ছিল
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
        base = null
    }

    // কিবোর্ড বন্ধ হওয়ার সময় ডাকুন
    fun dismiss() {
        hideBox()
        reset()
    }

    // ---------- লেআউট বাছা ----------

    // শুরুর লেআউটের পরের (+১) বা আগের (-১) লেআউট
    private fun neighbour(from: KeyboardLayout, dir: Int): KeyboardLayout {
        val all = Layouts.all
        val n = all.size
        val i = all.indexOf(from).coerceAtLeast(0)
        return all[((i + dir) % n + n) % n]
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
                    base = getCurrent()
                }

                MotionEvent.ACTION_MOVE -> {
                    val from = base ?: getCurrent()
                    val threshold = maxOf(view.width * stepFraction, dp(minStepDp).toFloat())
                    val dx = e.rawX - downX

                    // শুরুর জায়গা থেকে ডানে = +১, বামে = -১, কাছে = ০ (আগের লেআউট)
                    val dir = when {
                        dx >= threshold -> 1
                        dx <= -threshold -> -1
                        else -> 0
                    }

                    if (dir != 0 || swiping) {
                        val target = if (dir == 0) from else neighbour(from, dir)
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
