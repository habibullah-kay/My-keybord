package com.example.mykeyboard

import android.content.ClipboardManager
import android.content.Context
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
import android.text.InputType
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView

class MyKeyboardService : InputMethodService() {

    // =====================================================
    //  মাপ (এখানের সংখ্যা বদলে মাপ ঠিক করুন)
    // =====================================================

    // উচ্চতা ও ফাঁক (dp)
    private val keyHeightDp = 42      // কী-র উচ্চতা
    private val rowGapDp = 10         // সারি থেকে সারির ফাঁক
    private val keyGapDp = 6          // কী থেকে কী-র ফাঁক
    private val sidePadDp = 4         // কিবোর্ডের দুপাশের জায়গা
    private val topBottomPadDp = 6    // কিবোর্ডের ওপর-নিচের জায়গা

    // চওড়া (ভাগ: প্রতি সারির যোগফল ১০৫৬ রাখুন)
    private val w1 = 88f              // সারি ১: প্রতিটা কী
    private val w2 = 103f             // সারি ২: প্রতিটা কী
    private val w2Spacer = 64.5f      // সারি ২: দুপাশের ফাঁকা
    private val w3 = 88f              // সারি ৩: অক্ষরের কী
    private val w3Side = 132f         // সারি ৩: শিফট ও ব্যাকস্পেস
    private val w4Big = 185f          // সারি ৪: ১২৩ ও এন্টার
    private val w4Small = 98f         // সারি ৪: কমা ও দাড়ি
    private val w4Space = 490f        // সারি ৪: স্পেস

    // =====================================================

    // অক্ষর আসে Layout.kt থেকে
    private val layout get() = Layouts.current
    private val lower get() = layout.lower
    private val upper get() = layout.upper
    private val symbols get() = layout.symbols

    // হালকা লেখার রং
    private val hintColor = 0xFF9CA3AF.toInt()

    // অতিরিক্ত অক্ষর (মেইন কিবোর্ডে অদৃশ্য, শিফটে কোণে দেখা যায়)
    private fun extraFor(i: Int): String? = layout.extraFor(i)

    // লং প্রেসের ঘরগুলো (ক্রম অনুযায়ী): মেইনে = শিফটের অক্ষর, তারপর অতিরিক্ত
    // শিফট মোডে = শুধু অতিরিক্ত
    private fun longOptions(i: Int): List<String> {
        val res = ArrayList<String>()
        when (mode) {
            0 -> {
                if (upper[i] != lower[i]) res.add(upper[i])
                extraFor(i)?.let { res.add(it) }
            }
            1 -> extraFor(i)?.let { res.add(it) }
        }
        return res
    }

    // কী-র কোণে হালকা লেখা
    private fun hintFor(i: Int): String = when (mode) {
        0 -> if (upper[i] != lower[i]) upper[i] else ""
        1 -> extraFor(i) ?: ""
        else -> ""
    }

