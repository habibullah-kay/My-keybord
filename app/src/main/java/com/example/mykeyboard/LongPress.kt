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

// কী চাপলে ওপরে প্রিভিউ বক্সে অক্ষর দেখায়,
// চেপে ধরলে ভাসমান বক্স আসে (তিনটার বেশি অপশন হলে দুই সারিতে),
// আঙুল ডানে বা ওপরে সরালে ঘর বদলায়
class LongPress(private val context: Context) {

    // =====================================================
    //  মাপ ও সময় (এখানের সংখ্যা বদলে ঠিক করুন), রং আসে থিম থেকে
    // =====================================================
    private val delayMs = 350L           // কতক্ষণ চেপে ধরলে লং প্রেসের বক্স আসবে
    private val stepFraction = 0.6f      // আঙুল কী-র কতটা অংশ ডানে সরালে পরের ঘর (কী-র চওড়ার ভাগ)
    private val rowStepFraction = 0.7f   // আঙুল কী-র উচ্চতার কতটা অংশ ওপরে সরালে ওপরের সারি
    private val boxGapDp = 4             // কী ও বক্সের মাঝের ফাঁক
    private val twoRowsAbove = 3         // এর চেয়ে বেশি অপশন হলে দুই সারি
    // =====================================================

    private val T get() = KeyboardThemes.current

    // লেখার সাইজ (সেটিংসের লেখার সাইজ থেকে)
    private fun cellTextSize(): Float = KeyboardSettings.keyTextSp.toFloat()
    private fun previewTextSize(): Float = KeyboardSettings.keyTextSp.toFloat() + 6f

    private val handler = Handler(Looper.getMainLooper())

    private var runnable: Runnable? = null
    private var shown = false
    private var cancelled = false
    private var popup: PopupWindow? = null
    private var preview: PopupWindow? = null
    private val cells = ArrayList<TextView>()
    private var options: List<String> = emptyList()
    private var selected = 0
    private var downX = 0f
    private var downY = 0f
    private var keyWidth = 0
    private var keyHeight = 0
    private var popupCols = 1
    private var popupRows = 1

    private fun dp(v: Int) = (context.resources.displayMetrics.density * v + 0.5f).toInt()

    // বক্সের ব্যাকগ্রাউন্ড (সাদা বা গাঢ় থিমে গাঢ়, আউটলাইনসহ)
    private fun boxBg(): GradientDrawable = GradientDrawable().apply {
        cornerRadius = dp(6).toFloat()
        setColor(T.popupBg)
        setStroke(dp(1), T.popupStroke)
    }

    // ---------- প্রিভিউ বক্স (চাপলেই কী-র ওপরে অক্ষর) ----------

    private fun showPreview(anchor: View, text: String) {
        hidePreview()
        if (text.isEmpty()) return
        val w = anchor.width
        val h = anchor.height
        val tv = TextView(context).apply {
            this.text = text
            textSize = previewTextSize()
            gravity = Gravity.CENTER
            setTextColor(T.text)
            background = boxBg()
        }
        val pw = PopupWindow(tv, w, h)
        pw.isClippingEnabled = false
        pw.isTouchable = false
        pw.elevation = dp(6).toFloat()
        try {
            pw.showAsDropDown(anchor, 0, -(anchor.height + h + dp(boxGapDp)))
            preview = pw
        } catch (_: Exception) {
            preview = null
        }
    }

    private fun hidePreview() {
        try {
            preview?.dismiss()
        } catch (_: Exception) {
        }
        preview = null
    }

    // ---------- লং প্রেসের ভাসমান বক্স ----------

    private fun makeCell(text: String, w: Int, h: Int): TextView {
        return TextView(context).apply {
            this.text = text
            textSize = cellTextSize()
            gravity = Gravity.CENTER
            setTextColor(T.text)
            layoutParams = LinearLayout.LayoutParams(w, h)
        }
    }

