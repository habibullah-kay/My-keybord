package com.example.mykeyboard

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.PopupWindow
import android.widget.TextView

// স্পেস বারে ডানে-বামে সোয়াইপ করলে লেআউট বদলায়
// ওপরের বক্সে নাম স্লাইড করে বদলায়: আঙুল যতটুকু সরে ততটুকুই পরের নাম দেখা যায়
// পরের নাম পুরোপুরি দেখা গেলে (বক্স নীল হয়) আঙুল তুললে লেআউট বদলায়
class SpaceSwipe(
    private val context: Context,
    private val getCurrent: () -> KeyboardLayout,      // এখন কোন লেআউট চলছে
    private val onSpace: () -> Unit,                   // সাধারণ চাপে স্পেস বসাতে
    private val onPick: (KeyboardLayout) -> Unit       // সোয়াইপ শেষে নতুন লেআউট চালু করতে
) {

    // =====================================================
    //  মাপ (এখানের সংখ্যা বদলে ঠিক করুন)
    // =====================================================
    private val slopDp = 8             // এর চেয়ে কম সরলে সোয়াইপ ধরা হয় না (শুধু চাপ)
    private val slideSpeed = 1.0f      // বক্সের নাম আঙুলের কত গুণ গতিতে সরবে
                                       // (১.০ = আঙুলের সমান, ১.৫ = কম সরালেই পুরোপুরি আসবে)
    private val textSizeSp = 18f       // বক্সের লেখার সাইজ
    private val boxGapDp = 4           // স্পেস বার ও বক্সের মাঝের ফাঁক
    private val normalBg = 0xFFFFFFFF.toInt()   // সাধারণ অবস্থায় বক্সের রং
    private val readyBg = 0xFFDBEAFE.toInt()    // নাম পুরোপুরি এলে বক্সের রং (নীল)
    // =====================================================

    private val handler = Handler(Looper.getMainLooper())

    private var downX = 0f
    private var base: KeyboardLayout? = null      // আঙুল পড়ার সময় যে লেআউট ছিল
    private var target: KeyboardLayout? = null    // এখন যে লেআউট ঢুকছে
    private var swiping = false
    private var sign = 1                          // +১ = ডানে, -১ = বামে
    private var full = false                      // পরের নাম পুরোপুরি এসেছে কি না

    private var popup: PopupWindow? = null
    private var box: FrameLayout? = null
    private var boxBg: GradientDrawable? = null
    private var curText: TextView? = null
    private var nextText: TextView? = null
    private var boxWidth = 0

    private fun dp(v: Int) = (context.resources.displayMetrics.density * v + 0.5f).toInt()

    // ---------- ভাসমান বক্স ----------

    private fun makeText(w: Int, h: Int, text: String): TextView {
        return TextView(context).apply {
            this.text = text
            textSize = textSizeSp
            gravity = Gravity.CENTER
            setTextColor(0xFF111827.toInt())
            layoutParams = FrameLayout.LayoutParams(w, h)
        }
    }

    private fun showBox(anchor: View, currentName: String, nextName: String) {
        hideBox()
        val w = anchor.width
        val h = anchor.height
        boxWidth = w

        val bg = GradientDrawable().apply {
            cornerRadius = dp(6).toFloat()
            setColor(normalBg)
            setStroke(dp(1), 0xFFB0B7C3.toInt())
        }
        boxBg = bg

        val container = FrameLayout(context).apply {
            background = bg
            clipChildren = true
            clipToPadding = true
        }
        val cur = makeText(w, h, currentName)
        val nxt = makeText(w, h, nextName)
        container.addView(cur)
        container.addView(nxt)
        curText = cur
        nextText = nxt
        box = container

        val pw = PopupWindow(container, w, h)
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
        box = null
        boxBg = null
        curText = null
        nextText = null
    }

    // আঙুলের সরার পরিমাণ অনুযায়ী নামগুলো সরায়
    private fun slide(dx: Float) {
        val w = boxWidth
        if (w <= 0) return
        val d = minOf(Math.abs(dx) * slideSpeed, w.toFloat())
        val s = sign.toFloat()

        // বর্তমান নাম আঙুলের সাথে সরে বেরিয়ে যায়
        curText?.translationX = s * d
        // পরের নাম উল্টো দিক থেকে ঢোকে
        nextText?.translationX = s * d - s * w

        val nowFull = d >= w - 1f
        if (nowFull != full) {
            full = nowFull
            boxBg?.setColor(if (full) readyBg else normalBg)
        }
    }

    private fun reset() {
        swiping = false
        full = false
        base = null
        target = null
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
                    val dx = e.rawX - downX

                    if (!swiping && Math.abs(dx) >= dp(slopDp)) {
                        // সোয়াইপ শুরু: বক্স আসে
                        swiping = true
                        sign = if (dx >= 0f) 1 else -1
                        val t = neighbour(from, sign)
                        target = t
                        showBox(view, from.name, t.name)
                    }

                    if (swiping) {
                        // দিক বদলালে পরের নামও বদলায়
                        val newSign = if (dx >= 0f) 1 else -1
                        if (newSign != sign) {
                            sign = newSign
                            val t = neighbour(from, sign)
                            target = t
                            nextText?.text = t.name
                        }
                        slide(dx)
                    }
                }

                MotionEvent.ACTION_UP -> {
                    view.isPressed = false
                    hideBox()
                    if (swiping) {
                        // পরের নাম পুরোপুরি এসে থাকলেই লেআউট বদলায়
                        val t = target
                        if (full && t != null && t !== getCurrent()) {
                            // টাচ শেষ হওয়ার পর বদলায়, নইলে কী-র ভিউ টাচের মাঝেই সরে যায়
                            handler.post { onPick(t) }
                        }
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