    // কোডে আঁকা আইকন:
    // 0 = শিফট, 1 = শিফট (ভরাট), 2 = ব্যাকস্পেস, 3 = এন্টার, 4 = সার্চ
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
                4 -> {
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = 2.3f
                    canvas.drawCircle(10.5f, 10.5f, 6.5f, paint)
                    canvas.drawLine(15.5f, 15.5f, 21f, 21f, paint)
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

    // এন্টার কী (সার্চ বক্সে সার্চ আইকন হয়)
    private var enterKey: ImageView? = null
    private var searchMode = false

    // কিবোর্ড ও প্যানেলগুলো
    private var suggestionBar: SuggestionBar? = null
    private var keysView: View? = null
    private var cursorPanelView: View? = null
    private var numberPadView: View? = null
    private var numberPad: NumberPad? = null
    private var clipPanelView: View? = null
    private var clipPanel: ClipboardPanel? = null
    private var clipStore: ClipboardStore? = null

    // 0 = কিবোর্ড, 1 = কার্সর প্যানেল, 2 = নাম্বার প্লেট, 3 = ক্লিপবোর্ড
    private var panelState = 0

    // পাসওয়ার্ড ঘরে কপি জমানো হবে না
    private var inPassword = false

    private val handler = Handler(Looper.getMainLooper())
    private var deleting = false

    // লং প্রেস
    private var longRunnable: Runnable? = null
    private var longShown = false
    private var touchCancelled = false
    private var popup: PopupWindow? = null
    private val popupCells = ArrayList<TextView>()
    private var longOpts: List<String> = emptyList()
    private var selIndex = 0
    private var downRawX = 0f
    private var longKeyW = 0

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

    private fun dp(v: Int) = (resources.displayMetrics.density * v + 0.5f).toInt()

    private val keyH get() = dp(keyHeightDp)

    private val iconColor = 0xFF374151.toInt()

    // ---------- কপি ধরার ব্যবস্থা ----------

    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener {
        if (inPassword) return@OnPrimaryClipChangedListener
        try {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip = cm.primaryClip
            if (clip != null && clip.itemCount > 0) {
                val t = clip.getItemAt(0).coerceToText(this)?.toString()
                if (!t.isNullOrEmpty()) {
                    clipStore?.add(t)
                    clipPanel?.refresh()
                }
            }
        } catch (_: Exception) {
        }
    }

    override fun onCreate() {
        super.onCreate()
        clipStore = ClipboardStore(this)
        try {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.addPrimaryClipChangedListener(clipListener)
        } catch (_: Exception) {
        }
    }

    override fun onDestroy() {
        try {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.removePrimaryClipChangedListener(clipListener)
        } catch (_: Exception) {
        }
        super.onDestroy()
    }

    // একটা কী-র জায়গা: চওড়া = ভাগ, চারপাশে ফাঁকার অর্ধেক করে মার্জিন
    private fun cellLp(weight: Float): LinearLayout.LayoutParams {
        val hm = dp(keyGapDp) / 2
        val vm = dp(rowGapDp) / 2
        return LinearLayout.LayoutParams(0, keyH, weight).apply {
            setMargins(hm, vm, hm, vm)
        }
    }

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

    private fun key(label: String, weight: Float, onTap: () -> Unit): Button {
        return Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 16f
            setTextColor(0xFF111827.toInt())
            background = keyBackground(0xFFD1D5DB.toInt())
            setPadding(0, 0, 0, 0)
            layoutParams = cellLp(weight)
            setOnClickListener { onTap() }
        }
    }

    private fun iconKey(kind: Int, weight: Float, onTap: () -> Unit): ImageView {
        return ImageView(this).apply {
            setImageDrawable(IconDrawable(kind, iconColor))
            scaleType = ImageView.ScaleType.FIT_XY
            background = keyBackground(0xFFD1D5DB.toInt())
            setPadding(dp(10), dp(10), dp(10), dp(10))
            isClickable = true
            layoutParams = cellLp(weight)
            setOnClickListener { onTap() }
        }
    }

