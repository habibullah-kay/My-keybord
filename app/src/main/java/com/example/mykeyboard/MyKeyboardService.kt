package com.example.mykeyboard

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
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
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView

class MyKeyboardService : InputMethodService() {

    private val lower = listOf(
        "দ", "ূ", "ী", "র", "ট", "এ", "ু", "ি", "ও", "প", "ে", "ো",
        "া", "স", "ড", "ত", "গ", "হ", "জ", "ক", "ল",
        "য়", "শ", "চ", "আ", "ব", "ন", "ম", "ৃ", "্"
    )

    // শিফট বা লং প্রেসে যে অক্ষর আসবে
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

    // কোডে আঁকা আইকন: 0 = শিফট, 1 = শিফট (ভরাট), 2 = ব্যাকস্পেস, 3 = এন্টার
    private class IconDrawable(private val kind: Int, private val color: Int) : Drawable() {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            strokeWidth = 2f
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
                0, 1 -> {
                    p.moveTo(12f, 4f)
                    p.lineTo(4f, 13f)
                    p.lineTo(9f, 13f)
                    p.lineTo(9f, 20f)
                    p.lineTo(15f, 20f)
                    p.lineTo(15f, 13f)
                    p.lineTo(20f, 13f)
                    p.close()
                    paint.style = if (kind == 1) Paint.Style.FILL_AND_STROKE else Paint.Style.STROKE
                    canvas.drawPath(p, paint)
                }
                2 -> {
                    p.moveTo(9f, 5f)
                    p.lineTo(20f, 5f)
                    p.lineTo(20f, 19f)
                    p.lineTo(9f, 19f)
                    p.lineTo(3f, 12f)
                    p.close()
                    paint.style = Paint.Style.STROKE
                    canvas.drawPath(p, paint)
                    canvas.drawLine(11.5f, 9.5f, 16.5f, 14.5f, paint)
                    canvas.drawLine(16.5f, 9.5f, 11.5f, 14.5f, paint)
                }
                3 -> {
                    p.moveTo(19f, 5f)
                    p.lineTo(19f, 13f)
                    p.lineTo(6f, 13f)
                    p.moveTo(10f, 9f)
                    p.lineTo(6f, 13f)
                    p.lineTo(10f, 17f)
                    paint.style = Paint.Style.STROKE
                    canvas.drawPath(p, paint)
                }
            }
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

    private class LetterKey(val main: TextView, val hint: TextView)

    // mode: 0 = ছোট, 1 = শিফট, 2 = সংখ্যা/চিহ্ন
    private var mode = 0
    private val letterKeys = ArrayList<LetterKey>()
    private var modeKey: Button? = null
    private var shiftKey: ImageView? = null

    private val handler = Handler(Looper.getMainLooper())
    private var deleting = false

    // লং প্রেস
    private var longRunnable: Runnable? = null
    private var longShown = false
    private var touchCancelled = false
    private var popup: PopupWindow? = null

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

    private val iconColor = 0xFF374151.toInt()

