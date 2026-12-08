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
import android.os.SystemClock
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputConnection
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

class CursorPanel(
    private val context: Context,
    private val heightDp: Int,
    private val getIc: () -> InputConnection?
) {

    companion object {
        const val UP = 0
        const val DOWN = 1
        const val LEFT = 2
        const val RIGHT = 3
        const val HOME = 4
        const val END = 5
        const val BACKSPACE = 6
    }

    // =====================================================
    //  মাপ (এখানের সংখ্যা বদলে ঠিক করুন), রং আসে থিম থেকে
    //  ফাঁক আর পাশের জায়গা কিবোর্ডের মাপের সাথে মেলে (KeyboardSizes.kt)
    // =====================================================
    private val iconSizeDp = 28       // আইকনের সাইজ
    private val holdDelayMs = 400L    // কতক্ষণ চেপে ধরলে বারবার কাজ শুরু
    private val repeatMs = 50L        // বারবার কাজের মাঝের সময়
    // =====================================================

    private val T get() = KeyboardThemes.current

    private val handler = Handler(Looper.getMainLooper())
    private var selecting = false
    private var selectView: TextView? = null
    private var selectBox: FrameLayout? = null

    private fun dp(v: Int) = (context.resources.displayMetrics.density * v + 0.5f).toInt()

    private fun textSize(): Float = (KeyboardSettings.keyTextSp - 2).toFloat()

    // ---------- আইকন ----------

    private class PanelIcon(private val kind: Int, private val color: Int) : Drawable() {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.2f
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
            when (kind) {
                UP -> {
                    p.moveTo(6f, 15f); p.lineTo(12f, 9f); p.lineTo(18f, 15f)
                }
                DOWN -> {
                    p.moveTo(6f, 9f); p.lineTo(12f, 15f); p.lineTo(18f, 9f)
                }
                LEFT -> {
                    p.moveTo(15f, 6f); p.lineTo(9f, 12f); p.lineTo(15f, 18f)
                }
                RIGHT -> {
                    p.moveTo(9f, 6f); p.lineTo(15f, 12f); p.lineTo(9f, 18f)
                }
                HOME -> {
                    p.moveTo(6f, 6f); p.lineTo(6f, 18f)
                    p.moveTo(17f, 6f); p.lineTo(11f, 12f); p.lineTo(17f, 18f)
                }
                END -> {
                    p.moveTo(18f, 6f); p.lineTo(18f, 18f)
                    p.moveTo(7f, 6f); p.lineTo(13f, 12f); p.lineTo(7f, 18f)
                }
                BACKSPACE -> {
                    p.moveTo(9f, 5f); p.lineTo(20f, 5f); p.lineTo(20f, 19f)
                    p.lineTo(9f, 19f); p.lineTo(3f, 12f); p.close()
                    p.moveTo(11.5f, 9.5f); p.lineTo(16.5f, 14.5f)
                    p.moveTo(16.5f, 9.5f); p.lineTo(11.5f, 14.5f)
                }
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

    // সাদা বা গাঢ় (অক্ষরের কী-র মতো) আর ধূসর (শিফট, মোছার মতো) কী-র ব্যাকগ্রাউন্ড
    private fun keyBg(normal: Int, pressed: Int): StateListDrawable {
        fun shape(color: Int) = GradientDrawable().apply {
            cornerRadius = dp(6).toFloat()
            setColor(color)
        }
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), shape(pressed))
            addState(intArrayOf(), shape(normal))
        }
    }

    private fun letterBg(normal: Int = T.letterKey) = keyBg(normal, T.letterPressed)
    private fun funcBg() = keyBg(T.funcKey, T.funcPressed)

    // সারিতে পাশাপাশি বসার জায়গা
    private fun lpH(weight: Float): LinearLayout.LayoutParams {
        val hm = dp(KeyboardSizes.keyGapDp) / 2
        val vm = dp(KeyboardSizes.rowGapDp) / 2
        return LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, weight).apply {
            setMargins(hm, vm, hm, vm)
        }
    }

    // কলামে ওপর-নিচে বসার জায়গা
    private fun lpV(): LinearLayout.LayoutParams {
        val hm = dp(KeyboardSizes.keyGapDp) / 2
        val vm = dp(KeyboardSizes.rowGapDp) / 2
        return LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f).apply {
            setMargins(hm, vm, hm, vm)
        }
    }

    private fun iconCell(kind: Int, gray: Boolean): FrameLayout {
        val cell = FrameLayout(context).apply {
            background = if (gray) funcBg() else letterBg()
            isClickable = true
        }
        cell.addView(
            ImageView(context).apply {
                setImageDrawable(PanelIcon(kind, T.icon))
                layoutParams = FrameLayout.LayoutParams(
                    dp(iconSizeDp), dp(iconSizeDp), Gravity.CENTER
                )
            }
        )
        return cell
    }

    private fun textCell(label: String): FrameLayout {
        val cell = FrameLayout(context).apply {
            background = letterBg()
            isClickable = true
        }
        cell.addView(
            TextView(context).apply {
                text = label
                textSize = textSize()
                gravity = Gravity.CENTER
                setTextColor(T.text)
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }
        )
        return cell
    }

    // চেপে ধরলে বারবার কাজ করে, ছাড়লে বা আঙুল সরে গেলে থামে
    private fun holdRepeat(v: View, action: () -> Unit) {
        var held = false
        var repeat: Runnable? = null

        fun stop(view: View) {
            held = false
            view.isPressed = false
            repeat?.let { handler.removeCallbacks(it) }
            repeat = null
        }

        v.setOnTouchListener { view, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    view.parent?.requestDisallowInterceptTouchEvent(true)
                    stop(view)
                    held = true
                    view.isPressed = true
                    action()
                    val r = object : Runnable {
                        override fun run() {
                            // আঙুল না থাকলে বা প্যানেল ঢাকা পড়লে থামে
                            if (!held || !view.isPressed || !view.isShown) {
                                stop(view)
                                return
                            }
                            action()
                            handler.postDelayed(this, repeatMs)
                        }
                    }
                    repeat = r
                    handler.postDelayed(r, holdDelayMs)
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

    private fun tap(v: View, action: () -> Unit) {
        v.setOnClickListener { action() }
    }

    // ---------- কাজ ----------

    private fun sendKey(code: Int) {
        val ic = getIc() ?: return
        val now = SystemClock.uptimeMillis()
        val meta = if (selecting) {
            KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_LEFT_ON
        } else {
            0
        }
        ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, code, 0, meta))
        ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, code, 0, meta))
    }

    // মোছা: সাধারণ অক্ষর একটা একটা, ইমোজি পুরোটা একবারে (TextRules.kt)
    private fun deleteOne() {
        val ic = getIc() ?: return
        val sel = ic.getSelectedText(0)
        if (sel != null && sel.isNotEmpty()) {
            ic.commitText("", 1)
            return
        }
        val before = ic.getTextBeforeCursor(32, 0)
        val n = if (before == null) 1 else TextRules.backspaceLength(before)
        ic.deleteSurroundingText(n.coerceAtLeast(1), 0)
    }

    private fun menuAction(id: Int) {
        getIc()?.performContextMenuAction(id)
        selecting = false
        updateSelect()
    }

    private fun updateSelect() {
        selectBox?.background = letterBg(if (selecting) T.accent else T.letterKey)
        selectView?.setTextColor(if (selecting) 0xFFFFFFFF.toInt() else T.text)
    }

    // ---------- প্যানেল বানানো ----------

    fun build(): View {
        selecting = false

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(
                dp(KeyboardSizes.sidePadDp), dp(KeyboardSizes.topBottomPadDp),
                dp(KeyboardSizes.sidePadDp), dp(KeyboardSizes.topBottomPadDp)
            )
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(heightDp)
            )
        }

        // ওপরের অংশ (৩ সারির সমান উচ্চতা)
        val top = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 3f
            )
        }

        // বাম তীর (লম্বা)
        val left = iconCell(LEFT, false).apply { layoutParams = lpH(1.2f) }
        holdRepeat(left) { sendKey(KeyEvent.KEYCODE_DPAD_LEFT) }
        top.addView(left)

        // মাঝের কলাম: ওপর, সিলেক্ট, নিচ
        val up = iconCell(UP, false).apply { layoutParams = lpV() }
        holdRepeat(up) { sendKey(KeyEvent.KEYCODE_DPAD_UP) }

        val selCell = textCell("সিলেক্ট").apply { layoutParams = lpV() }
        selectBox = selCell
        selectView = selCell.getChildAt(0) as TextView
        tap(selCell) {
            selecting = !selecting
            updateSelect()
        }

        val down = iconCell(DOWN, false).apply { layoutParams = lpV() }
        holdRepeat(down) { sendKey(KeyEvent.KEYCODE_DPAD_DOWN) }

        top.addView(
            LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.MATCH_PARENT, 2f
                )
                addView(up)
                addView(selCell)
                addView(down)
            }
        )

        // ডান তীর (লম্বা)
        val right = iconCell(RIGHT, false).apply { layoutParams = lpH(1.2f) }
        holdRepeat(right) { sendKey(KeyEvent.KEYCODE_DPAD_RIGHT) }
        top.addView(right)

        // ডানের কলাম: কাট, কপি, পেস্ট
        val cut = textCell("কাট").apply { layoutParams = lpV() }
        tap(cut) { menuAction(android.R.id.cut) }
        val copy = textCell("কপি").apply { layoutParams = lpV() }
        tap(copy) { menuAction(android.R.id.copy) }
        val paste = textCell("পেস্ট").apply { layoutParams = lpV() }
        tap(paste) { menuAction(android.R.id.paste) }

        top.addView(
            LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.MATCH_PARENT, 2.4f
                )
                addView(cut)
                addView(copy)
                addView(paste)
            }
        )
        root.addView(top)

        // নিচের সারি: হোম, এন্ড, ব্যাকস্পেস
        val bottom = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            )
        }
        val home = iconCell(HOME, true).apply { layoutParams = lpH(1f) }
        tap(home) { sendKey(KeyEvent.KEYCODE_MOVE_HOME) }
        val end = iconCell(END, true).apply { layoutParams = lpH(1f) }
        tap(end) { sendKey(KeyEvent.KEYCODE_MOVE_END) }
        val back = iconCell(BACKSPACE, true).apply { layoutParams = lpH(1.05f) }
        holdRepeat(back) { deleteOne() }

        bottom.addView(home)
        bottom.addView(end)
        bottom.addView(back)
        root.addView(bottom)

        return root
    }
}
