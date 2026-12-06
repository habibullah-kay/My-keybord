package com.example.mykeyboard

import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

class NumberPad(
    private val context: Context,
    private val heightDp: Int,
    private val onType: (String) -> Unit,
    private val onDelete: () -> Unit,
    private val onEnter: () -> Unit,
    private val onLetters: () -> Unit
) {

    // =====================================================
    //  মাপ ও রং (এখানের সংখ্যা বদলে ঠিক করুন)
    // =====================================================
    private val gapDp = 6            // কী থেকে কী-র ফাঁক
    private val sidePadDp = 4        // দুপাশের জায়গা
    private val topBottomPadDp = 6   // ওপর-নিচের জায়গা
    private val cornerDp = 10        // কী-র কোণের গোল
    private val digitSize = 24f      // সংখ্যার সাইজ
    private val whiteKey = 0xFFFFFFFF.toInt()
    private val grayKey = 0xFFD1D5DB.toInt()
    private val textColor = 0xFF111827.toInt()
    // =====================================================

    private val bangla = listOf("০", "১", "২", "৩", "৪", "৫", "৬", "৭", "৮", "৯")
    private val english = listOf("0", "1", "2", "3", "4", "5", "6", "7", "8", "9")

    private var useEnglish = false
    private val digitViews = ArrayList<Pair<TextView, Int>>()
    private var toggleView: TextView? = null

    private val handler = Handler(Looper.getMainLooper())

    private fun dp(v: Int) = (context.resources.displayMetrics.density * v + 0.5f).toInt()

    // ---------- আইকন ----------

    private class PadIcon(private val kind: Int, private val color: Int) : Drawable() {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        override fun draw(canvas: Canvas) {
            val b = bounds
            val s = minOf(b.width(), b.height()) / 24f
            canvas.save()
            canvas.translate(
                b.left + (b.width() - 24f * s) / 2f,
                b.top + (b.height() - 24f * s) / 2f
            )
            canvas.scale(s, s)
            paint.color = color
            val p = Path()
            if (kind == 0) {
                // ব্যাকস্পেস
                p.moveTo(9f, 5f); p.lineTo(20f, 5f); p.lineTo(20f, 19f)
                p.lineTo(9f, 19f); p.lineTo(3f, 12f); p.close()
                p.moveTo(11.5f, 9.5f); p.lineTo(16.5f, 14.5f)
                p.moveTo(16.5f, 9.5f); p.lineTo(11.5f, 14.5f)
            } else {
                // এন্টার
                p.moveTo(19f, 5f); p.lineTo(19f, 13f); p.lineTo(6f, 13f)
                p.moveTo(10f, 9f); p.lineTo(6f, 13f); p.lineTo(10f, 17f)
            }
            canvas.drawPath(p, paint)
            canvas.restore()
        }

        override fun setAlpha(alpha: Int) {
            paint.alpha = alpha
        }

        override fun setColorFilter(colorFilter: ColorFilter?) {
            paint.colorFilter = colorFilter
        }

        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    // ---------- কী বানানোর সাহায্যকারী ----------

    private fun keyBg(normal: Int): StateListDrawable {
        fun shape(color: Int) = GradientDrawable().apply {
            cornerRadius = dp(cornerDp).toFloat()
            setColor(color)
        }
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), shape(0xFFBFC5CE.toInt()))
            addState(intArrayOf(), shape(normal))
        }
    }

    // কলামে ওপর-নিচে বসার জায়গা
    private fun lpV(): LinearLayout.LayoutParams {
        val m = dp(gapDp) / 2
        return LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f).apply {
            setMargins(m, m, m, m)
        }
    }

    // সারিতে পাশাপাশি বসার জায়গা
    private fun lpH(): LinearLayout.LayoutParams {
        val m = dp(gapDp) / 2
        return LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply {
            setMargins(m, m, m, m)
        }
    }

    private fun label(cell: FrameLayout, text: String, size: Float): TextView {
        val tv = TextView(context).apply {
            this.text = text
            textSize = size
            gravity = Gravity.CENTER
            setTextColor(textColor)
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        cell.addView(tv)
        return tv
    }

    private fun cell(bg: Int, lp: LinearLayout.LayoutParams): FrameLayout {
        return FrameLayout(context).apply {
            background = keyBg(bg)
            isClickable = true
            layoutParams = lp
        }
    }

    private fun textCell(
        text: String, bg: Int, size: Float,
        lp: LinearLayout.LayoutParams, onTap: () -> Unit
    ): Pair<FrameLayout, TextView> {
        val c = cell(bg, lp)
        val tv = label(c, text, size)
        c.setOnClickListener { onTap() }
        return c to tv
    }

    private fun iconCell(
        kind: Int, bg: Int, lp: LinearLayout.LayoutParams
    ): FrameLayout {
        val c = cell(bg, lp)
        c.addView(
            ImageView(context).apply {
                setImageDrawable(PadIcon(kind, 0xFF374151.toInt()))
                layoutParams = FrameLayout.LayoutParams(dp(28), dp(28), Gravity.CENTER)
            }
        )
        return c
    }

    // চেপে ধরলে বারবার কাজ করে
    private fun holdRepeat(v: View, action: () -> Unit) {
        var repeat: Runnable? = null
        fun stop(view: View) {
            view.isPressed = false
            repeat?.let { handler.removeCallbacks(it) }
            repeat = null
        }
        v.setOnTouchListener { view, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    view.parent?.requestDisallowInterceptTouchEvent(true)
                    view.isPressed = true
                    action()
                    val r = object : Runnable {
                        override fun run() {
                            action()
                            handler.postDelayed(this, 60)
                        }
                    }
                    repeat = r
                    handler.postDelayed(r, 400)
                }
                MotionEvent.ACTION_UP,
                MotionEvent.ACTION_CANCEL -> stop(view)
                MotionEvent.ACTION_MOVE -> {
                    if (e.x < 0 || e.y < 0 || e.x > view.width || e.y > view.height) stop(view)
                }
            }
            true
        }
    }

    // ---------- বাংলা / ইংরেজি সংখ্যা ----------

    fun setEnglish(en: Boolean) {
        useEnglish = en
        refreshDigits()
    }

    private fun refreshDigits() {
        val list = if (useEnglish) english else bangla
        digitViews.forEach { (tv, d) -> tv.text = list[d] }
        // বাটনে দেখায় কোনটাতে গেলে বদলাবে
        toggleView?.text = if (useEnglish) "১২৩" else "123"
    }

    private fun digitCell(d: Int): FrameLayout {
        val (c, tv) = textCell(bangla[d], whiteKey, digitSize, lpH()) {
            onType(if (useEnglish) english[d] else bangla[d])
        }
        digitViews.add(tv to d)
        return c
    }

    // ---------- প্যানেল বানানো ----------

    fun build(): View {
        digitViews.clear()

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(sidePadDp), dp(topBottomPadDp), dp(sidePadDp), dp(topBottomPadDp))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(heightDp)
            )
        }

        // বাঁয়ের কলাম: + - * / কখগ
        val left = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f
            )
        }
        for (op in listOf("+", "-", "*", "/")) {
            left.addView(textCell(op, whiteKey, 22f, lpV()) { onType(op) }.first)
        }
        left.addView(textCell("কখগ", grayKey, 18f, lpV()) { onLetters() }.first)
        root.addView(left)

        // মাঝের সরু দাগ
        root.addView(
            View(context).apply {
                setBackgroundColor(0xFFCBD5E1.toInt())
                layoutParams = LinearLayout.LayoutParams(dp(1), ViewGroup.LayoutParams.MATCH_PARENT)
                    .apply { setMargins(dp(3), dp(8), dp(3), dp(8)) }
            }
        )

        // মাঝের গ্রিড: ১২৩ / ৪৫৬ / ৭৮৯ / . ০ স্পেস
        val grid = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 3f
            )
        }
        val digitRows = listOf(listOf(1, 2, 3), listOf(4, 5, 6), listOf(7, 8, 9))
        for (r in digitRows) {
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
                )
            }
            r.forEach { row.addView(digitCell(it)) }
            grid.addView(row)
        }
        val lastRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            )
        }
        lastRow.addView(textCell(".", whiteKey, digitSize, lpH()) { onType(".") }.first)
        lastRow.addView(digitCell(0))
        lastRow.addView(textCell("␣", whiteKey, 20f, lpH()) { onType(" ") }.first)
        grid.addView(lastRow)
        root.addView(grid)

        // ডানের কলাম: % | 123 | ব্যাকস্পেস | এন্টার
        val right = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f
            ).apply { setMargins(dp(3), 0, 0, 0) }
        }
        right.addView(textCell("%", grayKey, 22f, lpV()) { onType("%") }.first)

        val (toggleCell, toggleText) = textCell("123", grayKey, 20f, lpV()) {
            useEnglish = !useEnglish
            refreshDigits()
        }
        toggleView = toggleText
        right.addView(toggleCell)

        val back = iconCell(0, grayKey, lpV())
        holdRepeat(back) { onDelete() }
        right.addView(back)

        val enter = iconCell(1, grayKey, lpV())
        enter.setOnClickListener { onEnter() }
        right.addView(enter)
        root.addView(right)

        refreshDigits()
        return root
    }
}