    private fun showPopup(anchor: View, opts: List<String>) {
        hidePopup()
        cells.clear()

        val n = opts.size
        val twoRows = n > twoRowsAbove
        val cols = if (twoRows) (n + 1) / 2 else n
        val rowsCount = if (twoRows) 2 else 1
        popupCols = cols
        popupRows = rowsCount

        val cellW = anchor.width
        val h = anchor.height

        val box = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = boxBg()
        }

        // ঘরগুলো সংখ্যার ক্রমে সাজানো থাকে
        val views = opts.map { makeCell(it, cellW, h) }
        cells.addAll(views)

        fun newRow() = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }

        if (!twoRows) {
            val row = newRow()
            views.forEach { row.addView(it) }
            box.addView(row)
        } else {
            // ওপরের সারিতে পরের অক্ষরগুলো, নিচের সারিতে (আঙুলের কাছে) প্রথম অক্ষরগুলো
            val top = newRow()
            val bottom = newRow()
            for (i in cols until n) top.addView(views[i])
            for (i in 0 until cols) bottom.addView(views[i])
            box.addView(top)
            box.addView(bottom)
        }

        val totalW = cellW * cols
        val totalH = h * rowsCount
        val pw = PopupWindow(box, totalW, totalH)
        pw.isClippingEnabled = false
        pw.isTouchable = false
        pw.elevation = dp(6).toFloat()

        val loc = IntArray(2)
        anchor.getLocationOnScreen(loc)
        val screenW = context.resources.displayMetrics.widthPixels
        var left = loc[0]
        left = left.coerceAtMost(screenW - totalW - dp(2)).coerceAtLeast(dp(2))
        val xoff = left - loc[0]
        val yoff = -(anchor.height + totalH + dp(boxGapDp))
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
                    setColor(T.popupHighlight)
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

    // আঙুল কী-তে পড়লে
    //   opts    = লং প্রেসে যে অক্ষরগুলো আসবে (না থাকলে ফাঁকা)
    //   tapText = সাধারণ চাপে যে অক্ষর বসবে, প্রিভিউ বক্সে এটাই দেখায় (না দিলে প্রিভিউ আসে না)
    fun down(v: View, e: MotionEvent, opts: List<String>, tapText: String? = null) {
        v.parent?.requestDisallowInterceptTouchEvent(true)
        v.isPressed = true
        cancelled = false
        shown = false
        downX = e.rawX
        downY = e.rawY
        keyWidth = v.width
        keyHeight = v.height
        cancelTimer()
        hidePopup()

        if (!tapText.isNullOrEmpty()) showPreview(v, tapText)

        if (opts.isNotEmpty()) {
            val r = Runnable {
                shown = true
                options = opts
                selected = 0
                hidePreview()          // লং প্রেসের বক্স আসলে প্রিভিউ সরে যায়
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
            val dy = downY - e.rawY        // ওপরে সরলে ধনাত্মক

            // ডানে সরালে পরের ঘর
            val step = (keyWidth * stepFraction).coerceAtLeast(dp(16).toFloat())
            var col = if (dx <= 0f) 0 else (dx / step).toInt()
            col = col.coerceAtMost(popupCols - 1)

            // দুই সারি থাকলে ওপরে সরালে ওপরের সারি
            var sel = col
            if (popupRows == 2 && dy > keyHeight * rowStepFraction) {
                sel = popupCols + col
            }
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
            hidePreview()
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
        hidePreview()
        shown = false
        return result
    }

    // টাচ বাতিল হলে
    fun cancel(v: View) {
        v.isPressed = false
        cancelTimer()
        hidePopup()
        hidePreview()
        shown = false
    }

    // সব বন্ধ করে (কিবোর্ড বন্ধ হওয়ার সময়)
    fun dismiss() {
        cancelTimer()
        hidePopup()
        hidePreview()
        shown = false
    }
}
