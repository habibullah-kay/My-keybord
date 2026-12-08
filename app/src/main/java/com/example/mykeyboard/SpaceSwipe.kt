package com.example.mykeyboard

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.PopupWindow
import android.widget.TextView

// স্পেস বারে ডানে-বামে সোয়াইপ করলে লেআউট বদলায়
// ওপরের বক্সে নাম স্লাইড করে বদলায়: আঙুল যতটুকু সরে ততটুকুই পরের নাম দেখা যায়
// আঙুল তোলার সময় যে নামের বেশি অংশ দেখা যায়, সেই লেআউট চালু হয়
class SpaceSwipe(
    private val context: Context,
    private val getCurrent: () -> KeyboardLayout,      // এখন কোন লেআউট চলছে
    private val onSpace: () -> Unit,                   // সাধারণ চাপে স্পেস বসাতে
    private val onPick: (KeyboardLayout) -> Unit       // সোয়াইপ শেষে নতুন লেআউট চালু করতে
) {

    // =====================================================
    //  মাপ (এখানের সংখ্যা বদলে ঠিক করুন), রং আসে থিম থেকে
    // =====================================================
    private val slopDp = 8             // এর চেয়ে কম সরলে সোয়াইপ ধরা হয় না (শুধু চাপ)
    private val slideSpeed = 1.0f      // বক্সের নাম আঙুলের কত গুণ গতিতে সরবে
                                       // (১.০ = আঙুলের সমান, ১.৫ = কম সরালেই বেশি সরবে)
    private val boxShrinkDp = 28       // স্পেস বারের চেয়ে বক্স মোট কত dp সরু হবে
    private val boxShrinkHeightDp = 8  // স্পেস বারের চেয়ে বক্স কত dp কম উঁচু হবে
    private val innerPadDp = 8         // বক্সের দুপাশের ভেতরের ফাঁকা (নাম এর ভেতর দিয়ে ঢোকে)
    private val boxGapDp = 4           // স্পেস বার ও বক্সের মাঝের ফাঁক
    // =====================================================

    private val T get() = KeyboardThemes.current

    // বক্সের লেখার সাইজ (সেটিংসের লেখার সাইজ থেকে)
    private fun boxTextSize(): Float = (KeyboardSettings.keyTextSp - 1).toFloat()

    private val handler = Handler(Looper.getMainLooper())

    private var downX = 0f
    private var base: KeyboardLayout? = null      // আঙুল পড়ার সময় যে লেআউট ছিল
    private var target: KeyboardLayout? = null    // এখন যে লেআউট ঢুকছে
    private var swiping = false
    private var sign = 1                          // +১ = ডানে, -১ = বামে
    private var slid = 0f                         // নাম এখন কতটা সরেছে

    private var popup: PopupWindow? = null
    private var curText: TextView? = null
    private var nextText: TextView? = null
    private var innerW = 0                        // নাম যে জায়গার ভেতর দিয়ে সরে তার চওড়া

    private fun dp(v: Int) = (context.resources.displayMetrics.density * v + 0.5f).toInt()

    // ---------- ভাসমান বক্স ----------

    private fun makeText(w: Int, text: String): TextView {
        return TextView(context).apply {
            this.text = text
            textSize = boxTextSize()
            gravity = Gravity.CENTER
            setTextColor(T.text)
            layoutParams = FrameLayout.LayoutParams(w, FrameLayout.LayoutParams.MATCH_PARENT)
        }
    }

    private fun showBox(anchor: View, currentName: String, nextName: String) {
        hideBox()

        val boxW = (anchor.width - dp(boxShrinkDp)).coerceAtLeast(dp(80))
        val boxH = (anchor.height - dp(boxShrinkHeightDp)).coerceAtLeast(dp(24))
        val pad = dp(innerPadDp)
        innerW = boxW - 2 * pad

        val bg = GradientDrawable().apply {
            cornerRadius = dp(6).toFloat()
            setColor(T.popupBg)
            setStroke(dp(1), T.popupStroke)
        }

        // দুপাশে ফাঁকা (padding) আছে, তাই নাম ওই ফাঁকার ভেতরের কিনারা থেকেই ঢোকে ও বেরোয়
        val container = FrameLayout(context).apply {
            background = bg
            setPadding(pad, 0, pad, 0)
            clipToPadding = true
            clipChildren = true
        }
        val cur = makeText(innerW, currentName)
        val nxt = makeText(innerW, nextName)
        container.addView(cur)
        container.addView(nxt)
        curText = cur
        nextText = nxt
        // পরের নাম শুরুতে ভেতরের জায়গার বাইরে (দেখা যায় না)
        nxt.translationX = innerW.toFloat()

        val pw = PopupWindow(container, boxW, boxH)
        pw.isClippingEnabled = false
        pw.isTouchable = false
        pw.elevation = dp(6).toFloat()
        try {
            val xoff = (anchor.width - boxW) / 2
            val yoff = -(anchor.height + boxH + dp(boxGapDp))
            pw.showAsDropDown(anchor, xoff, yoff)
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
        curText = null
        nextText = null
    }

    // আঙুলের সরার পরিমাণ অনুযায়ী নামগুলো সরায়
    private fun slide(dx: Float) {
        val w = innerW
        if (w <= 0) return
        val d = minOf(Math.abs(dx) * slideSpeed, w.toFloat())
        val s = sign.toFloat()
        slid = d

        // বর্তমান নাম আঙুলের সাথে সরে বেরিয়ে যায়
        curText?.translationX = s * d
        // পরের নাম উল্টো দিক থেকে ঢোকে
        nextText?.translationX = s * d - s * w
    }

    private fun reset() {
        swiping = false
        slid = 0f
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
                        // যে নামের বেশি অংশ দেখা যাচ্ছিল (অর্ধেকের বেশি সরলে নতুনটা), সেটা চালু হয়
                        val t = target
                        val moreThanHalf = slid > innerW / 2f
                        if (moreThanHalf && t != null && t !== getCurrent()) {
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
