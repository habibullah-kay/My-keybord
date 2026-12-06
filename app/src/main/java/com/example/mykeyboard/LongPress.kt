package com.example.mykeyboard

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView

// আঙুল ছাড়ার পর কী হবে
sealed class LongResult {
    object Cancelled : LongResult()          // কী-র বাইরে সরে গিয়েছিল, কিছু বসবে না
    object Tap : LongResult()                // সাধারণ চাপ, কী-র নিজের অক্ষর বসবে
    class Pick(val text: String) : LongResult()   // লং প্রেসে বাছা অক্ষর বসবে
}

// কী চেপে ধরলে ভাসমান বক্স আসে, আঙুল ডানে সরালে ঘর বদলায়
class LongPress(private val context: Context) {

    // =====================================================
    //  মাপ ও সময় (এখানের সংখ্যা বদলে ঠিক করুন)
    // =====================================================
    private val delayMs = 350L         // কতক্ষণ চেপে ধরলে বক্স আসবে
    private val textSizeSp = 18f       // বক্সের লেখার সাইজ
    private val stepFraction = 0.6f    // আঙুল কী-র কতটা অংশ সরালে পরের ঘর (কী-র চওড়ার ভাগ)
    private val boxGapDp = 4           // কী ও বক্সের মাঝের ফাঁক
    // =====================================================

    private val handler = Handler(Looper.getMainLooper())

    private var runnable: Runnable? = null
    private var shown = false
    private var cancelled = false
    private var popup: PopupWindow? = null
    private val cells = ArrayList<TextView>()
    private var options: List<String> = emptyList()
    private var selected = 0
    private var downX = 0f
    private var keyWidth = 0

    private fun dp(v: Int) = (context.resources.displayMetrics.density * v + 0.5f).toInt()

    // ---------- ভাসমান বক্স ----------

    private fun showPopup(anchor: View, opts: List<String>) {
        hidePopup()
        cells.clear()
        val cellW = anchor.width
        val h = anchor.height
        val box = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            background = GradientDrawable().apply {
                cornerRadius = dp(6).toFloat()
                setColor(0xFFFFFFFF.toInt())
                setStroke(dp(1), 0xFFB0B7C3.toInt())
            }
        }
        opts.forEach { o ->
            val tv = TextView(context).apply {
                text = o
                textSize = textSizeSp
                gravity = Gravity.CENTER
                setTextColor(0xFF111827.toInt())
                layoutParams = LinearLayout.LayoutParams(cellW, h)
            }
            cells.add(tv)
            box.addView(tv)
        }
        val total = cellW * opts.size
        val pw = PopupWindow(box, total, h)
        pw.isClippingEnabled = false
        pw.isTouchable = false
        pw.elevation = dp(6).toFloat()

        val loc = IntArray(2)
        anchor.getLocationOnScreen(loc)
        val screenW = context.resources.displayMetrics.widthPixels
        var left = loc[0]
        left = left.coerceAtMost(screenW - total - dp(2)).coerceAtLeast(dp(2))
        val xoff = left - loc[0]
        val yoff = -(anchor.height + h + dp(boxGapDp))
        try {
            pw.showAsDropDown(anchor, xoff, yoff)
            popup = pw
        } catch (_: Exception) {
            popup = null
        }
    }

    private fun highlight(sel: Int) {
        cells.forEachIndexed { idx, tv ->
            tv.background = if (idx == sel) {
                GradientDrawable().apply {
                    cornerRadius = dp(6).toFloat()
                    setColor(0xFFDBEAFE.toInt())
                }
            } else {
                null
            }
        }
    }

    private fun hidePopup() {
        try {
            popup?.dismiss()
        } catch (_: Exception) {
        }
        popup = null
        cells.clear()
    }

    private fun cancelTimer() {
        runnable?.let { handler.removeCallbacks(it) }
        runnable = null
    }

    // ---------- আঙুলের নড়াচড়া ----------

    // আঙুল কী-তে পড়লে (opts = লং প্রেসে যে অক্ষরগুলো আসবে, না থাকলে ফাঁকা)
    fun down(v: View, e: MotionEvent, opts: List<String>) {
        v.parent?.requestDisallowInterceptTouchEvent(true)
        v.isPressed = true
        cancelled = false
        shown = false
        downX = e.rawX
        keyWidth = v.width
        cancelTimer()
        if (opts.isNotEmpty()) {
            val r = Runnable {
                shown = true
                options = opts
                selected = 0
                showPopup(v, opts)
                highlight(0)
            }
            runnable = r
            handler.postDelayed(r, delayMs)
        }
    }

    // আঙুল নড়লে
    fun move(v: View, e: MotionEvent) {
        if (shown) {
            val dx = e.rawX - downX
            val step = (keyWidth * stepFraction).coerceAtLeast(dp(16).toFloat())
            var sel = if (dx <= 0f) 0 else (dx / step).toInt()
            sel = sel.coerceAtMost(options.size - 1)
            if (sel != selected) {
                selected = sel
                highlight(sel)
            }
        } else if (!cancelled &&
            (e.x < 0 || e.y < 0 || e.x > v.width || e.y > v.height)
        ) {
            cancelled = true
            v.isPressed = false
            cancelTimer()
        }
    }

    // আঙুল ছাড়লে: কী হবে সেটা জানায়
    fun up(v: View): LongResult {
        v.isPressed = false
        cancelTimer()
        val result: LongResult = when {
            cancelled -> LongResult.Cancelled
            shown -> LongResult.Pick(options[selected])
            else -> LongResult.Tap
        }
        hidePopup()
        shown = false
        return result
    }

    // টাচ বাতিল হলে
    fun cancel(v: View) {
        v.isPressed = false
        cancelTimer()
        hidePopup()
        shown = false
    }

    // সব বন্ধ করে (কিবোর্ড বন্ধ হওয়ার সময়)
    fun dismiss() {
        cancelTimer()
        hidePopup()
        shown = false
    }
}