    private fun keyBackground(normal: Int): StateListDrawable {
        fun shape(color: Int) = GradientDrawable().apply {
            cornerRadius = dp(6).toFloat()
            setColor(color)
        }
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), shape(0xFFBFC5CE.toInt()))
            addState(intArrayOf(), shape(normal))
        }
    }

    private fun key(label: String, weight: Float = 1f, onTap: () -> Unit): Button {
        return Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 16f
            setTextColor(0xFF111827.toInt())
            background = keyBackground(0xFFD1D5DB.toInt())
            setPadding(0, 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(0, dp(48), weight).apply {
                setMargins(dp(2), dp(2), dp(2), dp(2))
            }
            setOnClickListener { onTap() }
        }
    }

    private fun iconKey(kind: Int, weight: Float = 1f, onTap: () -> Unit): ImageView {
        return ImageView(this).apply {
            setImageDrawable(IconDrawable(kind, iconColor))
            scaleType = ImageView.ScaleType.FIT_XY
            background = keyBackground(0xFFD1D5DB.toInt())
            setPadding(dp(12), dp(12), dp(12), dp(12))
            isClickable = true
            layoutParams = LinearLayout.LayoutParams(0, dp(48), weight).apply {
                setMargins(dp(2), dp(2), dp(2), dp(2))
            }
            setOnClickListener { onTap() }
        }
    }

    private fun currentList(): List<String> = when (mode) {
        1 -> upper
        2 -> symbols
        else -> lower
    }

    // ---------- লং প্রেসের ভাসমান বক্স ----------

    private fun showPopup(anchor: View, label: String) {
        hidePopup()
        val tv = TextView(this).apply {
            text = label
            textSize = 26f
            gravity = Gravity.CENTER
            setTextColor(0xFF111827.toInt())
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(0xFFFFFFFF.toInt())
                setStroke(dp(1), 0xFFB0B7C3.toInt())
            }
        }
        val w = dp(56)
        val h = dp(64)
        val pw = PopupWindow(tv, w, h)
        pw.isClippingEnabled = false
        pw.isTouchable = false
        pw.elevation = dp(6).toFloat()

        val loc = IntArray(2)
        anchor.getLocationInWindow(loc)
        val x = loc[0] + anchor.width / 2 - w / 2
        val y = loc[1] - h - dp(6)
        try {
            pw.showAtLocation(anchor, Gravity.NO_GRAVITY, x, y)
            popup = pw
        } catch (_: Exception) {
            popup = null
        }
    }

    private fun hidePopup() {
        try {
            popup?.dismiss()
        } catch (_: Exception) {
        }
        popup = null
    }

    private fun cancelLong() {
        longRunnable?.let { handler.removeCallbacks(it) }
        longRunnable = null
    }

    private fun letterTouch(v: View, e: MotionEvent, i: Int) {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                v.parent?.requestDisallowInterceptTouchEvent(true)
                v.isPressed = true
                touchCancelled = false
                longShown = false
                cancelLong()
                if (mode != 2 && upper[i] != lower[i]) {
                    val r = Runnable {
                        longShown = true
                        showPopup(v, upper[i])
                    }
                    longRunnable = r
                    handler.postDelayed(r, 350)
                }
            }
            MotionEvent.ACTION_MOVE -> {
                if (!touchCancelled &&
                    (e.x < 0 || e.y < 0 || e.x > v.width || e.y > v.height)
                ) {
                    touchCancelled = true
                    v.isPressed = false
                    cancelLong()
                    hidePopup()
                    longShown = false
                }
            }
            MotionEvent.ACTION_UP -> {
                v.isPressed = false
                cancelLong()
                if (!touchCancelled) {
                    if (longShown) {
                        hidePopup()
                        type(upper[i])
                    } else {
                        type(currentList()[i])
                    }
                    if (mode == 1) {
                        mode = 0
                        refreshKeys()
                    }
                }
                longShown = false
            }
            MotionEvent.ACTION_CANCEL -> {
                v.isPressed = false
                cancelLong()
                hidePopup()
                longShown = false
            }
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
            background = keyBackground(0xFFFFFFFF.toInt())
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
            setOnTouchListener { v, e ->
                letterTouch(v, e, i)
                true
            }
        }
    }

    private fun deleteKey(): ImageView {
        return iconKey(2, 1.5f) {}.apply {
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
        mode = 0
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFFE5E7EB.toInt())
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }

        root.addView(row((0 until 12).map { letterKey(it) }))
        root.addView(row((12 until 21).map { letterKey(it) }))

        // সারি ৩: বামে শিফট, ডানে ব্যাকস্পেস
        val shift = iconKey(0, 1.5f) {
            if (mode != 2) {
                mode = if (mode == 1) 0 else 1
                refreshKeys()
            }
        }
        shiftKey = shift
        root.addView(row(listOf<View>(shift) + (21 until 30).map { letterKey(it) } + deleteKey()))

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
                    iconKey(3, 1.5f) { enter() }
                )
            )
        )
        return root
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        stopDelete()
        cancelLong()
        hidePopup()
        super.onFinishInputView(finishingInput)
    }

    private fun refreshKeys() {
        val list = currentList()
        letterKeys.forEachIndexed { i, k ->
            k.main.text = list[i]
            k.hint.text = when {
                mode == 0 && upper[i] != lower[i] -> upper[i]
                else -> ""
            }
        }
        modeKey?.text = if (mode == 2) "অআ" else "১২৩"
        shiftKey?.setImageDrawable(IconDrawable(if (mode == 1) 1 else 0, iconColor))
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