    // খালি জায়গা (মাঝের সারির দুপাশে)
    private fun spacer(weight: Float): View {
        return View(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, keyH + dp(rowGapDp), weight)
        }
    }

    private fun currentList(): List<String> = when (mode) {
        1 -> upper
        2 -> symbols
        else -> lower
    }

    // ---------- লং প্রেসের ভাসমান বক্স (কী-র সমান মাপ) ----------

    private fun showPopup(anchor: View, opts: List<String>) {
        hidePopup()
        popupCells.clear()
        val cellW = anchor.width
        val h = anchor.height
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = GradientDrawable().apply {
                cornerRadius = dp(6).toFloat()
                setColor(0xFFFFFFFF.toInt())
                setStroke(dp(1), 0xFFB0B7C3.toInt())
            }
        }
        opts.forEach { o ->
            val tv = TextView(this).apply {
                text = o
                textSize = 18f
                gravity = Gravity.CENTER
                setTextColor(0xFF111827.toInt())
                layoutParams = LinearLayout.LayoutParams(cellW, h)
            }
            popupCells.add(tv)
            box.addView(tv)
        }
        val total = cellW * opts.size
        val pw = PopupWindow(box, total, h)
        pw.isClippingEnabled = false
        pw.isTouchable = false
        pw.elevation = dp(6).toFloat()

        val loc = IntArray(2)
        anchor.getLocationOnScreen(loc)
        val screenW = resources.displayMetrics.widthPixels
        var left = loc[0]
        left = left.coerceAtMost(screenW - total - dp(2)).coerceAtLeast(dp(2))
        val xoff = left - loc[0]
        val yoff = -(anchor.height + h + dp(4))
        try {
            pw.showAsDropDown(anchor, xoff, yoff)
            popup = pw
        } catch (_: Exception) {
            popup = null
        }
    }

    private fun highlight(sel: Int) {
        popupCells.forEachIndexed { idx, tv ->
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
        popupCells.clear()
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
                downRawX = e.rawX
                longKeyW = v.width
                cancelLong()
                val opts = longOptions(i)
                if (opts.isNotEmpty()) {
                    val r = Runnable {
                        longShown = true
                        longOpts = opts
                        selIndex = 0
                        showPopup(v, opts)
                        highlight(0)
                    }
                    longRunnable = r
                    handler.postDelayed(r, 350)
                }
            }
            MotionEvent.ACTION_MOVE -> {
                if (longShown) {
                    val dx = e.rawX - downRawX
                    val step = (longKeyW * 0.6f).coerceAtLeast(dp(16).toFloat())
                    var sel = if (dx <= 0f) 0 else (dx / step).toInt()
                    sel = sel.coerceAtMost(longOpts.size - 1)
                    if (sel != selIndex) {
                        selIndex = sel
                        highlight(sel)
                    }
                } else if (!touchCancelled &&
                    (e.x < 0 || e.y < 0 || e.x > v.width || e.y > v.height)
                ) {
                    touchCancelled = true
                    v.isPressed = false
                    cancelLong()
                }
            }
            MotionEvent.ACTION_UP -> {
                v.isPressed = false
                cancelLong()
                if (!touchCancelled) {
                    if (longShown) {
                        hidePopup()
                        type(longOpts[selIndex])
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

    private fun letterKey(i: Int, weight: Float): FrameLayout {
        val main = TextView(this).apply {
            text = lower[i]
            textSize = 18f
            setTextColor(0xFF111827.toInt())
            gravity = Gravity.CENTER
        }
        val hint = TextView(this).apply {
            text = hintFor(i)
            textSize = 9f
            setTextColor(hintColor)
        }
        letterKeys.add(LetterKey(main, hint))

        return FrameLayout(this).apply {
            background = keyBackground(0xFFFFFFFF.toInt())
            isClickable = true
            layoutParams = cellLp(weight)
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
                ).apply { setMargins(0, dp(2), dp(3), 0) }
            )
            setOnTouchListener { v, e ->
                letterTouch(v, e, i)
                true
            }
        }
    }

    private fun deleteKey(weight: Float): ImageView {
        return iconKey(2, weight) {}.apply {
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

    // ---------- ওপরের বার ও প্যানেল ----------

    // ওপরের বারের আইকনে চাপলে
    private fun onBarKey(kind: Int) {
        when (kind) {
            SuggestionBar.CURSOR -> {
                if (panelState == 1) closePanels() else showOnly(1)
            }
            SuggestionBar.NUMBERS -> {
                if (panelState == 2) closePanels() else openNumberPad(false)
            }
            SuggestionBar.CLIPBOARD -> {
                if (panelState == 3) closePanels() else openClipboard()
            }
        }
    }

    private fun showOnly(state: Int) {
        panelState = state
        keysView?.visibility = if (state == 0) View.VISIBLE else View.GONE
        cursorPanelView?.visibility = if (state == 1) View.VISIBLE else View.GONE
        numberPadView?.visibility = if (state == 2) View.VISIBLE else View.GONE
        clipPanelView?.visibility = if (state == 3) View.VISIBLE else View.GONE
        suggestionBar?.setActive(SuggestionBar.NUMBERS, state == 2)
        suggestionBar?.setActive(SuggestionBar.CLIPBOARD, state == 3)
    }

    private fun openNumberPad(english: Boolean) {
        numberPad?.setEnglish(english)
        showOnly(2)
    }

    private fun openClipboard() {
        clipPanel?.refresh()
        showOnly(3)
    }

    private fun closePanels() {
        showOnly(0)
    }

    // এন্টার কী-র আইকন: সার্চ বক্সে সার্চ, নইলে এন্টার
    private fun applyEnterIcon() {
        enterKey?.setImageDrawable(IconDrawable(if (searchMode) 4 else 3, iconColor))
    }

    // ইনপুট বক্সের ধরন দেখে ব্যবস্থা নেয়
    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        val type = info?.inputType ?: 0
        val cls = type and InputType.TYPE_MASK_CLASS
        val variation = type and InputType.TYPE_MASK_VARIATION

        // পাসওয়ার্ড ঘরে কপি জমানো হবে না
        inPassword = (cls == InputType.TYPE_CLASS_TEXT && (
            variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
            )) || (cls == InputType.TYPE_CLASS_NUMBER &&
            variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD)

        // সার্চ বক্স কি না
        val options = info?.imeOptions ?: 0
        val action = options and EditorInfo.IME_MASK_ACTION
        val noAction = (options and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0
        searchMode = !noAction && action == EditorInfo.IME_ACTION_SEARCH
        applyEnterIcon()

        // নাম্বার বা ফোনের ঘরে নিজে থেকে নাম্বার প্লেট
        if (cls == InputType.TYPE_CLASS_NUMBER || cls == InputType.TYPE_CLASS_PHONE) {
            openNumberPad(true)
        } else {
            closePanels()
        }
    }

    override fun onCreateInputView(): View {
        letterKeys.clear()
        mode = 0
        panelState = 0

        // ওপরের আইকন বার
        val sb = SuggestionBar(this) { kind -> onBarKey(kind) }
        suggestionBar = sb
        val bar = sb.build()

        val keys = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(sidePadDp), dp(topBottomPadDp), dp(sidePadDp), dp(topBottomPadDp))
        }

        // সারি ১: ১২টা কী
        keys.addView(row((0 until 12).map { letterKey(it, w1) }))

        // সারি ২: ৯টা কী, দুপাশে ফাঁকা
        keys.addView(
            row(
                listOf(spacer(w2Spacer)) +
                    (12 until 21).map { letterKey(it, w2) } +
                    listOf(spacer(w2Spacer))
            )
        )

        // সারি ৩: বামে শিফট, ৯টা কী, ডানে ব্যাকস্পেস
        val shift = iconKey(0, w3Side) {
            if (mode != 2) {
                mode = if (mode == 1) 0 else 1
                refreshKeys()
            }
        }
        shiftKey = shift
        keys.addView(
            row(
                listOf<View>(shift) +
                    (21 until 30).map { letterKey(it, w3) } +
                    deleteKey(w3Side)
            )
        )

        // সারি ৪: ১২৩ | কমা | স্পেস | দাড়ি | এন্টার (সার্চ বক্সে সার্চ আইকন)
        val toggle = key("১২৩", w4Big) {
            mode = if (mode == 2) 0 else 2
            refreshKeys()
        }
        modeKey = toggle

        val enterBtn = iconKey(if (searchMode) 4 else 3, w4Big) { enter() }
        enterKey = enterBtn

        keys.addView(
            row(
                listOf(
                    toggle,
                    key(",", w4Small) { type(",") },
                    key(layout.name, w4Space) { type(" ") },
                    key("।", w4Small) { type("।") },
                    enterBtn
                )
            )
        )
        keysView = keys

        // প্যানেলগুলো (কিবোর্ডের সমান উচ্চতা)
        val panelH = 4 * (keyHeightDp + rowGapDp) + 2 * topBottomPadDp

        val panel = CursorPanel(this, panelH) { currentInputConnection }.build()
        panel.visibility = View.GONE
        cursorPanelView = panel

        val pad = NumberPad(
            context = this,
            heightDp = panelH,
            onType = { s -> type(s) },
            onDelete = { deleteOne() },
            onEnter = { enter() },
            onLetters = { closePanels() }
        )
        numberPad = pad
        val padView = pad.build()
        padView.visibility = View.GONE
        numberPadView = padView

        val store = clipStore ?: ClipboardStore(this).also { clipStore = it }
        val cp = ClipboardPanel(
            context = this,
            heightDp = panelH,
            store = store,
            onPaste = { s -> currentInputConnection?.commitText(s, 1) },
            onBack = { closePanels() }
        )
        clipPanel = cp
        val cpView = cp.build()
        cpView.visibility = View.GONE
        clipPanelView = cpView

        // বার + কিবোর্ড/প্যানেল একসাথে
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFFE5E7EB.toInt())
            addView(bar)
            addView(keys)
            addView(panel)
            addView(padView)
            addView(cpView)
        }
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        stopDelete()
        cancelLong()
        hidePopup()
        closePanels()
        super.onFinishInputView(finishingInput)
    }

    private fun refreshKeys() {
        val list = currentList()
        letterKeys.forEachIndexed { i, k ->
            k.main.text = list[i]
            k.hint.text = hintFor(i)
        }
        modeKey?.text = if (mode == 2) "অআ" else "১২৩"
        shiftKey?.setImageDrawable(IconDrawable(if (mode == 1) 1 else 0, iconColor))
    }

    // ---------- র‍্য (র + ZWJ + য-ফলা) অটো নিয়ম ----------

    private fun isBengaliChar(c: Char): Boolean =
        c in '\u0980'..'\u09FF' || c == '\u200D' || c == '\u200C'

    // কার্সরের ঠিক আগে শব্দের শুরুর "র" আছে কি না
    private fun endsWithWordStartRo(): Boolean {
        val before = currentInputConnection?.getTextBeforeCursor(2, 0)?.toString() ?: return false
        if (before.isEmpty() || before.last() != 'র') return false
        return before.length == 1 || !isBengaliChar(before[before.length - 2])
    }

    // কার্সরের ঠিক আগে শব্দের শুরুর "র্" (র + হসন্ত) আছে কি না
    private fun endsWithWordStartRoHasanta(): Boolean {
        val before = currentInputConnection?.getTextBeforeCursor(3, 0)?.toString() ?: return false
        if (before.length < 2 || before.last() != '্' || before[before.length - 2] != 'র') {
            return false
        }
        return before.length == 2 || !isBengaliChar(before[before.length - 3])
    }

    private fun type(s: String) {
        val ic = currentInputConnection ?: return
        try {
            if (s == "্য" && endsWithWordStartRo()) {
                ic.commitText("্\u200Dয", 1)
                return
            }
            if (s == "য" && endsWithWordStartRoHasanta()) {
                ic.commitText("\u200Dয", 1)
                return
            }
        } catch (_: Exception) {
        }
        ic.commitText(s, 1)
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

    // সার্চ বক্সে সার্চ চালায়, নইলে এন্টার দেয়
    private fun enter() {
        val ic = currentInputConnection ?: return
        if (searchMode) {
            ic.performEditorAction(EditorInfo.IME_ACTION_SEARCH)
            return
        }
        ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
        ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER))
    }
}
